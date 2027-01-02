#!/usr/bin/env python3
"""Unit tests for catalog-static/scripts/build_catalog.py."""

from __future__ import annotations

import hashlib
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw

SCRIPTS_DIR = Path(__file__).resolve().parent
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import build_catalog  # noqa: E402


def _make_rgba_webp(path: Path, size: tuple[int, int] = (512, 512), color: tuple[int, int, int, int] = (255, 120, 40, 255)) -> None:
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    margin = max(4, size[0] // 8)
    draw.ellipse((margin, margin, size[0] - margin, size[1] - margin), fill=color)
    img.save(path, format="WEBP", quality=80)


def _create_sample_pack(root: Path, pack_id: str = "pack_sample_test", sticker_count: int = 2) -> Path:
    pack_dir = root / "packs" / pack_id
    pack_dir.mkdir(parents=True, exist_ok=True)
    _make_rgba_webp(pack_dir / "cover.webp", color=(50, 140, 255, 255))

    stickers = []
    for idx in range(1, sticker_count + 1):
        filename = f"{idx:02d}_item.webp"
        _make_rgba_webp(
            pack_dir / filename,
            color=((idx * 60) % 255, (idx * 90) % 255, 200, 255),
        )
        stickers.append(
            {
                "sticker_id": f"{pack_id}_{idx:02d}",
                "file": filename,
                "tags": ["test", f"muc {idx}"],
            }
        )

    manifest = {
        "schema_version": 1,
        "pack_id": pack_id,
        "name": "Sample Pack",
        "author": "Kmoji Test",
        "license": "CC0",
        "attribution_url": "https://example.com",
        "category": "daily",
        "version": 1,
        "cover_file": "cover.webp",
        "stickers": stickers,
    }
    (pack_dir / "pack.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    return pack_dir


def _sha256_file(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class BuildCatalogTest(unittest.TestCase):
    def test_build_and_check_pass_with_valid_metadata(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=5)

            catalog = build_catalog.build_catalog(root)
            self.assertEqual(catalog["schema_version"], 1)
            self.assertEqual(len(catalog["categories"]), 5)
            self.assertEqual(len(catalog["packs"]), 1)

            errors = build_catalog.check_catalog(root)
            self.assertEqual(errors, [])

            # CLI --check exits 0
            exit_code = build_catalog.main(["--root", str(root), "--check"])
            self.assertEqual(exit_code, 0)

            pack = catalog["packs"][0]
            self.assertEqual(pack["sticker_count"], 5)
            for field in ("cover_url", "manifest_url", "download_url"):
                self.assertFalse(pack[field].startswith("/"), f"{field} has leading '/'")
            self.assertEqual(len(pack["preview_urls"]), 4)
            for p_url in pack["preview_urls"]:
                self.assertFalse(p_url.startswith("/"), "preview_url has leading '/'")
                with Image.open(root / p_url) as preview:
                    self.assertEqual(preview.format, "WEBP")
                    self.assertEqual(preview.mode, "RGBA")
                    self.assertEqual(preview.size, (160, 160))

            zip_path = root / pack["download_url"]
            self.assertEqual(pack["sha256"], _sha256_file(zip_path))
            self.assertEqual(pack["size_bytes"], zip_path.stat().st_size)

            manifest = json.loads((pack_dir / "pack.json").read_text(encoding="utf-8"))
            self.assertEqual(len(manifest["stickers"]), 5)
            for sticker in manifest["stickers"]:
                sticker_path = pack_dir / sticker["file"]
                self.assertEqual(sticker["sha256"], _sha256_file(sticker_path))
                self.assertEqual(sticker["size_bytes"], sticker_path.stat().st_size)
                self.assertRegex(sticker["sha256"], r"^[0-9a-f]{64}$")

            # Deterministic ZIP check: rebuilding produces identical bytes
            first_zip_bytes = zip_path.read_bytes()
            build_catalog.build_catalog(root)
            second_zip_bytes = zip_path.read_bytes()
            self.assertEqual(first_zip_bytes, second_zip_bytes)

    def test_rejects_oversized_webp(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=1)

            # Build valid random noise image that exceeds 250 KB even as WebP.
            import os

            raw = os.urandom(512 * 512 * 4)
            noisy = Image.frombytes("RGBA", (512, 512), raw)
            oversized = pack_dir / "01_item.webp"
            noisy.save(oversized, format="WEBP", lossless=True)
            self.assertGreater(oversized.stat().st_size, 250 * 1024)

            with self.assertRaises(build_catalog.CatalogError):
                build_catalog.build_catalog(root)

    def test_rejects_invalid_pack_id(self) -> None:
        for bad_id in ("ab", "UpperCase", "bad-dash", "has space"):
            with tempfile.TemporaryDirectory() as tmp:
                root = Path(tmp)
                _create_sample_pack(root, pack_id=bad_id, sticker_count=1)
                with self.assertRaises(build_catalog.CatalogError):
                    build_catalog.build_catalog(root)

    def test_check_rejects_leading_slash_url(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            _create_sample_pack(root, sticker_count=1)
            build_catalog.build_catalog(root)

            catalog_path = root / "catalog.json"
            catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
            catalog["packs"][0]["cover_url"] = "/" + catalog["packs"][0]["cover_url"]
            catalog_path.write_text(json.dumps(catalog, ensure_ascii=False, indent=2), encoding="utf-8")

            errors = build_catalog.check_catalog(root)
            self.assertTrue(any("cover_url" in err and "leading '/'" in err for err in errors))
            self.assertNotEqual(build_catalog.main(["--root", str(root), "--check"]), 0)

    def test_check_rejects_zip_slip_traversal_entry(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=1)
            build_catalog.build_catalog(root)

            zip_path = pack_dir / "pack_sample_test.zip"
            with zipfile.ZipFile(zip_path, mode="w", compression=zipfile.ZIP_DEFLATED) as zf:
                zf.writestr("pack.json", (pack_dir / "pack.json").read_bytes())
                zf.writestr("cover.webp", (pack_dir / "cover.webp").read_bytes())
                zf.writestr("01_item.webp", (pack_dir / "01_item.webp").read_bytes())
                zf.writestr("../evil.webp", b"malicious")

            # Update catalog sha256 and size so only Zip Slip triggers failure.
            catalog_path = root / "catalog.json"
            catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
            catalog["packs"][0]["sha256"] = _sha256_file(zip_path)
            catalog["packs"][0]["size_bytes"] = zip_path.stat().st_size
            catalog_path.write_text(json.dumps(catalog, ensure_ascii=False, indent=2), encoding="utf-8")

            errors = build_catalog.check_catalog(root)
            self.assertTrue(any("../evil.webp" in err and "Zip Slip" in err for err in errors))
            self.assertNotEqual(build_catalog.main(["--root", str(root), "--check"]), 0)

    def test_check_rejects_tampered_sticker_sha256_and_count_mismatch(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=2)
            build_catalog.build_catalog(root)

            # Tamper sticker bytes without rebuilding manifest.
            _make_rgba_webp(pack_dir / "01_item.webp", color=(1, 2, 3, 255))

            catalog_path = root / "catalog.json"
            catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
            catalog["packs"][0]["sticker_count"] = 99
            catalog_path.write_text(json.dumps(catalog, ensure_ascii=False, indent=2), encoding="utf-8")

            errors = build_catalog.check_catalog(root)
            self.assertTrue(any("sticker_count mismatch" in err for err in errors))
            self.assertTrue(any("SHA-256 mismatch" in err for err in errors))

    def test_rejects_non_512_or_non_rgba_sticker(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=1)
            rgb_img = Image.new("RGB", (512, 512), (10, 20, 30))
            rgb_img.save(pack_dir / "01_item.webp", format="WEBP")
            with self.assertRaises(build_catalog.CatalogError):
                build_catalog.build_catalog(root)

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pack_dir = _create_sample_pack(root, sticker_count=1)
            _make_rgba_webp(pack_dir / "01_item.webp", size=(256, 256))
            with self.assertRaises(build_catalog.CatalogError):
                build_catalog.build_catalog(root)


if __name__ == "__main__":
    unittest.main()
