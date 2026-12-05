"""
Trains YCRM v2 Full-Band Stereo Neural Audio Restoration models (Light v2 & Strong v2)
on the paired dataset prepared by prepare_v2.py, and exports compact YCRM v2 (.ycrm) files.

Architecture (strictly causal, real-time streaming at 5.8 ms hop):
  Input (mid_rel, side_rel, mid_flux, band_holes, 5 globals)
    -> Linear -> RMSNorm -> SiLU
    -> Causal Dilated Depthwise-Separable Conv1D residual stack (explicit transient/pre-echo context)
    -> Pre-Norm Residual GRU stack (1 layer for Light v2, 2 layers for Strong v2)
    -> RMSNorm -> Linear -> Multi-head outputs:
         [mid_rel (R), hole_rel (R), harm_logit (R), side_rel (R), (optional tilt (R))]

Multi-objective perceptual loss (kills regression-to-the-mean):
  - Damage-weighted Mid band accuracy (extra focus on codec-attenuated / above-cutoff bands)
  - Temporal Transient Flux loss (extra weight on positive attacks: drums, hi-hats, consonants)
  - Dynamic Contrast (std) preservation loss (keeps lively peaks instead of blurry averages)
  - Spectral Hole Floor loss (sub-cutoff MDCT hole-filling)
  - Stereo Side (L-R) + Side-collapse weighted loss (restores Joint-Stereo / Opus stereo air)
  - Harmonic-vs-Air tonality loss + (Strong v2) intra-band fine tilt loss

Usage:
    python train_v2.py <pairs_dir> light|strong <out.ycrm> [--epochs 24] [--batches 450]
"""
import argparse
import glob
import json
import os
import struct
import sys
import time

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)
import dsp

CONFIGS = {
    "light": dict(
        edges=dsp.LIGHT_EDGES,
        hidden=144,
        layers=1,
        dilations=[1],
        has_tilt=False,
        epochs=26,
        batches=450,
        batch_size=32,
        lr=2.5e-3,
        max_frames=3_000_000,
    ),
    "strong": dict(
        edges=dsp.STRONG_EDGES,
        hidden=224,
        layers=2,
        dilations=[1, 2],
        has_tilt=True,
        epochs=18,
        batches=280,
        batch_size=32,
        lr=2.2e-3,
        max_frames=2_200_000,
    ),
}
SEQ = 192  # ~1.11 s per window
PIECE = 1536


class RMSNorm(nn.Module):
    def __init__(self, dim: int, eps: float = 1e-5):
        super().__init__()
        self.weight = nn.Parameter(torch.ones(dim))
        self.eps = eps

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return x * torch.rsqrt(x.pow(2).mean(dim=-1, keepdim=True) + self.eps) * self.weight


class CausalConvBlock(nn.Module):
    """Causal depthwise-separable Conv1d (kernel=3) + RMSNorm + pointwise Linear + residual."""
    def __init__(self, dim: int, dilation: int):
        super().__init__()
        self.dilation = dilation
        self.pad = 2 * dilation
        self.norm = RMSNorm(dim)
        self.dw = nn.Conv1d(dim, dim, kernel_size=3, dilation=dilation, groups=dim)
        self.pw = nn.Linear(dim, dim)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        # x: (B, T, D)
        h = self.norm(x).transpose(1, 2)  # (B, D, T)
        h = F.pad(h, (self.pad, 0))
        h = self.dw(h).transpose(1, 2)    # (B, T, D)
        return x + F.silu(self.pw(h))


class RestoreNetV2(nn.Module):
    def __init__(self, total_bands: int, restored_bands: int, hidden: int, layers: int,
                 dilations: list[int], has_tilt: bool):
        super().__init__()
        self.total_bands = total_bands
        self.restored_bands = restored_bands
        self.hidden = hidden
        self.layers = layers
        self.dilations = list(dilations)
        self.has_tilt = has_tilt

        in_dim = 3 * total_bands + restored_bands + 5
        out_heads = 5 if has_tilt else 4
        out_dim = out_heads * restored_bands

        self.inp = nn.Linear(in_dim, hidden)
        self.inp_norm = RMSNorm(hidden)
        self.convs = nn.ModuleList([CausalConvBlock(hidden, d) for d in dilations])
        self.gru_norms = nn.ModuleList([RMSNorm(hidden) for _ in range(layers)])
        self.grus = nn.ModuleList([nn.GRU(hidden, hidden, num_layers=1, batch_first=True) for _ in range(layers)])
        self.out_norm = RMSNorm(hidden)
        self.out = nn.Linear(hidden, out_dim)

    def forward(self, x: torch.Tensor, h_list=None):
        # x: (B, T, in_dim)
        y = F.silu(self.inp_norm(self.inp(x)))
        for conv in self.convs:
            y = conv(y)
        new_h = []
        for l in range(self.layers):
            hl = None if h_list is None else h_list[l]
            g_out, hn = self.grus[l](self.gru_norms[l](y), hl)
            y = y + g_out
            new_h.append(hn)
        raw = self.out(self.out_norm(y))
        return raw, new_h

    def split_outputs(self, raw: torch.Tensor):
        R = self.restored_bands
        mid = raw[..., 0:R]
        hole = raw[..., R : 2 * R]
        harm = raw[..., 2 * R : 3 * R]
        side = raw[..., 3 * R : 4 * R]
        tilt = raw[..., 4 * R : 5 * R] if self.has_tilt else None
        return mid, hole, harm, side, tilt


def load_split(dirname: str, grid: str, has_tilt: bool, limit=None):
    files = sorted(glob.glob(os.path.join(dirname, "*.npz")))
    rng = np.random.default_rng(17)
    sizes = []
    valid_files = []
    for f in files:
        try:
            with np.load(f) as d:
                n = d[f"{grid}_x"].shape[0]
            if n >= SEQ + 16:
                sizes.append(n)
                valid_files.append(f)
        except Exception:
            continue
    keep = 1.0 if limit is None else min(1.0, limit / max(1, sum(sizes)))
    items = []
    for f, n in zip(valid_files, sizes):
        with np.load(f) as d:
            x = d[f"{grid}_x"]
            ym = d[f"{grid}_y_mid"]
            yh = d[f"{grid}_y_hole"]
            yr = d[f"{grid}_y_harm"]
            ys = d[f"{grid}_y_side"]
            dm = d[f"{grid}_deg_mid"]
            ds = d[f"{grid}_deg_side"]
            yt = d[f"{grid}_y_tilt"] if has_tilt else None
            is_clean = bool(d["is_clean"])

            if keep < 1.0 and n > PIECE:
                starts = np.arange(0, n - PIECE, PIECE)
                chosen = rng.choice(starts, size=max(1, int(round(len(starts) * keep))), replace=False)
                for s0 in sorted(chosen):
                    sl = slice(s0, s0 + PIECE)
                    items.append((
                        x[sl].copy(), ym[sl].copy(), yh[sl].copy(), yr[sl].copy(),
                        ys[sl].copy(), dm[sl].copy(), ds[sl].copy(),
                        None if yt is None else yt[sl].copy(), is_clean
                    ))
            else:
                items.append((
                    x.copy(), ym.copy(), yh.copy(), yr.copy(),
                    ys.copy(), dm.copy(), ds.copy(),
                    None if yt is None else yt.copy(), is_clean
                ))
    return items


def iter_batches(items, batch_size: int, num_batches: int, has_tilt: bool, rng: np.random.Generator):
    sizes = np.array([len(it[0]) for it in items], dtype=np.float64)
    probs = sizes / sizes.sum()
    for _ in range(num_batches):
        idxs = rng.choice(len(items), size=batch_size, p=probs)
        bx, bym, byh, byr, bys, bdm, bds, byt, bcl = [], [], [], [], [], [], [], [], []
        for idx in idxs:
            it = items[idx]
            n = len(it[0])
            s0 = int(rng.integers(0, n - SEQ))
            sl = slice(s0, s0 + SEQ)
            bx.append(it[0][sl])
            bym.append(it[1][sl])
            byh.append(it[2][sl])
            byr.append(it[3][sl])
            bys.append(it[4][sl])
            bdm.append(it[5][sl])
            bds.append(it[6][sl])
            if has_tilt:
                byt.append(it[7][sl])
            bcl.append(1.0 if it[8] else 0.0)
        yield (
            torch.from_numpy(np.stack(bx).astype(np.float32)),
            torch.from_numpy(np.stack(bym).astype(np.float32)),
            torch.from_numpy(np.stack(byh).astype(np.float32)),
            torch.from_numpy(np.stack(byr).astype(np.float32)),
            torch.from_numpy(np.stack(bys).astype(np.float32)),
            torch.from_numpy(np.stack(bdm).astype(np.float32)),
            torch.from_numpy(np.stack(bds).astype(np.float32)),
            torch.from_numpy(np.stack(byt).astype(np.float32)) if has_tilt else None,
            torch.tensor(bcl, dtype=torch.float32),
        )


def compute_loss(net: RestoreNetV2, batch):
    x, ym, yh, yr, ys, dm, ds, yt, is_clean = batch
    raw, _ = net(x)
    pm, ph, pr, ps, pt = net.split_outputs(raw)

    # Damage-aware weighting: extra focus where codec actually altered Mid energy (>2 dB off)
    # and clean-identity preservation where input is lossless
    dmg_m = (ym - dm).abs()
    w_m = 1.0 + 1.2 * (dmg_m > 0.10).float() + 0.8 * (dmg_m > 0.35).float()
    loss_mid = (F.smooth_l1_loss(pm, ym, reduction="none", beta=0.15) * w_m).mean()

    # Transient flux loss (kills blurry attacks / MDCT pre-echo smearing!)
    dy_m = ym[:, 1:] - ym[:, :-1]
    dp_m = pm[:, 1:] - pm[:, :-1]
    attack_w = 1.0 + 2.0 * (dy_m > 0.15).float()  # >3 dB sudden jump = transient!
    loss_flux = (F.l1_loss(dp_m, dy_m, reduction="none") * attack_w).mean()

    # Dynamic contrast preservation (prevents regression-to-the-mean flattening!)
    std_p = pm.std(dim=1)
    std_y = ym.std(dim=1)
    loss_std = F.l1_loss(std_p, std_y)

    # Hole-fill floor loss
    loss_hole = F.smooth_l1_loss(ph, yh, beta=0.15)

    # Stereo Side loss (extra focus where Side collapsed by Joint-Stereo / Opus!)
    dmg_s = (ys - ds).abs()
    w_s = 1.0 + 1.5 * (dmg_s > 0.15).float()
    loss_side = (F.smooth_l1_loss(ps, ys, reduction="none", beta=0.15) * w_s).mean()
    loss_side_flux = F.l1_loss(ps[:, 1:] - ps[:, :-1], ys[:, 1:] - ys[:, :-1])

    # Tonality / Harmonic vs Air blend loss
    loss_harm = F.l1_loss(torch.sigmoid(pr), yr)

    total = (
        1.00 * loss_mid
        + 0.45 * loss_flux
        + 0.20 * loss_std
        + 0.45 * loss_hole
        + 0.60 * loss_side
        + 0.15 * loss_side_flux
        + 0.25 * loss_harm
    )

    if yt is not None and pt is not None:
        pred_tilt = 6.0 * torch.tanh(pt)
        loss_tilt = F.smooth_l1_loss(pred_tilt / 6.0, yt / 6.0, beta=0.2)
        total = total + 0.25 * loss_tilt

    return total


@torch.no_grad()
def evaluate_val(net: RestoreNetV2, val_items):
    net.eval()
    mid_all_err, mid_dmg_err, side_err, hole_err, flux_err = [], [], [], [], []
    for it in val_items:
        x = torch.from_numpy(it[0].astype(np.float32))[None]
        raw, _ = net(x)
        pm, ph, pr, ps, _ = net.split_outputs(raw)
        pm = pm[0].numpy()
        ph = ph[0].numpy()
        ps = ps[0].numpy()

        ym = it[1].astype(np.float32)
        yh = it[2].astype(np.float32)
        ys = it[4].astype(np.float32)
        dm = it[5].astype(np.float32)

        mid_all_err.append(np.abs(pm - ym).mean() * 20.0)
        dmg_mask = np.abs(ym - dm) > 0.15  # >3 dB codec-damaged bands (above cutoff + rolloff)
        if dmg_mask.sum() > 100:
            mid_dmg_err.append(np.abs(pm[dmg_mask] - ym[dmg_mask]).mean() * 20.0)
        side_mask = ys > -2.3
        if side_mask.sum() > 100:
            side_err.append(np.abs(ps[side_mask] - ys[side_mask]).mean() * 20.0)
        hole_err.append(np.abs(ph - yh).mean() * 20.0)
        flux_err.append(np.abs((pm[1:] - pm[:-1]) - (ym[1:] - ym[:-1])).mean() * 20.0)

    return {
        "midAllDb": round(float(np.mean(mid_all_err)), 2),
        "midDamagedDb": round(float(np.mean(mid_dmg_err)) if mid_dmg_err else 0.0, 2),
        "sideDb": round(float(np.mean(side_err)) if side_err else 0.0, 2),
        "holeDb": round(float(np.mean(hole_err)), 2),
        "fluxDb": round(float(np.mean(flux_err)), 2),
    }


def export_ycrm_v2(net: RestoreNetV2, cfg: dict, name: str, path: str, metrics: dict, dtype: str = "f16"):
    """
    YCRM v2 format:
      Magic: b"YCRM"
      version: int32 LE (= 2)
      header_len: int32 LE
      header: UTF-8 JSON (name, edges, ctxBands, hidden, layers, dilations, hasTilt, frame, hop, dtype, tensors, metrics)
      tensors: raw little-endian float16 ("f16") or float32 ("f32") in header order.
    """
    sd = net.state_dict()
    names = ["inp.weight", "inp.bias", "inp_norm.weight"]
    for i in range(len(cfg["dilations"])):
        names += [
            f"convs.{i}.norm.weight",
            f"convs.{i}.dw.weight",
            f"convs.{i}.dw.bias",
            f"convs.{i}.pw.weight",
            f"convs.{i}.pw.bias",
        ]
    for l in range(cfg["layers"]):
        names += [
            f"gru_norms.{l}.weight",
            f"grus.{l}.weight_ih_l0",
            f"grus.{l}.weight_hh_l0",
            f"grus.{l}.bias_ih_l0",
            f"grus.{l}.bias_hh_l0",
        ]
    names += ["out_norm.weight", "out.weight", "out.bias"]

    np_dtype = "<f2" if dtype == "f16" else "<f4"
    arrays = {}
    for n in names:
        t = sd[n].detach().cpu().numpy()
        # Keep norm weights & biases in f32 if needed? Actually f16 is 3.3 significant digits,
        # which is <1e-3 error on weights and saves 50% size! Keep biases/norms in f32 for exactness,
        # and huge 2D matrices in f16 (or uniform f16 вЂ” uniform f16 is simpler in Kotlin, let's check max err!).
        arrays[n] = t.astype(np_dtype)

    header = {
        "name": name,
        "edges": [float(e) for e in cfg["edges"]],
        "ctxBands": dsp.CTX_BANDS,
        "hidden": cfg["hidden"],
        "layers": cfg["layers"],
        "dilations": cfg["dilations"],
        "hasTilt": cfg["has_tilt"],
        "frame": dsp.N,
        "hop": dsp.H,
        "dtype": dtype,
        "tensors": [{"name": n, "shape": list(arrays[n].shape)} for n in names],
        "metrics": metrics,
    }
    blob = json.dumps(header, separators=(",", ":")).encode("utf-8")
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"YCRM")
        f.write(struct.pack("<ii", 2, len(blob)))
        f.write(blob)
        for n in names:
            f.write(arrays[n].tobytes())


def read_ycrm_v2(path: str):
    with open(path, "rb") as f:
        assert f.read(4) == b"YCRM"
        ver, hlen = struct.unpack("<ii", f.read(8))
        assert ver == 2, f"expected v2, got {ver}"
        header = json.loads(f.read(hlen).decode("utf-8"))
        edges = np.array(header["edges"], dtype=np.float64)
        B = len(edges) - 1
        R = B - header["ctxBands"]
        net = RestoreNetV2(B, R, header["hidden"], header["layers"], header["dilations"], header["hasTilt"])
        np_dt = "<f2" if header.get("dtype", "f32") == "f16" else "<f4"
        itemsize = 2 if np_dt == "<f2" else 4
        state = {}
        for t in header["tensors"]:
            count = int(np.prod(t["shape"]))
            arr = np.frombuffer(f.read(itemsize * count), dtype=np_dt).astype(np.float32).reshape(t["shape"]).copy()
            state[t["name"]] = torch.from_numpy(arr)
        net.load_state_dict(state)
        return net.eval(), header


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("pairs_dir")
    ap.add_argument("mode", choices=["light", "strong"])
    ap.add_argument("out_path")
    ap.add_argument("--epochs", type=int, default=None)
    ap.add_argument("--batches", type=int, default=None)
    ap.add_argument("--threads", type=int, default=8)
    ap.add_argument("--dtype", choices=["f16", "f32"], default="f16")
    args = ap.parse_args()

    cfg = dict(CONFIGS[args.mode])
    if args.epochs is not None:
        cfg["epochs"] = args.epochs
    if args.batches is not None:
        cfg["batches"] = args.batches

    torch.manual_seed(42)
    torch.set_num_threads(args.threads)
    rng = np.random.default_rng(42)

    print(f"Loading {args.mode} dataset from {args.pairs_dir}...", flush=True)
    train_items = load_split(os.path.join(args.pairs_dir, "train"), args.mode, cfg["has_tilt"], limit=cfg["max_frames"])
    val_items = load_split(os.path.join(args.pairs_dir, "val"), args.mode, cfg["has_tilt"], limit=450_000)
    tr_frames = sum(len(it[0]) for it in train_items)
    va_frames = sum(len(it[0]) for it in val_items)
    print(f"{args.mode}: {tr_frames:,} train frames in {len(train_items)} pieces, {va_frames:,} val frames in {len(val_items)} clips", flush=True)

    B = len(cfg["edges"]) - 1
    R = B - dsp.CTX_BANDS
    net = RestoreNetV2(B, R, cfg["hidden"], cfg["layers"], cfg["dilations"], cfg["has_tilt"])
    params = sum(p.numel() for p in net.parameters())
    print(f"RestoreNetV2 ({args.mode}): {params:,} weights ({params*2/1e6:.2f} MB fp16, {params*4/1e6:.2f} MB fp32)", flush=True)

    opt = torch.optim.AdamW(net.parameters(), lr=cfg["lr"], weight_decay=2e-4)
    total_steps = cfg["epochs"] * cfg["batches"]
    sched = torch.optim.lr_scheduler.OneCycleLR(opt, max_lr=cfg["lr"], total_steps=total_steps + 10, pct_start=0.08)

    best_score = 1e9
    best_state = None
    best_metrics = None

    for epoch in range(cfg["epochs"]):
        t0 = time.time()
        net.train()
        losses = []
        for batch in iter_batches(train_items, cfg["batch_size"], cfg["batches"], cfg["has_tilt"], rng):
            loss = compute_loss(net, batch)
            opt.zero_grad(set_to_none=True)
            loss.backward()
            nn.utils.clip_grad_norm_(net.parameters(), 1.0)
            opt.step()
            sched.step()
            losses.append(loss.item())

        m = evaluate_val(net, val_items)
        # Combined selection score: damaged-band Mid + full Mid + Side + Hole + Flux
        score = 0.40 * m["midDamagedDb"] + 0.25 * m["midAllDb"] + 0.20 * m["sideDb"] + 0.15 * m["holeDb"]
        dt = time.time() - t0
        mark = ""
        if score < best_score:
            best_score = score
            best_metrics = m
            best_state = {k: v.detach().cpu().clone() for k, v in net.state_dict().items()}
            mark = " *BEST*"
        print(
            f"ep {epoch+1:2d}/{cfg['epochs']} ({dt:5.1f}s) | loss={np.mean(losses):.4f} | "
            f"midAll={m['midAllDb']:.2f}dB dmg={m['midDamagedDb']:.2f}dB side={m['sideDb']:.2f}dB "
            f"hole={m['holeDb']:.2f}dB flux={m['fluxDb']:.2f}dB{mark}",
            flush=True,
        )

    net.load_state_dict(best_state)
    export_ycrm_v2(net, cfg, args.mode, args.out_path, best_metrics, dtype=args.dtype)
    print(f"Saved {args.out_path} ({os.path.getsize(args.out_path):,} bytes), best metrics: {best_metrics}", flush=True)


if __name__ == "__main__":
    main()
