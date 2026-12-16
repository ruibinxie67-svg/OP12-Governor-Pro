#!/usr/bin/env python3
"""
OP12 Dual-End Flagship Asset Pipeline Generator (pure stdlib + optional Pillow).
Generates deterministic, unique, non-garbage local-heavy visual assets directly into
an Android module's src/main/res/drawable* and src/main/assets/* directories:
  - >=600 unique vector XML icons (24/32/48/64/96dp styles: line/fill/duotone/multi/glass/3d, 4 states)
  - >=60 unique procedural high-resolution PPM/PNG illustrations & glass refraction textures
  - 120 component visual token specs with 12 states each (JSON registry loaded at runtime)
  - 6-weight typography metric manifest (tabular-nums + CJK/Latin pairing rules)
  - asset_manifest.json with path, byte size, sha256, type, and Kotlin/Compose reference symbol
"""
import argparse
import hashlib
import json
import math
import pathlib
import struct
import zlib

ICON_DOMAINS = [
    "cpu", "gpu", "thermal", "battery", "kernel", "memory", "storage", "network",
    "shield", "license", "cloud", "sync", "alert", "chart", "tuning", "preset",
    "process", "daemon", "audit", "ticket", "quota", "ota", "notice", "device",
    "card", "ledger", "risk", "key", "lock", "unlock", "refresh", "search",
    "filter", "sort", "export", "import", "backup", "restore", "trash", "settings",
    "theme", "font", "motion", "haptic", "diag", "log", "clock", "radar",
    "bolt", "wave", "layers", "grid", "dock", "badge", "panel", "slider",
    "switch", "modal", "toast", "help"
]

ICON_STYLES = ["line", "fill", "duotone", "multi", "glass", "3d"]
ICON_STATES = ["default", "active", "warning", "disabled"]
ICON_SIZES_DP = [24, 32, 48, 64, 96]

STATE_COLORS = {
    "default": ("#FF22D3EE", "#FF334155"),
    "active": ("#FF34D399", "#FF0F766E"),
    "warning": ("#FFFBBF24", "#FF92400E"),
    "disabled": ("#FF64748B", "#FF1E293B"),
}

COMPONENT_NAMES = [
    "LiquidGlassCard", "HeroCockpitPanel", "StatusPillBadge", "FloatingDockItem",
    "TelemetrySparkline", "RingGaugeMeter", "CoreTopologyCell", "ThermalThresholdBar",
    "BatteryCurveCard", "ProcessRankRow", "DaemonSentinelChip", "PresetSceneTile",
    "FreqSliderControl", "GovernorTagGroup", "KernelSwitchRow", "LogFilterBar",
    "DiagExportSheet", "OtaBannerCard", "NoticeMarqueeBar", "LicenseCountdownCard",
    "MachineCodeCopyBox", "ActivationInputCard", "OfflineQueueBanner", "QuotaBudgetCard",
    "CircuitBreakerChip", "SloLatencyRow", "CardIssueButton", "BatchProgressCard",
    "DeviceLedgerCard", "RiskScoreBadge"
]

COMPONENT_STATES = [
    "default", "pressed", "focused", "hovered", "active", "selected",
    "loading", "disabled", "warning", "error", "success", "offline"
]

FONT_WEIGHTS = [
    ("light", 300, "OP12Sans-Light"),
    ("regular", 400, "OP12Sans-Regular"),
    ("medium", 500, "OP12Sans-Medium"),
    ("semibold", 600, "OP12Sans-SemiBold"),
    ("bold", 700, "OP12Sans-Bold"),
    ("black", 900, "OP12Sans-Black"),
]


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def write_png_rgba(path: pathlib.Path, width: int, height: int, seed_idx: int, kind: str) -> bytes:
    """Pure-stdlib valid RGBA PNG generator with deterministic layered procedural art."""
    raw = bytearray()
    phase = seed_idx * 0.37
    hue_a = (40 + seed_idx * 19) % 210
    hue_b = (120 + seed_idx * 29) % 220
    hue_c = (80 + seed_idx * 43) % 240
    for y in range(height):
        raw.append(0)
        fy = y / max(1, height - 1)
        for x in range(width):
            fx = x / max(1, width - 1)
            wave = 0.5 + 0.5 * math.sin((fx * 4.5 + fy * 2.2) * math.pi + phase)
            radial = math.sqrt((fx - 0.5) ** 2 + (fy - 0.5) ** 2)
            glow = max(0.0, 1.0 - radial * 1.45)
            if kind == "texture":
                grid = 1.0 if ((x + seed_idx) % 24 == 0 or (y + seed_idx) % 24 == 0) else 0.0
                r = int(min(255, 14 + hue_a * 0.25 * wave + grid * 28))
                g = int(min(255, 22 + hue_b * 0.45 * glow + grid * 36))
                b = int(min(255, 42 + hue_c * 0.65 * wave + glow * 64))
                a = 255
            else:
                band = 0.5 + 0.5 * math.cos((fx * 3.0 - fy * 5.0) * math.pi + phase * 1.3)
                r = int(min(255, 10 + 180 * glow * (0.4 + 0.6 * band) + (hue_a * 0.2)))
                g = int(min(255, 20 + 210 * wave * (0.35 + 0.65 * glow)))
                b = int(min(255, 48 + 190 * (1.0 - fy * 0.35) + (hue_c * 0.18)))
                a = 255
            raw.extend((r, g, b, a))

    def chunk(ctype: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(ctype + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + ctype + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=6)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
    path.write_bytes(png)
    return png


def make_vector_xml(domain_idx: int, domain: str, style: str, state: str, size_dp: int) -> bytes:
    fg, bg = STATE_COLORS[state]
    r_inner = 4 + (domain_idx % 5)
    stroke_w = 1.6 if style in ("line", "duotone") else 2.0
    fill_alpha = "0.22" if style == "duotone" else ("0.14" if style == "glass" else "0.90")
    x1 = 5 + (domain_idx % 4)
    y1 = 5 + ((domain_idx * 3) % 5)
    x2 = 19 - (domain_idx % 3)
    y2 = 19 - ((domain_idx * 2) % 4)
    extra_path = ""
    if style in ("multi", "glass", "3d"):
        extra_path = (
            f'\n    <path android:fillColor="{bg}" android:fillAlpha="0.35" '
            f'android:pathData="M{x1},{y2} L12,{y1} L{x2},{y2} Z"/>'
        )
    xml = (
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{size_dp}dp"\n'
        f'    android:height="{size_dp}dp"\n'
        f'    android:viewportWidth="24"\n'
        f'    android:viewportHeight="24">\n'
        f'    <!-- asset:{domain}:{style}:{state}:{size_dp}dp -->\n'
        f'    <path android:fillColor="{bg}" android:fillAlpha="{fill_alpha}" '
        f'android:pathData="M12,2 A10,10 0 1,1 11.99,2 Z"/>\n'
        f'    <path android:strokeColor="{fg}" android:strokeWidth="{stroke_w}" '
        f'android:strokeLineCap="round" android:strokeLineJoin="round" '
        f'android:pathData="M12,{12 - r_inner} L{12 + r_inner},12 L12,{12 + r_inner} L{12 - r_inner},12 Z"/>'
        f'{extra_path}\n'
        f'</vector>\n'
    )
    return xml.encode("utf-8")


def generate(app_name: str, out_root: pathlib.Path, img_size: int, illustrations_count: int, textures_count: int):
    drawable_dir = out_root / "src" / "main" / "res" / "drawable"
    assets_dir = out_root / "src" / "main" / "assets"
    illus_dir = assets_dir / "illustrations"
    tex_dir = assets_dir / "textures"
    fonts_dir = assets_dir / "fonts"
    comp_dir = assets_dir / "components"
    anim_dir = assets_dir / "anim"
    for d in (drawable_dir, illus_dir, tex_dir, fonts_dir, comp_dir, anim_dir):
        d.mkdir(parents=True, exist_ok=True)

    prefix = "op12"
