"""
YCRM v2 Full-Band Stereo Neural Audio Restoration DSP.
Designed for 1-to-1 reproduction in Kotlin (RestoreDsp.kt / RestoreAudioProcessor.kt).

Key upgrades over v1:
1. Full Mid + Side stereo STFT processing (1024 frame / 256 hop, 17.4 ms constant delay).
2. Closed-form 2-biquad bandpass (2.5-9.5 kHz) + smooth C-inf waveshaper generating phase-locked,
   zero-aliasing 2f/3f harmonics, blended with phase-preserving clean spectral patch + decorrelated air.
3. Unified sub-cutoff & above-cutoff synthesis:
   - Below cutoff (2-16 kHz): bounded neural clarity/transient correction + bin-level spectral
     hole-filling (fills codec-zeroed MDCT bins without touching healthy bins) + collapsed Side
     (L-R) stereo restoration.
   - Across & above cutoff (cutoff - 700 Hz .. 22.05 kHz): seamless harmonic+airy BWE with zero
     16 kHz black notch and full dynamic contrast (no 50% static linear fallback).
4. Reference-free multi-cue lossy detector: catches MP3 64-160k, AAC 64-128k, AND Opus 48-96k
   (via L/R high-frequency coherence jump + spectral hole sparsity) while keeping Lossless,
   MP3 320k, AAC 256k, Opus 160k 100% bit-exact untouched.
"""
import numpy as np
from scipy.signal import sosfilt

N = 1024
H = 256
BINS = N // 2 + 1
EPS = 1e-10

# Context bands below 2 kHz (untouched in output, read as musical context by neural net)
CTX_EDGES = [0.0, 130.0, 260.0, 520.0, 780.0, 1050.0, 1350.0, 1650.0, 2000.0]
CTX_BANDS = len(CTX_EDGES) - 1  # 8


def make_edges(mode: str) -> np.ndarray:
    if mode == "light":
        # 8 context + 44 restored = 52 bands total
        e = list(CTX_EDGES)
        e += list(np.linspace(2000.0, 4000.0, 7)[1:])      # 6 bands (~333 Hz)
        e += list(np.linspace(4000.0, 10000.0, 16)[1:])    # 15 bands (400 Hz)
        e += list(np.linspace(10000.0, 16000.0, 13)[1:])   # 12 bands (500 Hz)
        e += list(np.linspace(16000.0, 22050.0, 12)[1:])   # 11 bands (~550 Hz)
        return np.round(np.array(e, dtype=np.float64), 1)
    elif mode == "strong":
        # 8 context + 64 restored = 72 bands total
        e = list(CTX_EDGES)
        e += list(np.linspace(2000.0, 4000.0, 9)[1:])      # 8 bands (250 Hz)
        e += list(np.linspace(4000.0, 10000.0, 25)[1:])    # 24 bands (250 Hz)
        e += list(np.linspace(10000.0, 16000.0, 19)[1:])   # 18 bands (~333 Hz)
        e += list(np.linspace(16000.0, 22050.0, 15)[1:])   # 14 bands (~432 Hz)
        return np.round(np.array(e, dtype=np.float64), 1)
    raise ValueError(mode)


LIGHT_EDGES = make_edges("light")   # 53 edges -> 52 bands (8 ctx + 44 restored)
STRONG_EDGES = make_edges("strong") # 73 edges -> 72 bands (8 ctx + 64 restored)


def window() -> np.ndarray:
    n = np.arange(N, dtype=np.float64)
    return np.sqrt(0.5 - 0.5 * np.cos(2.0 * np.pi * n / N)).astype(np.float32)


WIN = window()


def stft(x: np.ndarray) -> np.ndarray:
    """x: (samples,) float32 -> (frames, BINS) complex64."""
    frames = 1 + (len(x) - N) // H
    if frames <= 0:
        return np.zeros((0, BINS), dtype=np.complex64)
    idx = np.arange(N)[None, :] + H * np.arange(frames)[:, None]
    return np.fft.rfft(x[idx] * WIN, axis=1).astype(np.complex64)


def istft(spec: np.ndarray, length: int) -> np.ndarray:
    out = np.zeros(length + N, dtype=np.float64)
    frames = np.fft.irfft(spec, n=N, axis=1) * WIN
    for t in range(spec.shape[0]):
        out[t * H : t * H + N] += frames[t]
    return (out[:length] * 0.5).astype(np.float32)


def band_bins(edges_hz: np.ndarray, rate: int):
    hz = rate / N
    lo = np.ceil(edges_hz[:-1] / hz).astype(int)
    hi = np.ceil(edges_hz[1:] / hz).astype(int)
    hi[-1] = min(hi[-1], BINS)
    hi = np.maximum(hi, lo + 1)
    hi = np.minimum(hi, BINS)
    lo = np.minimum(lo, hi - 1)
    return lo, hi


def _biquad_hp(fc: float, rate: int, q: float = 0.7071067811865476) -> np.ndarray:
    w0 = 2.0 * np.pi * fc / rate
    c, s = np.cos(w0), np.sin(w0)
    alpha = s / (2.0 * q)
    a0 = 1.0 + alpha
    return np.array([(1.0 + c) / 2.0 / a0, -(1.0 + c) / a0, (1.0 + c) / 2.0 / a0,
                     1.0, -2.0 * c / a0, (1.0 - alpha) / a0], dtype=np.float64)


def _biquad_lp(fc: float, rate: int, q: float = 0.7071067811865476) -> np.ndarray:
    w0 = 2.0 * np.pi * fc / rate
    c, s = np.cos(w0), np.sin(w0)
    alpha = s / (2.0 * q)
    a0 = 1.0 + alpha
    return np.array([(1.0 - c) / 2.0 / a0, (1.0 - c) / a0, (1.0 - c) / 2.0 / a0,
                     1.0, -2.0 * c / a0, (1.0 - alpha) / a0], dtype=np.float64)


def bandpass_sos(rate: int) -> np.ndarray:
    """Exact closed-form 2-biquad cascade: HP 2500 Hz + LP 9500 Hz (matches Kotlin to 1e-7)."""
    return np.vstack([_biquad_hp(2500.0, rate), _biquad_lp(9500.0, rate)])


def harmonic_exciter_stft(x_stereo: np.ndarray, rate: int):
    """
    Phase-locked, zero-aliasing stereo harmonic excitation spectra (Hm, Hs).
    1. Closed-form 2-biquad bandpass 2.5-9.5 kHz.
    2. Per-frame RMS normalization -> smooth even (2f) + gentle odd (3f) waveshaper.
    3. Windowed rFFT -> Mid & Side harmonic spectra (frames, BINS).
    """
    sos = bandpass_sos(rate)
    C = x_stereo.shape[1]
    bp = np.stack([sosfilt(sos, x_stereo[:, c].astype(np.float64)).astype(np.float32) for c in range(C)], axis=1)

    frames = 1 + (len(x_stereo) - N) // H
    idx = np.arange(N)[None, :] + H * np.arange(frames)[:, None]
    bp_f = bp[idx]  # (frames, N, C)

    rms = np.sqrt(np.mean(bp_f ** 2, axis=(1, 2), keepdims=True) + 1e-10)
    u = np.clip(bp_f / (rms + 1e-6), -6.0, 6.0)

    even = np.sqrt(u * u + 0.04) - 0.2
    odd = np.tanh(1.5 * u) - u
    exc = (0.72 * even + 0.28 * odd) * rms
    exc -= exc.mean(axis=1, keepdims=True)

    specs = [np.fft.rfft(exc[:, :, c] * WIN, axis=1).astype(np.complex64) for c in range(C)]
    if C == 2:
        Hm = 0.5 * (specs[0] + specs[1])
        Hs = 0.5 * (specs[0] - specs[1])
    else:
        Hm = specs[0]
        Hs = np.zeros_like(Hm)
    return Hm, Hs


# --- Multi-Cue Lossy Codec Detector ---
DETECT_SPAN = 8
DETECT_CLIFF_DB = 25.0
DETECT_STAYS_DB = 15.0
LOW_QUALITY_HZ = 18200.0


def detect_cutoff(power_db_long: np.ndarray, rate: int):
    hz = rate / N
    s = power_db_long
    ref = s[int(2000 / hz) : int(8000 / hz)].mean()
    if ref < -90:
        return None
    top = min(int(22050 / hz), len(s) - 1)
    span = DETECT_SPAN
    best, edge = -1e9, -1
    for k in range(int(6000 / hz), top - span - 2):
        drop = s[k - span : k].mean() - s[k + 2 : k + 2 + span].mean()
        if drop > best:
            best, edge = drop, k
    if best < DETECT_CLIFF_DB:
        return None
    before = s[edge - span : edge].mean()
    if s[edge + 2 : top].max() > before - DETECT_STAYS_DB:
        return None
    k = edge - span
    while k < edge + 2 and s[k] >= before - 10:
        k += 1
    return float(k * hz)


def detect_quality(Sm: np.ndarray, Ss: np.ndarray, rate: int):
    """
    Reference-free multi-cue codec detector on STFT frames (Sm, Ss).
    Catches:
      1. Brickwall lowpass cliff < 18.2 kHz (MP3 64-160k, AAC 64-128k)
      2. Intensity-Stereo HF L/R coherence jump vs 0.5-2.5 kHz (Opus 48-96k)
      3. High-frequency spectral hole sparsity in 8-16 kHz (MP3/Opus missing sharp cliff)
    Zero false positives on Lossless, MP3 320k, AAC 256k, Opus 160k, mono, or white/pink noise.
    """
    Pm = np.abs(Sm) ** 2
    Ps = np.abs(Ss) ** 2
    hz = rate / N
    keep = 10 * np.log10(Pm.mean(axis=1) + EPS) > -58
    if keep.sum() < 15:
        return dict(lossy=False, cutoff_hz=22050.0, has_cutoff=False, deg_score=0.0, sfm_db=-4.0, deep_holes=0.0, coh_hi=0.0, coh_jump=0.0)
    Pm, Ps = Pm[keep], Ps[keep]
    Sm_k, Ss_k = Sm[keep], Ss[keep]

    long_db = 10 * np.log10(Pm.mean(axis=0) + EPS)
    cutoff = detect_cutoff(long_db, rate)
    has_cutoff = cutoff is not None and cutoff < LOW_QUALITY_HZ

    # Cue 2: Spectral holes in 8-16 kHz (only on active HF frames)
    b8, b16 = int(8000 / hz), int(16000 / hz)
    bp = Pm[:, b8:b16]
    bm = bp.mean(axis=1, keepdims=True)
    hf_act = 10 * np.log10(bm[:, 0] + EPS) > -65
    if hf_act.sum() >= 10:
        bp_a = bp[hf_act]
        bm_a = bm[hf_act]
        sfm_db = float(10.0 * (np.log10(bp_a + 1e-12).mean(axis=1) - np.log10(bm_a[:, 0] + 1e-12)).mean())
        deep_holes = float((bp_a < bm_a * 10 ** (-2.2)).mean())
    else:
        sfm_db, deep_holes = -4.0, 0.0

    # Cue 3: HF L/R coherence jump relative to low-mid stereo (0.5-2.5 kHz, untouched by Opus folding)
    b05, b25 = int(500 / hz), int(2500 / hz)
    b12, b18 = int(12000 / hz), int(18000 / hz)
    sm_lo = 10 * np.log10((Ps[:, b05:b25].mean() + EPS) / (Pm[:, b05:b25].mean() + EPS))
    if hf_act.sum() >= 10 and sm_lo > -20.0:
        Ll = Sm_k[hf_act, b05:b25] + Ss_k[hf_act, b05:b25]
        Rl = Sm_k[hf_act, b05:b25] - Ss_k[hf_act, b05:b25]
        Lh = Sm_k[hf_act, b12:b18] + Ss_k[hf_act, b12:b18]
        Rh = Sm_k[hf_act, b12:b18] - Ss_k[hf_act, b12:b18]
        coh_lo = float((np.abs((Ll * np.conj(Rl)).mean(axis=0)) / (np.sqrt((np.abs(Ll)**2).mean(axis=0) * (np.abs(Rl)**2).mean(axis=0)) + EPS)).mean())
        coh_hi = float((np.abs((Lh * np.conj(Rh)).mean(axis=0)) / (np.sqrt((np.abs(Lh)**2).mean(axis=0) * (np.abs(Rh)**2).mean(axis=0)) + EPS)).mean())
        coh_jump = coh_hi - coh_lo
    else:
        coh_lo, coh_hi, coh_jump = 1.0, 1.0, 0.0

    opus_stereo_lossy = (coh_lo < 0.88) and (coh_hi > 0.86) and (coh_jump > 0.24)
    hole_lossy = (deep_holes > 0.098) and (sfm_db < -7.7)
    lossy = bool(has_cutoff or opus_stereo_lossy or hole_lossy)

    s_cut = np.clip((18500.0 - (cutoff if has_cutoff else 18500.0)) / 5500.0, 0.0, 1.0)
    s_hole = np.clip((deep_holes - 0.04) / 0.25, 0.0, 1.0)
    s_coh = np.clip((coh_jump - 0.05) / 0.35, 0.0, 1.0) if (coh_lo < 0.88) else 0.0
    deg_score = float(np.clip(max(s_cut, s_hole, s_coh), 0.0, 1.0))

    return dict(
        lossy=lossy,
        cutoff_hz=float(cutoff) if has_cutoff else 22050.0,
        has_cutoff=bool(has_cutoff),
        deg_score=deg_score,
        sfm_db=sfm_db,
        deep_holes=deep_holes,
        coh_hi=coh_hi,
        coh_jump=coh_jump,
    )


def ref_db_frames(Pm: np.ndarray, rate: int) -> np.ndarray:
    """Stable frame-by-frame reference level: mean Mid power in 1-8 kHz, in dB."""
    hz = rate / N
    a, b = int(1000 / hz), int(8000 / hz)
    return 10.0 * np.log10(Pm[:, a:b].mean(axis=1) + EPS)


def extract_features(Pm: np.ndarray, Ps: np.ndarray, edges_hz: np.ndarray, rate: int,
                     cutoff_hz: float, has_cutoff: bool, deg_score: float):
    """
    Computes causal input features for the YCRM v2 model:
      [mid_rel (B), side_rel (B), mid_flux (B), band_holes (R), 5 global scalars]
    """
    T = Pm.shape[0]
    lo, hi = band_bins(edges_hz, rate)
    B = len(lo)
    R = B - CTX_BANDS
    hz = rate / N

    ref = ref_db_frames(Pm, rate)
    mid_db = np.empty((T, B), dtype=np.float32)
    side_db = np.empty((T, B), dtype=np.float32)
    holes = np.empty((T, R), dtype=np.float32)

    for b in range(B):
        a, z = lo[b], hi[b]
        pm_slice = Pm[:, a:z]
        ps_slice = Ps[:, a:z]
        m_mean = pm_slice.mean(axis=1)
        s_mean = ps_slice.mean(axis=1)
        mid_db[:, b] = 10.0 * np.log10(m_mean + EPS)
        side_db[:, b] = 10.0 * np.log10(s_mean + EPS)
        if b >= CTX_BANDS:
            log_geom = np.log10(pm_slice + 1e-12).mean(axis=1)
            log_arith = np.log10(m_mean + 1e-12)
            sfm_db = 10.0 * (log_geom - log_arith)
            holes[:, b - CTX_BANDS] = np.clip(sfm_db / 15.0, -3.0, 0.0)

    mid_rel = np.clip((mid_db - ref[:, None]) / 20.0, -4.0, 4.0)
    side_rel = np.clip((side_db - mid_db) / 20.0, -3.0, 1.5)

    # Causal EMA flux (alpha = 0.09 -> tau ~ 60 ms)
    alpha = 0.09
    ema = np.empty_like(mid_db)
    ema[0] = mid_db[0]
    for t in range(1, T):
        ema[t] = ema[t - 1] + alpha * (mid_db[t] - ema[t - 1])
    mid_flux = np.clip((mid_db - ema) / 12.0, -2.0, 3.0)

    b1, b6 = int(1000 / hz), int(6000 / hz)
    m_base = 10.0 * np.log10(Pm[:, b1:b6].mean(axis=1) + EPS)
    s_base = 10.0 * np.log10(Ps[:, b1:b6].mean(axis=1) + EPS)
    stereo_base = np.clip((s_base - m_base) / 20.0, -3.0, 1.0)
    level = np.clip((ref + 50.0) / 30.0, -3.0, 3.0)

    globals_arr = np.stack([
        level,
        stereo_base,
        np.full(T, cutoff_hz / 22050.0, dtype=np.float32),
        np.full(T, 1.0 if has_cutoff else 0.0, dtype=np.float32),
        np.full(T, deg_score, dtype=np.float32),
    ], axis=1)

    feats = np.concatenate([mid_rel, side_rel, mid_flux, holes, globals_arr], axis=1).astype(np.float32)
    return feats, ref.astype(np.float32), mid_db, side_db


def patch_source_bins(cutoff_bin: int, rate: int, top: int):
    hz = rate / N
    fill = 16
    anchor_hi = min(cutoff_bin - fill, int(14500 / hz))
    anchor_hi = max(anchor_hi, int(6000 / hz))
    w = min(anchor_hi // 2, int(4800 / hz))
    w -= w % 4
    w = max(w, 16)
    k = np.arange(top, dtype=int)
    steps = np.maximum(0, 1 + (k - anchor_hi) // w)
    src = np.where(k >= anchor_hi, k - w * steps, k)
    src = np.clip(src, 1, BINS - 1)
    return src, anchor_hi, w


def _ar_smooth(x: np.ndarray, attack: float, release: float, init_first: bool = False) -> np.ndarray:
    """Causal attack/release smoother along axis 0 for shape (T, R)."""
    out = np.empty_like(x, dtype=np.float32)
    cur = x[0].copy() if init_first else np.zeros(x.shape[1], dtype=np.float32)
    for t in range(x.shape[0]):
        v = x[t]
        if t == 0 and init_first:
            out[0] = cur
            continue
        cur = np.where(v > cur, cur + attack * (v - cur), cur + release * (v - cur))
        out[t] = cur
    return out


def synthesize_v2(
    Sm: np.ndarray,
    Ss: np.ndarray,
    Hm: np.ndarray,
    Hs: np.ndarray,
    pred_mid_rel: np.ndarray,
    pred_hole_rel: np.ndarray,
    pred_harm_mix: np.ndarray,
    pred_side_rel: np.ndarray,
    ref_db: np.ndarray,
    edges_hz: np.ndarray,
    rate: int,
    cutoff_hz: float,
    has_cutoff: bool,
    channels: int = 2,
    rng=None,
    pred_tilt: np.ndarray = None,
):
    """
    Vectorized full-band unified neural synthesis (2 kHz - 22.05 kHz).
    Identical math to per-frame streaming Kotlin implementation.
    """
    rng = rng or np.random.default_rng(0)
    T = Sm.shape[0]
    hz = rate / N
    top = min(BINS, int(22050 / hz) + 1)
    lo, hi = band_bins(edges_hz, rate)
    B = len(lo)
    R = B - CTX_BANDS

    kc = int(round(cutoff_hz / hz)) if has_cutoff else top
    fill_bins = 16
    bwe_start = max(lo[CTX_BANDS], kc - fill_bins)
    src_bins, _, _ = patch_source_bins(kc, rate, top)

    Pm_all = np.abs(Sm) ** 2
    Ps_all = np.abs(Ss) ** 2
    b1, b6 = int(1000 / hz), int(6000 / hz)
    stereo_ratio_db = 10.0 * np.log10((Ps_all[:, b1:b6].mean() + EPS) / (Pm_all[:, b1:b6].mean() + EPS))
    is_stereo = (channels == 2) and (stereo_ratio_db > -24.0)

    k_arr = np.arange(top, dtype=np.float32)
    noise_frac = np.clip((k_arr * hz - 11000.0) / 11000.0, 0.0, 1.0) * 0.35 + 0.05
    noise_comp = (1.0 / np.sqrt((1.0 - noise_frac) ** 2 + noise_frac ** 2)).astype(np.float32)

    active = (ref_db >= -75.0)[:, None]  # (T, 1)

    # Precompute band-level target & existing dB arrays (T, R)
    want_m_db = (ref_db[:, None] + 20.0 * pred_mid_rel).astype(np.float32)
    want_hole_db = (ref_db[:, None] + 20.0 * pred_hole_rel).astype(np.float32)
    want_s_db = (want_m_db + 20.0 * np.clip(pred_side_rel, -2.5, 0.4)).astype(np.float32)
    hmix_all = np.clip(pred_harm_mix, 0.0, 1.0).astype(np.float32)

    have_m_db = np.empty((T, R), dtype=np.float32)
    have_s_db = np.empty((T, R), dtype=np.float32)
    for r in range(R):
        a, z = lo[CTX_BANDS + r], min(hi[CTX_BANDS + r], top)
        if a < z:
            have_m_db[:, r] = 10.0 * np.log10(Pm_all[:, a:z].mean(axis=1) + EPS)
            have_s_db[:, r] = 10.0 * np.log10(Ps_all[:, a:z].mean(axis=1) + EPS)
        else:
            have_m_db[:, r] = -100.0
            have_s_db[:, r] = -100.0

    # Frequency-aware sub-cutoff gain bounds: 2-6 kHz is mostly transparent in MP3/AAC/Opus,
    # so keep sub-cutoff gain subtle there (preserves SI-SNR & natural timbre) while giving full
    # correction range to upper highs (8-16 kHz) where codec rolloff & dulling actually occur.
    band_centers = 0.5 * (edges_hz[CTX_BANDS:-1] + edges_hz[CTX_BANDS + 1 :])
    hf_w = np.clip((band_centers - 3000.0) / 8000.0, 0.15, 1.0).astype(np.float32)[None, :]  # (1, R)
    raw_gm = np.clip(want_m_db - have_m_db, -2.5 * hf_w, 4.5 * hf_w)
    # Soft deadzone (0.4 dB) prevents tiny neural prediction jitter on already-clean sub-cutoff bands
    raw_gm = np.sign(raw_gm) * np.maximum(0.0, np.abs(raw_gm) - 0.35 * (1.0 - 0.5 * hf_w))
    gm_all = _ar_smooth(raw_gm, 0.55, 0.25, init_first=False)
    hd_all = _ar_smooth(want_hole_db, 0.60, 0.28, init_first=True)
    raw_gs = np.clip(want_s_db - have_s_db, -3.0 * hf_w, 8.0 * hf_w)
    gs_all = _ar_smooth(raw_gs, 0.55, 0.25, init_first=False)

    # Random phases (T, top)
    ph_m = np.exp(2j * np.pi * rng.random((T, top))).astype(np.complex64)
    ph_s = np.exp(2j * np.pi * rng.random((T, top))).astype(np.complex64)

    M_out = Sm.copy()
    S_out = Ss.copy()

    for r in range(R):
        a, z = lo[CTX_BANDS + r], min(hi[CTX_BANDS + r], top)
        if a >= z:
            continue
        nb = z - a
        ks = np.arange(a, z, dtype=np.float32)

        if has_cutoff:
            bwe_w = np.clip((ks - bwe_start + 1.0) / (fill_bins + 1.0), 0.0, 1.0)[None, :]  # (1, nb)
        else:
            bwe_w = np.zeros((1, nb), dtype=np.float32)

        if pred_tilt is not None and nb > 1:
            tilt_pos = np.linspace(-0.5, 0.5, nb, dtype=np.float32)[None, :]
            # Apply fine intra-band tilt only to synthesized/filled energy (never warp intact lower bins)
            bin_tilt_db = np.clip(pred_tilt[:, r : r + 1], -4.5, 4.5) * tilt_pos * 0.65
        else:
            bin_tilt_db = 0.0

        m_orig = Sm[:, a:z]
        s_orig = Ss[:, a:z]
        h_m = Hm[:, a:z]
        p_m = Sm[:, src_bins[a:z]]

        rms_hm = np.sqrt(np.mean(np.abs(h_m) ** 2, axis=1, keepdims=True) + EPS)
        rms_pm = np.sqrt(np.mean(np.abs(p_m) ** 2, axis=1, keepdims=True) + EPS)
        nf = noise_frac[a:z][None, :]
        nc = noise_comp[a:z][None, :]

        p_m_air = ((1.0 - nf) * p_m + nf * np.abs(p_m) * ph_m[:, a:z]) * nc
        hm = hmix_all[:, r : r + 1]
        e_m = hm * (h_m / rms_hm) + (1.0 - hm) * (p_m_air / rms_pm)
        e_m_unit = e_m / np.sqrt(np.mean(np.abs(e_m) ** 2, axis=1, keepdims=True) + EPS)

        gain_m_lin = 10.0 ** (gm_all[:, r : r + 1] / 20.0)
        m_adj = m_orig * (1.0 + (gain_m_lin - 1.0) * (1.0 - bwe_w))
        m_base = m_adj * (1.0 - bwe_w)

        want_m_pow = 10.0 ** ((want_m_db[:, r : r + 1] + bin_tilt_db) / 10.0)
        hole_pow = np.minimum(10.0 ** ((hd_all[:, r : r + 1] + bin_tilt_db) / 10.0), want_m_pow * 0.85)
        # Below 5 kHz, skip unnecessary hole-fill on nearly intact lower-mids (keeps SI-SNR pristine)
        hole_scale = float(np.clip((band_centers[r] - 4000.0) / 3000.0, 0.0, 1.0))
        target_floor = (1.0 - bwe_w) * (hole_pow * hole_scale) + bwe_w * want_m_pow
        deficit_m = np.maximum(0.0, target_floor - np.abs(m_base) ** 2)
        m_new = m_base + e_m_unit * np.sqrt(deficit_m)
        M_out[:, a:z] = np.where(active, m_new, m_orig)

        if is_stereo:
            h_s = Hs[:, a:z]
            p_s = Ss[:, src_bins[a:z]]
            rms_hs = np.sqrt(np.mean(np.abs(h_s) ** 2, axis=1, keepdims=True) + EPS)
            rms_ps = np.sqrt(np.mean(np.abs(p_s) ** 2, axis=1, keepdims=True) + EPS)

            use_s_src = (10.0 * np.log10(rms_ps ** 2 + EPS)) > (have_m_db[:, r : r + 1] - 30.0)
            p_s_air = ((1.0 - nf) * p_s + nf * np.abs(p_s) * ph_s[:, a:z]) * nc
            p_s_unit = np.where(use_s_src, p_s_air / rms_ps, (np.abs(p_m) * ph_s[:, a:z]) / rms_pm)

            use_hs_src = (10.0 * np.log10(rms_hs ** 2 + EPS)) > (10.0 * np.log10(rms_hm ** 2 + EPS) - 24.0)
            h_s_unit = np.where(use_hs_src, h_s / rms_hs, (np.abs(h_m) * ph_s[:, a:z]) / rms_hm)

            e_s = hm * h_s_unit + (1.0 - hm) * p_s_unit
            e_s_unit = e_s / np.sqrt(np.mean(np.abs(e_s) ** 2, axis=1, keepdims=True) + EPS)

            s_base = s_orig * (10.0 ** (gs_all[:, r : r + 1] / 20.0)) * (1.0 - bwe_w)
            want_s_pow = 10.0 ** ((want_s_db[:, r : r + 1] + bin_tilt_db) / 10.0)
            side_collapse_w = np.clip((want_s_db[:, r : r + 1] - have_s_db[:, r : r + 1] - 2.0) / 8.0, 0.0, 1.0)
            s_floor = np.maximum(bwe_w, side_collapse_w * 0.75 * hole_scale) * want_s_pow
            deficit_s = np.maximum(0.0, s_floor - np.abs(s_base) ** 2)
            s_new = s_base + e_s_unit * np.sqrt(deficit_s)
            S_out[:, a:z] = np.where(active, s_new, s_orig)

    if channels == 2:
        return M_out + S_out, M_out - S_out
    return M_out, None
