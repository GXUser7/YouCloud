"""
Streams MUSDB18-HQ parquet shards from Hugging Face (danjacobellis/musdb18HQ), deletes each raw
parquet shard immediately after extraction (keeps disk usage tiny), encodes diverse real-world
lossy codecs (MP3 64/96/128/160, AAC 64/96/128, Opus 48/64/96/128, random lowpass, plus clean
lossless identity pairs), and writes compact float16 feature+target .npz files for YCRM v2 training.

Usage:
    python prepare_v2.py <out_dir> [--train-shards 32] [--val-shards 6] [--workers 6]
"""
import argparse
import io
import os
import shutil
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ProcessPoolExecutor

import imageio_ffmpeg
import numpy as np
import pyarrow.parquet as pq
import scipy.fft
import soundfile as sf
from huggingface_hub import hf_hub_download

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)
import dsp

FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
RATE = 44100


def active_excerpt(x: np.ndarray, seconds: int) -> np.ndarray:
    """Picks the most active [seconds] stereo excerpt from a full song (skips dead intros/outros)."""
    n = seconds * RATE
    if len(x) <= n:
        return x
    # Compute 1-second RMS windows
    sec = len(x) // RATE
    rms = np.array([np.sqrt(np.mean(x[s * RATE : (s + 1) * RATE] ** 2)) for s in range(sec)])
    win = seconds
    csum = np.concatenate([[0.0], np.cumsum(rms)])
    scores = csum[win:] - csum[:-win]
    # Pick near the top quartile (not always max, avoids clipping-only sections, keeps musical variety)
    best_start = int(np.argmax(scores))
    return x[best_start * RATE : (best_start + win) * RATE].copy()


def remix_stems(stems: dict, rng: np.random.Generator) -> np.ndarray:
    parts = []
    # 25% chance of high-transient / vocal-focused mix for crisp cymbal & vocal training
    if rng.random() < 0.25:
        keep_names = ["drums", "vocals"]
        if rng.random() < 0.5:
            keep_names.append("other")
        if rng.random() < 0.5:
            keep_names.append("bass")
    else:
        keep_names = [k for k in ("vocals", "drums", "bass", "other") if rng.random() > 0.18]
        if not keep_names:
            keep_names = ["drums", "other"]
    for name in keep_names:
        gain = 10.0 ** (rng.uniform(-9.0, 5.0) / 20.0)
        s = stems[name]
        # Occasional stereo width augmentation on individual stems (0.6x..1.25x Side)
        if s.shape[1] == 2 and rng.random() < 0.35:
            m = 0.5 * (s[:, 0] + s[:, 1])
            d = 0.5 * (s[:, 0] - s[:, 1]) * rng.uniform(0.6, 1.25)
            s = np.stack([m + d, m - d], axis=1)
        parts.append(s * gain)
    mix = sum(parts)
    peak = max(1e-3, float(np.abs(mix).max()))
    return (mix / peak * rng.uniform(0.55, 0.96)).astype(np.float32)


def align(x: np.ndarray, y: np.ndarray):
    n = min(len(x), len(y), RATE * 12)
    a = x[RATE:n, 0]
    b = y[RATE:n, 0]
    max_lag = 2048
    if len(a) > 2 * max_lag + 1024:
        a_seg = a[max_lag : len(a) - max_lag]
        L = 1 << (len(b) + len(a_seg) - 1).bit_length()
        cc = np.fft.irfft(np.fft.rfft(b, L) * np.conj(np.fft.rfft(a_seg, L)), L)
        lags = np.arange(-max_lag, max_lag + 1)
        scores = cc[max_lag + lags]
        lag = int(lags[int(np.argmax(scores))])
    else:
        lag = 0
    if lag > 0:
        y = y[lag:]
    elif lag < 0:
        y = np.concatenate([np.zeros((-lag, y.shape[1]), np.float32), y])
    m = min(len(x), len(y))
    return x[:m], y[:m]


def degrade(x: np.ndarray, kind: str, setting):
    if kind == "clean":
        return x, x.copy()
    if kind == "lowpass":
        cutoff = float(setting)
        n = scipy.fft.next_fast_len(x.shape[0], real=True)
        out = np.empty_like(x)
        f = np.fft.rfftfreq(n, 1.0 / RATE)
        for c in range(x.shape[1]):
            spec = scipy.fft.rfft(x[:, c], n=n)
            # Soft realistic rolloff (~500 Hz transition) or brickwall
            spec[f >= cutoff] = 0.0
            out[:, c] = scipy.fft.irfft(spec, n=n)[: x.shape[0]]
        return x, out
    ext = {"mp3": "mp3", "aac": "m4a", "opus": "ogg"}[kind]
    enc_args = {
        "mp3": ["-c:a", "libmp3lame", "-b:a", str(setting)],
        "aac": ["-c:a", "aac", "-b:a", str(setting)],
        "opus": ["-c:a", "libopus", "-b:a", str(setting), "-ar", "48000"],
    }[kind]
    with tempfile.TemporaryDirectory() as d:
        src = os.path.join(d, "a.wav")
        enc = os.path.join(d, f"b.{ext}")
        dec = os.path.join(d, "c.wav")
        sf.write(src, x, RATE, subtype="FLOAT")
        subprocess.run([FFMPEG, "-v", "error", "-y", "-i", src, *enc_args, enc], check=True)
        subprocess.run([FFMPEG, "-v", "error", "-y", "-i", enc, "-ar", str(RATE), "-c:a", "pcm_f32le", dec], check=True)
        y, _ = sf.read(dec, dtype="float32", always_2d=True)
    return align(x, y)


def compute_grid_record(Pm_o, Ps_o, Pm_d, Ps_d, edges_hz, cutoff_hz, has_cutoff, deg_score, include_tilt=False):
    feats, ref, deg_mid_db, deg_side_db = dsp.extract_features(
        Pm_d, Ps_d, edges_hz, RATE, cutoff_hz, has_cutoff, deg_score
    )
    T = len(ref)
    lo, hi = dsp.band_bins(edges_hz, RATE)
    R = len(lo) - dsp.CTX_BANDS

    y_mid = np.empty((T, R), dtype=np.float32)
    y_hole = np.empty((T, R), dtype=np.float32)
    y_harm = np.empty((T, R), dtype=np.float32)
    y_side = np.empty((T, R), dtype=np.float32)
    y_tilt = np.empty((T, R), dtype=np.float32) if include_tilt else None

    for r in range(R):
        b = dsp.CTX_BANDS + r
        a, z = lo[b], hi[b]
        po = Pm_o[:, a:z]
        so = Ps_o[:, a:z]
        om_mean = po.mean(axis=1)
        os_mean = so.mean(axis=1)
        om_db = 10.0 * np.log10(om_mean + dsp.EPS)
        os_db = 10.0 * np.log10(os_mean + dsp.EPS)

        y_mid[:, r] = np.clip((om_db - ref) / 20.0, -5.0, 2.0)
        y_side[:, r] = np.clip((os_db - om_db) / 20.0, -2.5, 0.4)

        # Geometric mean of lossless bins in band = dense hole-free floor
        geom_o_db = 10.0 * np.log10(po + 1e-11).mean(axis=1)
        y_hole[:, r] = np.clip((geom_o_db - ref) / 20.0, -5.0, 2.0)

        # True tonality (1 - linear SFM): high = harmonic/tonal, low = diffuse air/noise
        sfm_lin = np.exp(np.log(po + 1e-11).mean(axis=1)) / (om_mean + 1e-11)
        y_harm[:, r] = np.clip(1.0 - sfm_lin, 0.05, 0.95)

        if include_tilt:
            if z - a >= 2:
                mid_idx = a + (z - a) // 2
                lo_db = 10.0 * np.log10(Pm_o[:, a:mid_idx].mean(axis=1) + dsp.EPS)
                hi_db = 10.0 * np.log10(Pm_o[:, mid_idx:z].mean(axis=1) + dsp.EPS)
                y_tilt[:, r] = np.clip(hi_db - lo_db, -6.0, 6.0)
            else:
                y_tilt[:, r] = 0.0

    deg_m_rel = np.clip((deg_mid_db[:, dsp.CTX_BANDS:] - ref[:, None]) / 20.0, -5.0, 2.0)
    deg_s_rel = np.clip((deg_side_db[:, dsp.CTX_BANDS:] - deg_mid_db[:, dsp.CTX_BANDS:]) / 20.0, -2.5, 0.4)

    out = {
        "x": feats,
        "y_mid": y_mid,
        "y_hole": y_hole,
        "y_harm": y_harm,
        "y_side": y_side,
        "deg_mid": deg_m_rel,
        "deg_side": deg_s_rel,
    }
    if include_tilt:
        out["y_tilt"] = y_tilt
    return out


def process_pair(args):
    safe, version, x, kind, setting, dest_dir = args
    tag = "clean" if kind == "clean" else (f"lp{int(setting)}" if kind == "lowpass" else f"{kind}{setting}")
    out_path = os.path.join(dest_dir, f"{safe}__{version}__{tag}.npz")
    if os.path.exists(out_path):
        return f"skip {safe}/{version}/{tag}"

    xc, yc = degrade(x, kind, setting)
    Sm_o = dsp.stft(0.5 * (xc[:, 0] + xc[:, 1]))
    Ss_o = dsp.stft(0.5 * (xc[:, 0] - xc[:, 1]))
    Sm_d = dsp.stft(0.5 * (yc[:, 0] + yc[:, 1]))
    Ss_d = dsp.stft(0.5 * (yc[:, 0] - yc[:, 1]))

    T = min(len(Sm_o), len(Sm_d))
    if T < 256:
        return f"short {safe}/{version}/{tag}"
    Sm_o, Ss_o, Sm_d, Ss_d = Sm_o[:T], Ss_o[:T], Sm_d[:T], Ss_d[:T]

    q = dsp.detect_quality(Sm_d, Ss_d, RATE)
    cutoff_hz = q["cutoff_hz"]
    has_cutoff = q["has_cutoff"]
    deg_score = 0.0 if kind == "clean" else max(q["deg_score"], 0.25 if kind in ("mp3", "aac", "opus", "lowpass") else 0.0)

    Pm_o = np.abs(Sm_o) ** 2
    Ps_o = np.abs(Ss_o) ** 2
    Pm_d = np.abs(Sm_d) ** 2
    Ps_d = np.abs(Ss_d) ** 2

    # Drop silent frames (under -65 dB)
    keep = 10.0 * np.log10(Pm_d.mean(axis=1) + dsp.EPS) > -65.0
    if keep.sum() < 220:
        return f"quiet {safe}/{version}/{tag}"

    rec = {
        "cutoff_hz": np.float32(cutoff_hz),
        "has_cutoff": np.bool_(has_cutoff),
        "is_clean": np.bool_(kind == "clean"),
    }
    for name, edges, inc_tilt in (("light", dsp.LIGHT_EDGES, False), ("strong", dsp.STRONG_EDGES, True)):
        g = compute_grid_record(Pm_o, Ps_o, Pm_d, Ps_d, edges, cutoff_hz, has_cutoff, deg_score, include_tilt=inc_tilt)
        for k, v in g.items():
            rec[f"{name}_{k}"] = v[keep].astype(np.float16)

    np.savez_compressed(out_path, **rec)
    return f"ok {safe[:22]:22} {version:6} {tag:8} frames={int(keep.sum()):5} cut={cutoff_hz/1000:4.1f}k det={int(q['lossy'])}"


def extract_songs_from_shard(parquet_path: str):
    """Reads all songs with mixture (and stems if complete in this shard) from a parquet shard."""
    t = pq.read_table(parquet_path, columns=["path", "instrument"])
    paths = t.column("path").to_pylist()
    insts = t.column("instrument").to_pylist()
    rows = {}
    for i, (p, inst) in enumerate(zip(paths, insts)):
        song = p.split("/")[-2]
        rows.setdefault(song, {})[inst] = i

    audio_col = pq.read_table(parquet_path, columns=["audio"]).column("audio")
    out = []
    for song, parts in sorted(rows.items()):
        if "mixture" not in parts:
            continue
        stems = {}
        for inst, idx in parts.items():
            raw = audio_col[idx].as_py()
            data, rate = sf.read(io.BytesIO(raw["bytes"]), dtype="float32", always_2d=True)
            if rate == RATE and data.shape[1] == 2:
                stems[inst] = data
        if "mixture" in stems:
            out.append((song, stems))
    return out


def stream_split(split: str, shard_count: int, total_shards: int, dest_dir: str,
                 val_wav_dir: str, workers: int, excerpt_sec: int, rng: np.random.Generator):
    os.makedirs(dest_dir, exist_ok=True)
    if val_wav_dir:
        os.makedirs(val_wav_dir, exist_ok=True)
    # Keep cache inside a temp folder we purge after EVERY shard!
    cache_dir = os.path.join(os.path.dirname(dest_dir), "_hf_tmp")
    os.makedirs(cache_dir, exist_ok=True)

    is_val = split == "validation"
    total_songs = 0
    saved_val_wavs = 0

    with ProcessPoolExecutor(max_workers=workers) as pool:
        for idx in range(shard_count):
            fname = f"data/{split}-{idx:05d}-of-{total_shards:05d}.parquet"
            t0 = time.time()
            print(f"\n[{split} {idx + 1}/{shard_count}] downloading {fname}...", flush=True)
            local_path = hf_hub_download(
                "danjacobellis/musdb18HQ", fname, repo_type="dataset", local_dir=cache_dir
            )
            songs = extract_songs_from_shard(local_path)
            # Delete raw parquet immediately after reading into RAM!
            try:
                os.remove(local_path)
            except OSError:
                pass
            # Clean HF blob cache too if created
            hf_cache = os.path.join(cache_dir, ".cache")
            if os.path.isdir(hf_cache):
                shutil.rmtree(hf_cache, ignore_errors=True)

            print(f"  loaded {len(songs)} songs in {time.time() - t0:.1f}s, running codecs...", flush=True)
            for song, stems in songs:
                total_songs += 1
                safe = song.replace(" ", "_").replace("'", "").replace("/", "_").replace(":", "")
                mix_ex = active_excerpt(stems["mixture"], excerpt_sec)

                if is_val and val_wav_dir and saved_val_wavs < 8:
                    wav_p = os.path.join(val_wav_dir, f"{safe}.wav")
                    if not os.path.exists(wav_p):
                        sf.write(wav_p, active_excerpt(stems["mixture"], 40), RATE, subtype="PCM_16")
                    saved_val_wavs += 1

                versions = [("mix", mix_ex)]
                if not is_val and {"vocals", "drums", "bass", "other"} <= stems.keys():
                    # Make 1 diverse stem remix per complete song
                    stems_ex = {k: stems[k][: len(stems["mixture"])] for k in ("vocals", "drums", "bass", "other")}
                    rem = remix_stems(stems_ex, rng)
                    versions.append(("remix", active_excerpt(rem, excerpt_sec)))

                jobs = []
                for ver, x in versions:
                    if is_val:
                        val_codecs = [
                            ("mp3", "96k"), ("mp3", "128k"), ("mp3", "160k"),
                            ("aac", "96k"), ("aac", "128k"),
                            ("opus", "64k"), ("opus", "96k"),
                            ("clean", None),
                        ]
                        for kind, st in val_codecs:
                            jobs.append((safe, ver, x, kind, st, dest_dir))
                    else:
                        if ver == "mix":
                            codecs = [
                                ("mp3", "96k"), ("mp3", "128k"), ("mp3", "160k"),
                                ("aac", "96k"), ("aac", "128k"),
                                ("opus", "64k"), ("opus", "96k"),
                                ("lowpass", float(rng.uniform(10500, 17000))),
                            ]
                            if rng.random() < 0.45:
                                codecs.append(("clean", None))
                        else:
                            codecs = [
                                ("mp3", "64k"), ("mp3", "128k"),
                                ("aac", "64k"),
                                ("opus", "48k"), ("opus", "64k"), ("opus", "128k"),
                                ("lowpass", float(rng.uniform(9500, 16500))),
                            ]
                        for kind, st in codecs:
                            jobs.append((safe, ver, x, kind, st, dest_dir))

                for msg in pool.map(process_pair, jobs):
                    if not msg.startswith("skip"):
                        print("   ", msg, flush=True)

    shutil.rmtree(cache_dir, ignore_errors=True)
    print(f"Finished {split}: {total_songs} songs processed.", flush=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out_dir")
    ap.add_argument("--train-shards", type=int, default=26)
    ap.add_argument("--val-shards", type=int, default=5)
    ap.add_argument("--workers", type=int, default=6)
    ap.add_argument("--seconds", type=int, default=50)
    args = ap.parse_args()

    rng = np.random.default_rng(42)
    stream_split(
        "validation", args.val_shards, 22,
        os.path.join(args.out_dir, "val"),
        os.path.join(args.out_dir, "val_wavs"),
        args.workers, min(args.seconds, 40), rng
    )
    stream_split(
        "train", args.train_shards, 41,
        os.path.join(args.out_dir, "train"),
        None,
        args.workers, args.seconds, rng
    )


if __name__ == "__main__":
    main()
