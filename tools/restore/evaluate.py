"""
End-to-end waveform evaluation, spectrogram comparison, and A/B listening WAV generator
for YCRM v2 restoration models (Light v2 & Strong v2) across MP3, AAC, Opus, and Lossless.

Usage:
    python evaluate.py <val_wav_dir> <light-v2.ycrm> <strong-v2.ycrm> <out_dir>
"""
import argparse
import glob
import json
import os
import sys

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import soundfile as sf
import torch

import dsp
from prepare import degrade, RATE
from train import read_ycrm_v2


def run_v2(y: np.ndarray, net, hdr, force: bool = False):
    edges = np.array(hdr["edges"], dtype=np.float64)
    Sm = dsp.stft(0.5 * (y[:, 0] + y[:, 1]))
    Ss = dsp.stft(0.5 * (y[:, 0] - y[:, 1]))
    q = dsp.detect_quality(Sm, Ss, RATE)
    if not q["lossy"] and not force:
        return y.copy(), False, q
    Pm = np.abs(Sm) ** 2
    Ps = np.abs(Ss) ** 2
    feats, ref, _, _ = dsp.extract_features(Pm, Ps, edges, RATE, q["cutoff_hz"], q["has_cutoff"], q["deg_score"])
    with torch.no_grad():
        raw, _ = net(torch.from_numpy(feats)[None])
        pm, ph, pr, ps, pt = net.split_outputs(raw)
    pm = pm[0].numpy()
    ph = ph[0].numpy()
    pr = torch.sigmoid(pr[0]).numpy()
    ps = ps[0].numpy()
    pt_np = (6.0 * torch.tanh(pt[0]).numpy()) if pt is not None else None

    Hm, Hs = dsp.harmonic_exciter_stft(y, RATE)
    T = min(len(Sm), len(Hm), len(pm))
    Lo, Ro = dsp.synthesize_v2(
        Sm[:T], Ss[:T], Hm[:T], Hs[:T],
        pm[:T], ph[:T], pr[:T], ps[:T], ref[:T],
        edges, RATE, q["cutoff_hz"], q["has_cutoff"], channels=y.shape[1],
        rng=np.random.default_rng(7), pred_tilt=None if pt_np is None else pt_np[:T]
    )
    out = np.stack([dsp.istft(Lo, len(y)), dsp.istft(Ro, len(y))], axis=1)
    return np.clip(out, -0.999, 0.999).astype(np.float32), True, q


def compute_metrics(orig: np.ndarray, est: np.ndarray):
    m = min(len(orig), len(est))
    orig, est = orig[:m], est[:m]
    om, os_ = 0.5 * (orig[:, 0] + orig[:, 1]), 0.5 * (orig[:, 0] - orig[:, 1])
    em, es_ = 0.5 * (est[:, 0] + est[:, 1]), 0.5 * (est[:, 0] - est[:, 1])
    Om, Os = np.abs(dsp.stft(om)) ** 2, np.abs(dsp.stft(os_)) ** 2
    Em, Es = np.abs(dsp.stft(em)) ** 2, np.abs(dsp.stft(es_)) ** 2
    keep = 10.0 * np.log10(Om.mean(axis=1) + 1e-10) > -58.0
    Om, Os, Em, Es = Om[keep], Os[keep], Em[keep], Es[keep]
    hz = RATE / dsp.N

    def lsd(A, B, f0, f1):
        b0, b1 = int(f0 / hz), int(f1 / hz)
        la = 10.0 * np.log10(A[:, b0:b1] + 1e-7)
        lb = 10.0 * np.log10(B[:, b0:b1] + 1e-7)
        return float(np.sqrt(((la - lb) ** 2).mean(axis=1)).mean())

    def band_err(A, B, f0, f1):
        edges = np.arange(f0, f1 + 1, 500.0)
        errs = []
        for i in range(len(edges) - 1):
            a, z = int(edges[i] / hz), int(edges[i + 1] / hz)
            if z > a:
                da = np.clip(10.0 * np.log10(A[:, a:z].mean(axis=1) + 1e-10), -100, None)
                db = np.clip(10.0 * np.log10(B[:, a:z].mean(axis=1) + 1e-10), -100, None)
                errs.append(np.abs(da - db).mean())
        return float(np.mean(errs))

    def holes_pct(A, B):
        b0, b1 = int(6000 / hz), int(16000 / hz)
        la = 10.0 * np.log10(A[:, b0:b1] + 1e-9)
        lb = 10.0 * np.log10(B[:, b0:b1] + 1e-9)
        act = la > -70.0
        return float(((la - lb) > 12.0)[act].mean()) * 100.0 if act.sum() > 0 else 0.0

    def flux_ratio(A, B):
        b0, b1 = int(4000 / hz), int(18000 / hz)
        fa = np.maximum(0.0, np.diff(np.sqrt(A[:, b0:b1] + 1e-9), axis=0))
        fb = np.maximum(0.0, np.diff(np.sqrt(B[:, b0:b1] + 1e-9), axis=0))
        return float(fb.mean() / max(fa.mean(), 1e-9))

    o_f = orig.reshape(-1).astype(np.float64)
    e_f = est.reshape(-1).astype(np.float64)
    o_f -= o_f.mean()
    e_f -= e_f.mean()
    proj = (np.dot(e_f, o_f) / (np.dot(o_f, o_f) + 1e-12)) * o_f
    noise = e_f - proj
    sisnr = float(10.0 * np.log10((np.dot(proj, proj) + 1e-12) / (np.dot(noise, noise) + 1e-12)))

    return {
        "lsd_4_16": lsd(Om, Em, 4000, 16000),
        "lsd_16_21": lsd(Om, Em, 16000, 21000),
        "band_4_21": band_err(Om, Em, 4000, 21000),
        "side_lsd": lsd(Os, Es, 4000, 20000),
        "holes": holes_pct(Om, Em),
        "flux_ratio": flux_ratio(Om, Em),
        "sisnr": sisnr,
    }


def plot_comparison(out_png: str, title: str, panels: list, mode: str = "mid"):
    seg = slice(4 * RATE, 10 * RATE)
    fig, axes = plt.subplots(1, len(panels), figsize=(4.0 * len(panels), 4.4), sharey=True)
    for ax, (label, sig) in zip(axes, panels):
        s = sig[seg]
        mono = 0.5 * (s[:, 0] + s[:, 1]) if mode == "mid" else 0.5 * (s[:, 0] - s[:, 1])
        p = np.abs(dsp.stft(mono)) ** 2
        db = 10.0 * np.log10(p.T + 1e-10)
        vmax = db.max() if mode == "mid" else max(db.max(), -15.0)
        ax.imshow(db, origin="lower", aspect="auto", vmin=vmax - 85, vmax=vmax,
                  extent=[0, 6, 0, RATE / 2000.0], cmap="magma")
        ax.set_title(label, fontsize=10)
        ax.set_xlabel("s")
        ax.axhline(16.0, color="w", lw=0.5, ls=":", alpha=0.6)
    axes[0].set_ylabel("kHz")
    fig.suptitle(title, fontsize=11)
    fig.tight_layout()
    fig.savefig(out_png, dpi=130)
    plt.close(fig)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("val_wav_dir")
    ap.add_argument("light_path")
    ap.add_argument("strong_path")
    ap.add_argument("out_dir")
    args = ap.parse_args()
    os.makedirs(args.out_dir, exist_ok=True)

    light_net, light_hdr = read_ycrm_v2(args.light_path)
    strong_net, strong_hdr = read_ycrm_v2(args.strong_path)
    wavs = sorted(glob.glob(os.path.join(args.val_wav_dir, "*.wav")))
    songs = [(os.path.basename(w)[:-4], sf.read(w, dtype="float32", always_2d=True)[0][: RATE * 30]) for w in wavs]

    codecs = [("mp3", "96k"), ("mp3", "128k"), ("mp3", "160k"), ("aac", "96k"), ("aac", "128k"), ("opus", "64k"), ("opus", "96k")]
    methods = ["degraded", "light_v2", "strong_v2"]
    all_scores = {m: [] for m in methods}

    for kind, br in codecs:
        c_scores = {m: [] for m in methods}
        for s_idx, (song, x) in enumerate(songs):
            xc, yc = degrade(x, kind, br)
            sl = slice(RATE * 2, min(len(xc), RATE * 26))
            xc, yc = xc[sl], yc[sl]
            yl, _, _ = run_v2(yc, light_net, light_hdr)
            ys, _, _ = run_v2(yc, strong_net, strong_hdr)
            for name, sig in [("degraded", yc), ("light_v2", yl), ("strong_v2", ys)]:
                sc = compute_metrics(xc, sig)
                c_scores[name].append(sc)
                all_scores[name].append(sc)
            if s_idx == 0 and kind == "mp3" and br == "128k":
                panels = [("Lossless", xc), ("MP3 128k", yc), ("Light v2", yl), ("Strong v2", ys)]
                plot_comparison(os.path.join(args.out_dir, "comparison.png"), f"{song} — MP3 128k (Mid)", panels, "mid")
                plot_comparison(os.path.join(args.out_dir, "comparison_side.png"), f"{song} — MP3 128k (Side L-R)", panels, "side")
        print(f"=== {kind.upper()} {br} ===")
        for m in methods:
            ms = c_scores[m]
            print(f"  {m:10} | LSD4-16={np.mean([d['lsd_4_16'] for d in ms]):5.2f} | LSD16-21={np.mean([d['lsd_16_21'] for d in ms]):5.2f} | SideLSD={np.mean([d['side_lsd'] for d in ms]):5.2f} | Holes={np.mean([d['holes'] for d in ms]):4.1f}% | SI-SNR={np.mean([d['sisnr'] for d in ms]):5.2f}dB")

    summary = {m: {k: round(float(np.mean([d[k] for d in all_scores[m]])), 3) for k in all_scores[m][0]} for m in methods}
    with open(os.path.join(args.out_dir, "eval_summary.json"), "w") as f:
        json.dump(summary, f, indent=2)


if __name__ == "__main__":
    main()
