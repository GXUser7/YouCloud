"""
Generates exact numerical verification vectors (vectors.json) for RestoreDspTest.kt,
verifying 1-to-1 Python <-> Kotlin numerical parity across:
  1. Multi-cue lossy detector (MP3 128k brickwall cutoff + Opus 64k stereo/hole detection + clean noise bypass)
  2. Closed-form 2-biquad bandpass + smooth waveshaper harmonic exciter (Hm, Hs)
  3. Causal feature extraction over 4 consecutive frames (Mid rel, Side rel, EMA flux, Band holes, globals)
  4. YCRM v2 FP16 model streaming inference over 4 consecutive frames (RMSNorm, CausalConv1D, Residual GRU)
"""
import json
import sys
import numpy as np
import torch

SCRIPT_DIR = __file__.rsplit("\\", 1)[0] if "\\" in __file__ else "."
sys.path.insert(0, SCRIPT_DIR)

import dsp
from prepare import degrade, RATE
from train import read_ycrm_v2


def make_stereo_pink(seconds: int, seed: int = 3) -> np.ndarray:
    rng = np.random.default_rng(seed)
    n = RATE * seconds
    # Partly correlated stereo pink noise (natural stereo width ~ -8 dB Side/Mid)
    mid = rng.standard_normal(n).astype(np.float64)
    side = rng.standard_normal(n).astype(np.float64) * 0.45
    x = np.stack([mid + side, mid - side], axis=1)
    spec = np.fft.rfft(x, axis=0)
    f = np.fft.rfftfreq(n, 1.0 / RATE)
    spec /= np.sqrt(np.maximum(f, 30.0))[:, None]
    x = np.fft.irfft(spec, n=n, axis=0).astype(np.float32)
    x /= np.abs(x).max() * 1.25
    return x


def main():
    model_path, out_json = sys.argv[1], sys.argv[2]
    net, hdr = read_ycrm_v2(model_path)
    edges = np.array(hdr["edges"], dtype=np.float64)

    x = make_stereo_pink(10, seed=3)
    _, y_mp3 = degrade(x, "mp3", "128k")
    _, y_opus = degrade(x, "opus", "64k")

    # MP3 128k full analysis
    Sm_mp3 = dsp.stft(0.5 * (y_mp3[:, 0] + y_mp3[:, 1]))
    Ss_mp3 = dsp.stft(0.5 * (y_mp3[:, 0] - y_mp3[:, 1]))
    q_mp3 = dsp.detect_quality(Sm_mp3, Ss_mp3, RATE)
    Pm_mp3 = np.abs(Sm_mp3) ** 2
    Ps_mp3 = np.abs(Ss_mp3) ** 2
    long_db_mp3 = 10.0 * np.log10(Pm_mp3.mean(axis=0) + dsp.EPS)

    # Opus 64k detector check
    Sm_opus = dsp.stft(0.5 * (y_opus[:, 0] + y_opus[:, 1]))
    Ss_opus = dsp.stft(0.5 * (y_opus[:, 0] - y_opus[:, 1]))
    q_opus = dsp.detect_quality(Sm_opus, Ss_opus, RATE)

    # 4 consecutive frames starting from frame 0 of a clean 2048-sample slice (exact EMA & Conv1D & GRU test!)
    feats_all, ref_all, _, _ = dsp.extract_features(
        Pm_mp3[:4], Ps_mp3[:4], edges, RATE, q_mp3["cutoff_hz"], q_mp3["has_cutoff"], q_mp3["deg_score"]
    )
    with torch.no_grad():
        raw, _ = net(torch.from_numpy(feats_all)[None])
    raw_np = raw[0].numpy()  # (4, out_dim)

    # Harmonic exciter test on first 2048 samples of y_mp3
    short_sig = y_mp3[:2048]
    Hm, Hs = dsp.harmonic_exciter_stft(short_sig, RATE)

    payload = {
        "rate": RATE,
        "longDbMp3": long_db_mp3.tolist(),
        "mp3Cutoff": q_mp3["cutoff_hz"],
        "mp3Lossy": q_mp3["lossy"],
        "mp3HasCutoff": q_mp3["has_cutoff"],
        "mp3DegScore": q_mp3["deg_score"],
        "opusLossy": q_opus["lossy"],
        "opusCohHi": q_opus["coh_hi"],
        "opusCohJump": q_opus["coh_jump"],
        "pm4": Pm_mp3[:4].tolist(),
        "ps4": Ps_mp3[:4].tolist(),
        "ref4": ref_all.tolist(),
        "features4": feats_all.tolist(),
        "modelOut4": raw_np.tolist(),
        "excSamplesL": short_sig[:, 0].tolist(),
        "excSamplesR": short_sig[:, 1].tolist(),
        "hmFrame0Re": Hm[0].real.tolist(),
        "hmFrame0Im": Hm[0].imag.tolist(),
        "hsFrame0Re": Hs[0].real.tolist(),
        "hsFrame0Im": Hs[0].imag.tolist(),
    }
    with open(out_json, "w") as f:
        json.dump(payload, f)
    print(f"Wrote {out_json}: mp3 cut={q_mp3['cutoff_hz']:.0f}Hz lossy={q_mp3['lossy']}, opus lossy={q_opus['lossy']} cohHi={q_opus['coh_hi']:.3f}")


if __name__ == "__main__":
    main()
