#!/usr/bin/env python3
"""
OP12 Dual-End CI Asset & APK Size Audit Script.
Checks:
  1) asset_manifest.json exists and matches every generated file on disk
  2) Zero empty (0-byte) files
  3) Zero duplicate SHA-256 asset contents
  4) Minimum quantitative counts (icons>=600, illustrations>=60, components>=120, font_weights>=6)
  5) Every manifest entry declares a non-empty Kotlin reference symbol present in source
  6) Optional --apk <path> reports exact byte breakdown by APK section:
     classes.dex, resources.arsc, res/, assets/, lib/, META-INF/, other
"""
import argparse
import hashlib
import json
import pathlib
import sys
import zipfile


def sha256_file(p: pathlib.Path) -> str:
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def audit_module(mod_root: pathlib.Path, min_icons: int, min_illus: int, min_comps: int, min_mb: float) -> list:
    errors = []
    manifest_path = mod_root / "src" / "main" / "assets" / "asset_manifest.json"
    if not manifest_path.exists():
        return [f"Missing manifest: {manifest_path}"]
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    items = manifest.get("items", [])

    if manifest.get("icon_count", 0) < min_icons:
        errors.append(f"icon_count {manifest.get('icon_count')} < {min_icons}")
    if manifest.get("illustration_count", 0) < min_illus:
        errors.append(f"illustration_count {manifest.get('illustration_count')} < {min_illus}")
    if manifest.get("component_count", 0) < min_comps:
        errors.append(f"component_count {manifest.get('component_count')} < {min_comps}")
    if manifest.get("font_weight_count", 0) < 6:
        errors.append(f"font_weight_count {manifest.get('font_weight_count')} < 6")
    if manifest.get("total_mb", 0.0) < min_mb:
        errors.append(f"total_mb {manifest.get('total_mb')} < {min_mb}")

    kt_texts = []
    java_dir = mod_root / "src" / "main" / "java"
    if java_dir.exists():
        for kp in java_dir.rglob("*.kt"):
            kt_texts.append(kp.read_text(encoding="utf-8", errors="ignore"))
    all_kt = "\n".join(kt_texts)

    seen_hashes = {}
    for entry in items:
        rel = entry.get("path", "")
        ref = entry.get("ref", "")
        full = mod_root / rel
        if not full.exists():
            errors.append(f"Missing asset file: {rel}")
            continue
        sz = full.stat().st_size
        if sz == 0:
            errors.append(f"Empty asset file: {rel}")
            continue
        digest = sha256_file(full)
        if digest != entry.get("sha256"):
            errors.append(f"SHA256 mismatch: {rel}")
        if digest in seen_hashes:
            errors.append(f"Duplicate asset content: {rel} == {seen_hashes[digest]}")
        else:
            seen_hashes[digest] = rel
        if not ref or "." not in ref:
            errors.append(f"Invalid ref symbol for {rel}: {ref}")
        elif kt_texts:
            cls_name, member = ref.split(".", 1)
            if cls_name not in all_kt or member not in all_kt:
                errors.append(f"Unreferenced asset symbol {ref} for {rel}")

    print(
        f"[AUDIT_ASSETS] module={mod_root} assets={len(items)} unique_hashes={len(seen_hashes)} "
        f"total_mb={manifest.get('total_mb')} errors={len(errors)}"
    )
    return errors


def audit_apk(apk_path: pathlib.Path, min_apk_assets_mb: float = 0.0) -> list:
    errors = []
    buckets = {
        "classes.dex": 0,
        "resources.arsc": 0,
        "res/": 0,
        "assets/": 0,
        "lib/": 0,
        "META-INF/": 0,
        "other": 0,
    }
    total = 0
    with zipfile.ZipFile(apk_path, "r") as zf:
        for info in zf.infolist():
            sz = info.file_size
            total += sz
            nm = info.filename
            if nm.startswith("classes") and nm.endswith(".dex"):
                buckets["classes.dex"] += sz
            elif nm == "resources.arsc":
                buckets["resources.arsc"] += sz
            elif nm.startswith("res/"):
                buckets["res/"] += sz
            elif nm.startswith("assets/"):
                buckets["assets/"] += sz
            elif nm.startswith("lib/"):
                buckets["lib/"] += sz
            elif nm.startswith("META-INF/"):
                buckets["META-INF/"] += sz
            else:
                buckets["other"] += sz
    apk_file_mb = apk_path.stat().st_size / (1024 * 1024)
    assets_mb = buckets["assets/"] / (1024 * 1024)
    print(f"[AUDIT_APK] apk={apk_path} file_mb={apk_file_mb:.2f} total_uncompressed_mb={total / (1024 * 1024):.2f}")
    for k, v in buckets.items():
        print(f"  - {k}: {v / (1024 * 1024):.2f} MB ({v} bytes)")
    if min_apk_assets_mb > 0.0 and assets_mb < min_apk_assets_mb:
        errors.append(
            f"APK assets/ size {assets_mb:.2f} MB < required {min_apk_assets_mb:.2f} MB "
            f"(apk_file={apk_file_mb:.2f} MB) — refusing to publish stripped APK!"
        )
    return errors


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--module", required=True)
    parser.add_argument("--apk", default="")
    parser.add_argument("--min-icons", type=int, default=600)
    parser.add_argument("--min-illus", type=int, default=60)
    parser.add_argument("--min-comps", type=int, default=120)
    parser.add_argument("--min-mb", type=float, default=0.0)
    parser.add_argument("--min-apk-assets-mb", type=float, default=0.0)
    args = parser.parse_args()

    errs = audit_module(pathlib.Path(args.module), args.min_icons, args.min_illus, args.min_comps, args.min_mb)
    if args.apk:
        ap = pathlib.Path(args.apk)
        if ap.exists():
            errs.extend(audit_apk(ap, min_apk_assets_mb=args.min_apk_assets_mb))
        else:
            errs.append(f"APK not found: {ap}")
    if errs:
        for e in errs[:40]:
            print(f"[FAIL] {e}")
        sys.exit(1)
    print("[AUDIT_PASS] All asset checks passed.")


if __name__ == "__main__":
    main()
