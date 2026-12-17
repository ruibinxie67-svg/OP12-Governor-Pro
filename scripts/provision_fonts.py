#!/usr/bin/env python3
"""
OP12 Dual-End 6-Weight Local CJK+Latin Font Provisioning & Verification Script (pure stdlib).
Manages 6 genuinely distinct static SIL-OFL font weights (Noto Sans SC SubsetOTF)
under src/main/assets/fonts/:
  - OP12Sans-Light.otf     (weight 300)
  - OP12Sans-DemiLight.otf (weight 350 / semi-regular display)
  - OP12Sans-Regular.otf   (weight 400)
  - OP12Sans-Medium.otf    (weight 500)
  - OP12Sans-Bold.otf      (weight 700)
  - OP12Sans-Black.otf     (weight 900)
Every weight maps to a distinct upstream binary so SHA-256 hashes never collide.
When asset_manifest.json exists, updates font_metrics.json hash and registers all
present font files so downstream asset audits stay strictly consistent.
"""
import argparse
import hashlib
import json
import pathlib
import sys
import urllib.request

WEIGHT_SPECS = [
    ("light", 300, "OP12Sans-Light.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-Light.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-Light.otf"),
    ("demilight", 350, "OP12Sans-DemiLight.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-DemiLight.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-DemiLight.otf"),
    ("regular", 400, "OP12Sans-Regular.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-Regular.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-Regular.otf"),
    ("medium", 500, "OP12Sans-Medium.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-Medium.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-Medium.otf"),
    ("bold", 700, "OP12Sans-Bold.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-Bold.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-Bold.otf"),
    ("black", 900, "OP12Sans-Black.otf", "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/SC/NotoSansSC-Black.otf", "https://cdn.jsdelivr.net/gh/notofonts/noto-cjk/Sans/SubsetOTF/SC/NotoSansSC-Black.otf"),
]


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def download_with_fallback(urls: list[str], timeout_sec: int = 60) -> tuple[bytes | None, str]:
    last_err = "unknown"
    for url in urls:
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "OP12-Font-Provisioner/2.1"})
            with urllib.request.urlopen(req, timeout=timeout_sec) as resp:
                blob = resp.read()
            if len(blob) > 16384:
                return blob, "downloaded"
            last_err = f"download_too_small:{len(blob)}"
        except Exception as exc:
            last_err = f"download_failed:{type(exc).__name__}"
    return None, last_err


def sync_asset_manifest(mod_root: pathlib.Path, metrics_bytes: bytes, weights_out: list[dict]) -> None:
    manifest_path = mod_root / "src" / "main" / "assets" / "asset_manifest.json"
    if not manifest_path.exists():
        return
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    ref_class = manifest.get("ref_class", "Op12AssetCatalog")
    metrics_rel = "src/main/assets/fonts/font_metrics.json"
    metrics_ref = f"{ref_class}.FONT_METRICS_PATH"

    items = [
        it for it in manifest.get("items", [])
        if it.get("type") != "font_otf" and it.get("path") != metrics_rel
    ]
    items.append({
        "path": metrics_rel,
        "type": "font_metrics",
        "size_bytes": len(metrics_bytes),
        "sha256": sha256_bytes(metrics_bytes),
        "ref": metrics_ref,
    })
    for w in weights_out:
        if w["size_bytes"] > 0 and w["sha256"]:
            items.append({
                "path": f"src/main/assets/fonts/{w['file']}",
                "type": "font_otf",
                "size_bytes": w["size_bytes"],
                "sha256": w["sha256"],
                "ref": metrics_ref,
            })

    total_bytes = sum(int(it.get("size_bytes", 0)) for it in items)
    manifest["items"] = items
    manifest["total_assets"] = len(items)
    manifest["total_bytes"] = total_bytes
    manifest["total_mb"] = round(total_bytes / (1024 * 1024), 3)
    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"[MANIFEST_SYNC] updated={manifest_path} assets={len(items)} total_mb={manifest['total_mb']}")


def provision_fonts(mod_root: pathlib.Path, do_download: bool, require_files: bool) -> int:
    fonts_dir = mod_root / "src" / "main" / "assets" / "fonts"
    fonts_dir.mkdir(parents=True, exist_ok=True)
    metrics_path = fonts_dir / "font_metrics.json"

    weights_out = []
    seen_hashes: set[str] = set()
    dup_hashes = 0
    missing = 0
    total_bytes = 0

    for name, weight, filename, primary_url, fallback_url in WEIGHT_SPECS:
        fpath = fonts_dir / filename
        status = "present"
        size_b = 0
        digest = ""
        if not fpath.exists() and do_download:
            blob, status = download_with_fallback([primary_url, fallback_url])
            if blob is not None:
                fpath.write_bytes(blob)
        if fpath.exists() and fpath.stat().st_size > 0:
            raw = fpath.read_bytes()
            size_b = len(raw)
            digest = sha256_bytes(raw)
            if digest in seen_hashes:
                dup_hashes += 1
                status = "duplicate_hash"
            seen_hashes.add(digest)
            total_bytes += size_b
        else:
            missing += 1
            if status == "present":
                status = "missing"
        weights_out.append({
            "name": name,
            "weight": weight,
            "file": filename,
            "line_height_ratio": 1.38,
            "size_bytes": size_b,
            "sha256": digest,
            "status": status,
        })

    spec = {
        "family": "OP12Sans",
        "source_family": "Noto Sans SC SubsetOTF (SIL OFL 1.1)",
        "tabular_nums": True,
        "cjk_latin_pairing": True,
        "weight_count": len(weights_out),
        "present_count": len(weights_out) - missing,
        "unique_hash_count": len(seen_hashes),
        "duplicate_hash_count": dup_hashes,
        "total_font_bytes": total_bytes,
        "total_font_mb": round(total_bytes / (1024 * 1024), 3),
        "weights": weights_out,
    }
    metrics_bytes = json.dumps(spec, ensure_ascii=False, indent=2).encode("utf-8")
    metrics_path.write_bytes(metrics_bytes)
    sync_asset_manifest(mod_root, metrics_bytes, weights_out)
    print(
        f"[FONT_AUDIT] module={mod_root} weights={len(weights_out)} "
        f"present={len(weights_out) - missing} missing={missing} "
        f"dup_hashes={dup_hashes} total_mb={spec['total_font_mb']}"
    )
    if dup_hashes > 0:
        print(f"[FAIL] Detected {dup_hashes} duplicate font SHA-256 hashes in {fonts_dir}")
        return 1
    if require_files and missing > 0:
        print(f"[FAIL] {missing} font files missing in {fonts_dir}")
        return 1
    return 0


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--module", required=True, help="Path to Android app module root")
    parser.add_argument("--download", action="store_true", help="Download 6 distinct static font files in CI")
    parser.add_argument("--require-files", action="store_true", help="Fail if any weight file is absent")
    args = parser.parse_args()
    sys.exit(provision_fonts(pathlib.Path(args.module), args.download, args.require_files))


if __name__ == "__main__":
    main()
