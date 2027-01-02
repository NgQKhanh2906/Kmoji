#!/usr/bin/env python3
"""Build and validate the Kmoji static sticker catalog.

Usage:
    python catalog-static/scripts/build_catalog.py [--root catalog-static]
    python catalog-static/scripts/build_catalog.py [--root catalog-static] --check
"""

from __future__ import annotations

import argparse
import hashlib
import json
import posixpath
import re
import sys
import zipfile
from pathlib import Path, PurePosixPath
from typing import Any

from PIL import Image, UnidentifiedImageError

SCHEMA_VERSION = 1
DEFAULT_CATALOG_VERSION = 20261225
DEFAULT_UPDATED_AT = "2026-12-25T00:00:00Z"

PACK_ID_RE = re.compile(r"^[a-z0-9_]{3,64}$")
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")

STICKER_SIZE = (512, 512)
PREVIEW_SIZE = (160, 160)
MAX_WEBP_BYTES = 250 * 1024
ZIP_FIXED_DATE_TIME = (2025, 1, 1, 0, 0, 0)
ZIP_FIXED_UNIX_MODE = 0o100644 << 16
MAX_PREVIEW_URLS = 4

DEFAULT_CATEGORIES: list[dict[str, str]] = [
    {"id": "all", "label": "Tất cả"},
    {"id": "fluent_3d", "label": "Biểu cảm 3D"},
    {"id": "vn_meme", "label": "Meme Việt Nam"},
    {"id": "daily", "label": "Đời sống"},
    {"id": "cute", "label": "Dễ thương"},
]
VALID_PACK_CATEGORIES = {c["id"] for c in DEFAULT_CATEGORIES if c["id"] != "all"}
REQUIRED_CATEGORY_IDS = [c["id"] for c in DEFAULT_CATEGORIES]

PACK_ORDER = [
    "pack_fluent_mood_extra",
    "pack_fluent_animals",
    "pack_noto_hand_gestures",
    "pack_openmoji_food_vn",
    "pack_kmoji_student_pack",
]


class CatalogError(ValueError):
    """Raised when catalog build or validation encounters an error."""


def sha256_file(path: Path) -> str:
    """Return lowercase 64-char hex SHA-256 digest for a file."""
    digest = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def is_safe_relative_url(value: Any) -> bool:
    """Check that a catalog URL/path is strictly relative with no leading slash or traversal."""
    if not isinstance(value, str) or not value or value.strip() != value:
        return False
    if value.startswith("/") or "\\" in value or "://" in value:
        return False
    if re.match(r"^[A-Za-z]:", value):
        return False
    if "\x00" in value:
        return False
    parts = PurePosixPath(value).parts
    if not parts or any(part in ("..", "") for part in parts):
        return False
    if value.startswith("./"):
        return False
    normalized = posixpath.normpath(value)
    if normalized != value or normalized.startswith("..") or normalized.startswith("/"):
        return False
    return True


def is_safe_zip_member(name: str) -> bool:
    """Reject absolute paths, backslashes, drive letters, and '..' traversal entries."""
    if not name or "\x00" in name:
        return False
    if name.startswith("/") or "\\" in name:
        return False
    if re.match(r"^[A-Za-z]:", name):
        return False
    parts = name.split("/")
    if any(part in ("", ".", "..") for part in parts):
        return False
    normalized = posixpath.normpath(name)
    if normalized != name or normalized.startswith("/") or normalized.startswith(".."):
        return False
    return True


def validate_webp_image(
    path: Path,
    expected_size: tuple[int, int],
    max_bytes: int = MAX_WEBP_BYTES,
    label: str = "image",
) -> int:
    """Validate that a file is a valid RGBA WebP of exact dimensions within max_bytes.

    Returns the file size in bytes.
    """
    if not path.is_file():
        raise CatalogError(f"Missing {label}: {path}")
    size_bytes = path.stat().st_size
    if size_bytes <= 0:
        raise CatalogError(f"Empty {label}: {path}")
    if size_bytes > max_bytes:
        raise CatalogError(
            f"{label} exceeds {max_bytes} bytes ({size_bytes} bytes): {path}"
        )
    try:
        with Image.open(path) as img:
            img.load()
            if img.format != "WEBP":
                raise CatalogError(
                    f"{label} must be WEBP format (got {img.format}): {path}"
                )
            if img.mode != "RGBA":
                raise CatalogError(
                    f"{label} must be RGBA mode (got {img.mode}): {path}"
                )
            if img.size != expected_size:
                raise CatalogError(
                    f"{label} must be {expected_size[0]}x{expected_size[1]} "
                    f"(got {img.size[0]}x{img.size[1]}): {path}"
                )
    except CatalogError:
        raise
    except (UnidentifiedImageError, OSError) as exc:
        raise CatalogError(f"Invalid WebP {label} ({path}): {exc}") from exc
    return size_bytes


def generate_preview(src_path: Path, dst_path: Path) -> None:
    """Generate a 160x160 RGBA WebP preview image using LANCZOS resampling."""
    dst_path.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(src_path) as img:
        rgba = img.convert("RGBA")
        preview = rgba.resize(PREVIEW_SIZE, Image.Resampling.LANCZOS)
        preview.save(dst_path, format="WEBP", quality=82, method=4)
    validate_webp_image(dst_path, PREVIEW_SIZE, label="preview")


def write_json(path: Path, data: dict[str, Any]) -> None:
    """Write deterministic UTF-8 JSON with LF line endings."""
    text = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    with path.open("w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)


def load_json(path: Path, label: str) -> dict[str, Any]:
    """Read and parse a JSON object file."""
    if not path.is_file():
        raise CatalogError(f"Missing {label}: {path}")
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise CatalogError(f"Invalid JSON in {label} ({path}): {exc}") from exc
    if not isinstance(data, dict):
        raise CatalogError(f"{label} must be a JSON object: {path}")
    return data


def _validate_pack_id(pack_id: Any, context: str) -> str:
    if not isinstance(pack_id, str) or not PACK_ID_RE.match(pack_id):
        raise CatalogError(
            f"Invalid pack_id {pack_id!r} in {context} (must match {PACK_ID_RE.pattern})"
        )
    return pack_id


def _derive_sample_tags(manifest: dict[str, Any]) -> list[str]:
    existing = manifest.get("sample_tags")
    if isinstance(existing, list) and all(isinstance(t, str) and t.strip() for t in existing):
        return [t.strip() for t in existing]
    tags: list[str] = []
    seen: set[str] = set()
    for sticker in manifest.get("stickers", []):
        for tag in sticker.get("tags", []):
            if isinstance(tag, str):
                clean = tag.strip()
                if clean and clean not in seen:
                    seen.add(clean)
                    tags.append(clean)
                    if len(tags) >= 6:
                        return tags
    return tags


def _write_deterministic_zip(pack_dir: Path, zip_path: Path, rel_files: list[str]) -> None:
    """Create a deterministic ZIP archive with sorted entries and fixed timestamps."""
    unique_sorted = sorted(set(rel_files))
    for arcname in unique_sorted:
        if not is_safe_zip_member(arcname):
            raise CatalogError(f"Unsafe ZIP member path: {arcname!r}")
    with zipfile.ZipFile(
        zip_path,
        mode="w",
        compression=zipfile.ZIP_DEFLATED,
        compresslevel=6,
    ) as zf:
        for arcname in unique_sorted:
            full_path = pack_dir / arcname
            if not full_path.is_file():
                raise CatalogError(f"Missing file for ZIP archive: {full_path}")
            info = zipfile.ZipInfo(filename=arcname, date_time=ZIP_FIXED_DATE_TIME)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system = 3  # Unix
            info.external_attr = ZIP_FIXED_UNIX_MODE
            zf.writestr(info, full_path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=6)


def _discover_pack_dirs(packs_dir: Path) -> list[Path]:
    if not packs_dir.is_dir():
        raise CatalogError(f"Missing packs directory: {packs_dir}")
    dirs = [d for d in packs_dir.iterdir() if d.is_dir()]
    if not dirs:
        raise CatalogError(f"No pack directories found in {packs_dir}")
    order_index = {name: idx for idx, name in enumerate(PACK_ORDER)}
    return sorted(dirs, key=lambda d: (order_index.get(d.name, len(PACK_ORDER)), d.name))


def _resolve_existing_path(root: Path, rel_path: str) -> Path:
    root_resolved = root.resolve()
    target = (root / rel_path).resolve()
    try:
        target.relative_to(root_resolved)
    except ValueError as exc:
        raise CatalogError(f"Path escapes catalog root: {rel_path!r}") from exc
    return target


def build_pack(pack_dir: Path) -> dict[str, Any]:
    """Validate a single pack, generate previews, update pack.json, and create deterministic zip."""
    pack_id = _validate_pack_id(pack_dir.name, f"directory {pack_dir}")
    manifest_path = pack_dir / "pack.json"
    manifest = load_json(manifest_path, f"manifest for {pack_id}")

    manifest_pack_id = _validate_pack_id(manifest.get("pack_id"), str(manifest_path))
    if manifest_pack_id != pack_id:
        raise CatalogError(
            f"Directory name {pack_id!r} does not match manifest pack_id {manifest_pack_id!r}"
        )

    schema_version = manifest.get("schema_version")
    if schema_version != SCHEMA_VERSION:
        raise CatalogError(
            f"Unsupported schema_version {schema_version!r} in {manifest_path}"
        )

    name = manifest.get("name")
    author = manifest.get("author")
    license_id = manifest.get("license")
    category = manifest.get("category")
    version = manifest.get("version")
    attribution_url = manifest.get("attribution_url", "")
    cover_file = manifest.get("cover_file", "cover.webp")

    for field_name, val in (
        ("name", name),
        ("author", author),
        ("license", license_id),
    ):
        if not isinstance(val, str) or not val.strip():
            raise CatalogError(f"Missing or empty {field_name!r} in {manifest_path}")

    if category not in VALID_PACK_CATEGORIES:
        raise CatalogError(
            f"Invalid category {category!r} in {manifest_path} "
            f"(expected one of {sorted(VALID_PACK_CATEGORIES)})"
        )
    if not isinstance(version, int) or isinstance(version, bool) or version < 1:
        raise CatalogError(f"Invalid version {version!r} in {manifest_path}")
    if not isinstance(attribution_url, str):
        raise CatalogError(f"Invalid attribution_url in {manifest_path}")
    if not is_safe_relative_url(cover_file) or not cover_file.endswith(".webp"):
        raise CatalogError(f"Invalid cover_file {cover_file!r} in {manifest_path}")

    cover_path = _resolve_existing_path(pack_dir, cover_file)
    validate_webp_image(cover_path, STICKER_SIZE, label=f"cover ({pack_id})")

    stickers = manifest.get("stickers")
    if not isinstance(stickers, list) or not stickers:
        raise CatalogError(f"stickers must be a non-empty list in {manifest_path}")

    previews_dir = pack_dir / "previews"
    previews_dir.mkdir(parents=True, exist_ok=True)
    expected_preview_names: set[str] = set()
    seen_sticker_ids: set[str] = set()
    seen_files: set[str] = set()
    updated_stickers: list[dict[str, Any]] = []
    zip_members: list[str] = ["pack.json", cover_file]

    for idx, entry in enumerate(stickers, start=1):
        if not isinstance(entry, dict):
            raise CatalogError(f"Sticker entry #{idx} must be an object in {manifest_path}")
        sticker_id = entry.get("sticker_id")
        if not isinstance(sticker_id, str) or not sticker_id.strip():
            raise CatalogError(f"Invalid sticker_id at #{idx} in {manifest_path}")
        if sticker_id in seen_sticker_ids:
            raise CatalogError(f"Duplicate sticker_id {sticker_id!r} in {manifest_path}")
        seen_sticker_ids.add(sticker_id)

        rel_file = entry.get("file")
        if not is_safe_relative_url(rel_file) or not rel_file.endswith(".webp"):
            raise CatalogError(f"Invalid sticker file {rel_file!r} in {manifest_path}")
        if rel_file in seen_files:
            raise CatalogError(f"Duplicate sticker file {rel_file!r} in {manifest_path}")
        seen_files.add(rel_file)

        tags = entry.get("tags")
        if not isinstance(tags, list) or not tags or not all(
            isinstance(t, str) and t.strip() for t in tags
        ):
            raise CatalogError(
                f"Sticker {sticker_id!r} must have non-empty string tags in {manifest_path}"
            )

        sticker_path = _resolve_existing_path(pack_dir, rel_file)
        size_bytes = validate_webp_image(
            sticker_path, STICKER_SIZE, label=f"sticker ({pack_id}/{rel_file})"
        )
        digest = sha256_file(sticker_path)

        preview_name = f"{Path(rel_file).stem}.webp"
        expected_preview_names.add(preview_name)
        generate_preview(sticker_path, previews_dir / preview_name)

        position = entry.get("position", idx)
        if not isinstance(position, int) or isinstance(position, bool) or position < 1:
            position = idx

        updated_stickers.append(
            {
                "sticker_id": sticker_id,
                "file": rel_file,
                "sha256": digest,
                "mime_type": "image/webp",
                "width": STICKER_SIZE[0],
                "height": STICKER_SIZE[1],
                "size_bytes": size_bytes,
                "position": position,
                "tags": [t.strip() for t in tags],
            }
        )
        zip_members.append(rel_file)

    # Remove stale preview files if any exist.
    for existing_preview in list(previews_dir.iterdir()):
        if existing_preview.is_file() and existing_preview.name not in expected_preview_names:
            existing_preview.unlink()

    sample_tags = _derive_sample_tags(manifest)
    updated_manifest: dict[str, Any] = {
        "schema_version": SCHEMA_VERSION,
        "pack_id": pack_id,
        "name": name.strip(),
        "author": author.strip(),
        "license": license_id.strip(),
        "attribution_url": attribution_url.strip(),
        "category": category,
        "version": version,
        "cover_file": cover_file,
        "stickers": updated_stickers,
    }
    write_json(manifest_path, updated_manifest)

    zip_name = f"{pack_id}.zip"
    zip_path = pack_dir / zip_name
    _write_deterministic_zip(pack_dir, zip_path, zip_members)
    zip_size = zip_path.stat().st_size
    zip_sha256 = sha256_file(zip_path)

    preview_urls = [
        f"packs/{pack_id}/previews/{Path(item['file']).stem}.webp"
        for item in updated_stickers[:MAX_PREVIEW_URLS]
    ]

    return {
        "pack_id": pack_id,
        "name": updated_manifest["name"],
        "author": updated_manifest["author"],
        "license": updated_manifest["license"],
        "attribution_url": updated_manifest["attribution_url"],
        "category": category,
        "version": version,
        "sticker_count": len(updated_stickers),
        "size_bytes": zip_size,
        "sha256": zip_sha256,
        "cover_url": f"packs/{pack_id}/{cover_file}",
        "manifest_url": f"packs/{pack_id}/pack.json",
        "download_url": f"packs/{pack_id}/{zip_name}",
        "preview_urls": preview_urls,
        "sample_tags": sample_tags,
    }


def build_catalog(root: Path) -> dict[str, Any]:
    """Build all packs under root/packs and write root/catalog.json."""
    packs_dir = root / "packs"
    pack_dirs = _discover_pack_dirs(packs_dir)

    catalog_path = root / "catalog.json"
    catalog_version = DEFAULT_CATALOG_VERSION
    updated_at = DEFAULT_UPDATED_AT
    if catalog_path.is_file():
        try:
            existing = json.loads(catalog_path.read_text(encoding="utf-8"))
            if isinstance(existing, dict):
                if isinstance(existing.get("catalog_version"), int) and not isinstance(
                    existing.get("catalog_version"), bool
                ):
                    catalog_version = existing["catalog_version"]
                if isinstance(existing.get("updated_at"), str) and existing["updated_at"].strip():
                    updated_at = existing["updated_at"].strip()
        except (OSError, json.JSONDecodeError):
            pass

    pack_summaries = [build_pack(pack_dir) for pack_dir in pack_dirs]

    catalog: dict[str, Any] = {
        "schema_version": SCHEMA_VERSION,
        "catalog_version": catalog_version,
        "updated_at": updated_at,
        "categories": DEFAULT_CATEGORIES,
        "packs": pack_summaries,
    }
    write_json(catalog_path, catalog)
    return catalog


def _check_zip_safety_and_contents(
    zip_path: Path,
    expected_sha256: str,
    expected_size_bytes: int,
    required_members: set[str],
    errors: list[str],
) -> None:
    if not zip_path.is_file():
        errors.append(f"Missing pack ZIP: {zip_path}")
        return

    actual_size = zip_path.stat().st_size
    if actual_size != expected_size_bytes:
        errors.append(
            f"ZIP size mismatch for {zip_path}: expected {expected_size_bytes}, got {actual_size}"
        )

    actual_sha = sha256_file(zip_path)
    if actual_sha != expected_sha256:
        errors.append(
            f"ZIP SHA-256 mismatch for {zip_path}: expected {expected_sha256}, got {actual_sha}"
        )

    try:
        with zipfile.ZipFile(zip_path, mode="r") as zf:
            members: set[str] = set()
            for info in zf.infolist():
                if not is_safe_zip_member(info.filename):
                    errors.append(
                        f"Zip Slip / unsafe member {info.filename!r} in {zip_path}"
                    )
                    continue
                unix_mode = (info.external_attr >> 16) & 0o170000
                if unix_mode == 0o120000:
                    errors.append(f"Symlink member {info.filename!r} forbidden in {zip_path}")
                    continue
                members.add(info.filename)
            missing = sorted(required_members - members)
            if missing:
                errors.append(f"ZIP {zip_path} missing required members: {missing}")
    except (zipfile.BadZipFile, OSError) as exc:
        errors.append(f"Corrupted ZIP {zip_path}: {exc}")


def check_catalog(root: Path) -> list[str]:
    """Validate catalog.json, all packs, previews, ZIP archives, and checksums.

    Returns a list of error messages (empty list means valid).
    """
    errors: list[str] = []
    catalog_path = root / "catalog.json"
    try:
        catalog = load_json(catalog_path, "catalog.json")
    except CatalogError as exc:
        return [str(exc)]

    if catalog.get("schema_version") != SCHEMA_VERSION:
        errors.append(
            f"catalog.json schema_version must be {SCHEMA_VERSION}, got {catalog.get('schema_version')!r}"
        )

    catalog_version = catalog.get("catalog_version")
    if not isinstance(catalog_version, int) or isinstance(catalog_version, bool) or catalog_version < 1:
        errors.append(f"Invalid catalog_version: {catalog_version!r}")

    updated_at = catalog.get("updated_at")
    if not isinstance(updated_at, str) or not updated_at.strip():
        errors.append(f"Invalid updated_at: {updated_at!r}")

    categories = catalog.get("categories")
    if not isinstance(categories, list):
        errors.append("catalog.json categories must be a list")
    else:
        cat_ids = [c.get("id") for c in categories if isinstance(c, dict)]
        if cat_ids != REQUIRED_CATEGORY_IDS:
            errors.append(
                f"catalog.json categories must be {REQUIRED_CATEGORY_IDS}, got {cat_ids}"
            )

    packs = catalog.get("packs")
    if not isinstance(packs, list) or not packs:
        errors.append("catalog.json packs must be a non-empty list")
        return errors

    seen_pack_ids: set[str] = set()
    for idx, pack in enumerate(packs, start=1):
        if not isinstance(pack, dict):
            errors.append(f"Pack entry #{idx} must be an object")
            continue

        raw_pack_id = pack.get("pack_id")
        try:
            pack_id = _validate_pack_id(raw_pack_id, f"catalog.json pack #{idx}")
        except CatalogError as exc:
            errors.append(str(exc))
            continue

        if pack_id in seen_pack_ids:
            errors.append(f"Duplicate pack_id in catalog.json: {pack_id}")
            continue
        seen_pack_ids.add(pack_id)

        if pack.get("category") not in VALID_PACK_CATEGORIES:
            errors.append(f"Invalid category {pack.get('category')!r} for {pack_id}")

        pack_version = pack.get("version")
        if not isinstance(pack_version, int) or isinstance(pack_version, bool) or pack_version < 1:
            errors.append(f"Invalid version {pack_version!r} for {pack_id}")

        for url_field in ("cover_url", "manifest_url", "download_url"):
            url_val = pack.get(url_field)
            if not is_safe_relative_url(url_val):
                errors.append(
                    f"Invalid {url_field} {url_val!r} for {pack_id} (must be relative with no leading '/')"
                )

        preview_urls = pack.get("preview_urls")
        if not isinstance(preview_urls, list) or not preview_urls:
            errors.append(f"preview_urls must be a non-empty list for {pack_id}")
            preview_urls = []
        else:
            for p_url in preview_urls:
                if not is_safe_relative_url(p_url):
                    errors.append(
                        f"Invalid preview_url {p_url!r} for {pack_id} "
                        f"(must be relative with no leading '/')"
                    )
                    continue
                try:
                    preview_path = _resolve_existing_path(root, p_url)
                    validate_webp_image(
                        preview_path, PREVIEW_SIZE, label=f"preview ({p_url})"
                    )
                except CatalogError as exc:
                    errors.append(str(exc))

        pack_sha = pack.get("sha256")
        if not isinstance(pack_sha, str) or not SHA256_RE.match(pack_sha):
            errors.append(f"Invalid sha256 {pack_sha!r} for {pack_id}")
            pack_sha = ""

        pack_size = pack.get("size_bytes")
        if not isinstance(pack_size, int) or isinstance(pack_size, bool) or pack_size <= 0:
            errors.append(f"Invalid size_bytes {pack_size!r} for {pack_id}")
            pack_size = -1

        cover_url = pack.get("cover_url")
        if is_safe_relative_url(cover_url):
            try:
                cover_path = _resolve_existing_path(root, cover_url)
                validate_webp_image(cover_path, STICKER_SIZE, label=f"cover ({cover_url})")
            except CatalogError as exc:
                errors.append(str(exc))

        manifest_url = pack.get("manifest_url")
        required_zip_members: set[str] = {"pack.json"}
        if is_safe_relative_url(manifest_url):
            try:
                manifest_path = _resolve_existing_path(root, manifest_url)
                manifest = load_json(manifest_path, f"manifest ({manifest_url})")
            except CatalogError as exc:
                errors.append(str(exc))
                manifest = None
        else:
            manifest = None

        if manifest is not None:
            if manifest.get("schema_version") != SCHEMA_VERSION:
                errors.append(f"Invalid schema_version in {manifest_url}")
            manifest_pack_id = manifest.get("pack_id")
            if manifest_pack_id != pack_id:
                errors.append(
                    f"manifest pack_id {manifest_pack_id!r} != catalog pack_id {pack_id!r}"
                )
            cover_file = manifest.get("cover_file", "cover.webp")
            if is_safe_relative_url(cover_file):
                required_zip_members.add(cover_file)
            else:
                errors.append(f"Invalid cover_file {cover_file!r} in {manifest_url}")

            stickers = manifest.get("stickers")
            if not isinstance(stickers, list) or not stickers:
                errors.append(f"stickers must be a non-empty list in {manifest_url}")
                stickers = []

            if pack.get("sticker_count") != len(stickers):
                errors.append(
                    f"sticker_count mismatch for {pack_id}: "
                    f"catalog={pack.get('sticker_count')}, manifest={len(stickers)}"
                )

            pack_dir = root / "packs" / pack_id
            seen_sticker_ids: set[str] = set()
            seen_files: set[str] = set()
            for s_idx, sticker in enumerate(stickers, start=1):
                if not isinstance(sticker, dict):
                    errors.append(f"Sticker #{s_idx} in {manifest_url} must be an object")
                    continue
                sid = sticker.get("sticker_id")
                if not isinstance(sid, str) or not sid.strip():
                    errors.append(f"Invalid sticker_id at #{s_idx} in {manifest_url}")
                elif sid in seen_sticker_ids:
                    errors.append(f"Duplicate sticker_id {sid!r} in {manifest_url}")
                else:
                    seen_sticker_ids.add(sid)

                rel_file = sticker.get("file")
                if not is_safe_relative_url(rel_file) or not rel_file.endswith(".webp"):
                    errors.append(f"Invalid sticker file {rel_file!r} in {manifest_url}")
                    continue
                if rel_file in seen_files:
                    errors.append(f"Duplicate sticker file {rel_file!r} in {manifest_url}")
                    continue
                seen_files.add(rel_file)
                required_zip_members.add(rel_file)

                try:
                    sticker_path = _resolve_existing_path(pack_dir, rel_file)
                    actual_size = validate_webp_image(
                        sticker_path,
                        STICKER_SIZE,
                        label=f"sticker ({pack_id}/{rel_file})",
                    )
                    if sticker.get("size_bytes") != actual_size:
                        errors.append(
                            f"Sticker size_bytes mismatch for {pack_id}/{rel_file}: "
                            f"manifest={sticker.get('size_bytes')}, actual={actual_size}"
                        )
                    actual_sha = sha256_file(sticker_path)
                    expected_s_sha = sticker.get("sha256")
                    if not isinstance(expected_s_sha, str) or not SHA256_RE.match(expected_s_sha):
                        errors.append(
                            f"Invalid sticker sha256 {expected_s_sha!r} for {pack_id}/{rel_file}"
                        )
                    elif actual_sha != expected_s_sha:
                        errors.append(
                            f"Sticker SHA-256 mismatch for {pack_id}/{rel_file}: "
                            f"manifest={expected_s_sha}, actual={actual_sha}"
                        )
                except CatalogError as exc:
                    errors.append(str(exc))

                preview_path = pack_dir / "previews" / f"{Path(rel_file).stem}.webp"
                try:
                    validate_webp_image(
                        preview_path,
                        PREVIEW_SIZE,
                        label=f"preview ({pack_id}/previews/{Path(rel_file).stem}.webp)",
                    )
                except CatalogError as exc:
                    errors.append(str(exc))

        download_url = pack.get("download_url")
        if is_safe_relative_url(download_url):
            try:
                zip_path = _resolve_existing_path(root, download_url)
                _check_zip_safety_and_contents(
                    zip_path,
                    expected_sha256=pack_sha,
                    expected_size_bytes=pack_size,
                    required_members=required_zip_members,
                    errors=errors,
                )
            except CatalogError as exc:
                errors.append(str(exc))

    packs_dir = root / "packs"
    if packs_dir.is_dir():
        for child in sorted(packs_dir.iterdir()):
            if child.is_dir() and child.name not in seen_pack_ids:
                errors.append(f"Unregistered pack directory not in catalog.json: {child.name}")

    return errors


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Build and validate Kmoji static catalog.")
    parser.add_argument(
        "--root",
        type=Path,
        default=Path("catalog-static"),
        help="Path to the catalog-static root directory (default: catalog-static).",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Validation-only mode; exits non-zero on any error.",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    root: Path = args.root

    if args.check:
        errors = check_catalog(root)
        if errors:
            for err in errors:
                print(f"[ERROR] {err}", file=sys.stderr)
            print(f"Catalog validation failed with {len(errors)} error(s).", file=sys.stderr)
            return 1
        catalog = load_json(root / "catalog.json", "catalog.json")
        total_stickers = sum(p.get("sticker_count", 0) for p in catalog.get("packs", []))
        print(
            f"Catalog validation passed: {len(catalog.get('packs', []))} packs, "
            f"{total_stickers} stickers."
        )
        return 0

    try:
        catalog = build_catalog(root)
    except CatalogError as exc:
        print(f"[ERROR] {exc}", file=sys.stderr)
        return 1

    errors = check_catalog(root)
    if errors:
        for err in errors:
            print(f"[ERROR] {err}", file=sys.stderr)
        return 1

    total_stickers = sum(p.get("sticker_count", 0) for p in catalog["packs"])
    print(f"Built catalog: {len(catalog['packs'])} packs, {total_stickers} stickers.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
