#!/usr/bin/env python3
"""Build a self-contained, offline-openable interactive HTML preview for Kmoji.

Reads source-of-truth design tokens, assets, and catalog metadata from the
repository, Base64-encodes real WebP stickers and catalog previews, and writes
``docs/preview/kmoji-preview.html`` with zero external network dependencies.
"""

from __future__ import annotations

import base64
import json
import re
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[2]
COLOR_KT = REPO_ROOT / "app/src/main/java/com/kmoji/keyboard/ui/theme/Color.kt"
TYPE_KT = REPO_ROOT / "app/src/main/java/com/kmoji/keyboard/ui/theme/Type.kt"
BUNDLED_DIR = REPO_ROOT / "app/src/main/assets/bundled_packs"
KAOMOJI_JSON = REPO_ROOT / "app/src/main/assets/kaomoji.json"
QUICK_PHRASES_JSON = REPO_ROOT / "app/src/main/assets/quick_phrases.json"
CATALOG_DIR = REPO_ROOT / "catalog-static"
CATALOG_JSON = CATALOG_DIR / "catalog.json"
OUTPUT_HTML = Path(__file__).resolve().parent / "kmoji-preview.html"
FONT_DIR = REPO_ROOT / "app/src/main/res/font"
DISPLAY_FONT_TTF = FONT_DIR / "baloo2_extrabold.ttf"
BODY_FONT_TTF = FONT_DIR / "be_vietnam_pro_bold.ttf"

# Stage 1 Organic Earthy Pastel tokens (1-to-1 with docs/DESIGN.md).
# Stage 2 will re-link build_payload() directly to updated Color.kt.
LIGHT_ORGANIC_TOKENS: dict[str, str] = {
    "imeBackground": "#EFE9DF",
    "imeToolbarSurface": "#EFE9DF",
    "imeToolbarDivider": "#DFD6C8",
    "imeKeyNormal": "#FFFFFF",
    "imeKeyNormalPressed": "#E5DCCE",
    "imeKeyFunctional": "#E2D9CC",
    "imeKeyFunctionalPressed": "#D3C7B6",
    "imeKeyAction": "#3D241C",
    "imeKeyActionPressed": "#2B1812",
    "imeKeyActionOn": "#FAF7F2",
    "imeTextPrimary": "#3D241C",
    "imeTextSecondary": "#6A5B51",
    "imePopupBackground": "#FFFFFF",
    "imeAccent": "#3D241C",
    "imeAccentContainer": "#FCE8CF",
    "appBackground": "#FAF7F2",
    "appSurface": "#FFFFFF",
    "appSurfaceVariant": "#F3EDE4",
    "appOutline": "#E6DDD0",
    "appTextPrimary": "#3D241C",
    "appTextSecondary": "#6F5F55",
    "statusSuccess": "#3B5E2B",
    "statusSuccessBg": "#E6F0D8",
    "statusWarning": "#8C4B12",
    "statusWarningBg": "#FDEBD0",
    "statusError": "#9E3828",
    "statusErrorBg": "#F8E1DC",
    "cardApricot": "#F8CA88",
    "cardApricotSoft": "#FDEBD2",
    "cardApricotLip": "#D8A054",
    "cardSage": "#B8D293",
    "cardSageSoft": "#E5EED6",
    "cardSand": "#EFE6D8",
    "cardSandSoft": "#F3ECE1",
    "heroTaupe": "#6C5D53",
    "caramelAccent": "#9A511D",
    "ribbonTerracotta": "#9E4F33",
    "ribbonMoss": "#4F6A3B",
}

DARK_ORGANIC_TOKENS: dict[str, str] = {
    "imeBackground": "#161311",
    "imeToolbarSurface": "#161311",
    "imeToolbarDivider": "#2E2723",
    "imeKeyNormal": "#2B2521",
    "imeKeyNormalPressed": "#3E3630",
    "imeKeyFunctional": "#241F1C",
    "imeKeyFunctionalPressed": "#352E29",
    "imeKeyAction": "#F5BC70",
    "imeKeyActionPressed": "#E5A44E",
    "imeKeyActionOn": "#2A1811",
    "imeTextPrimary": "#F6EFE6",
    "imeTextSecondary": "#B9ACA0",
    "imePopupBackground": "#2F2824",
    "imeAccent": "#F5BC70",
    "imeAccentContainer": "#3B2C1B",
    "appBackground": "#141110",
    "appSurface": "#1F1A18",
    "appSurfaceVariant": "#2A2320",
    "appOutline": "#3A312C",
    "appTextPrimary": "#F6EFE6",
    "appTextSecondary": "#BEB1A4",
    "statusSuccess": "#B5D18E",
    "statusSuccessBg": "#212C1A",
    "statusWarning": "#F7C983",
    "statusWarningBg": "#332515",
    "statusError": "#F29C89",
    "statusErrorBg": "#381E1A",
    "cardApricot": "#362819",
    "cardApricotSoft": "#32251A",
    "cardApricotLip": "#A8793E",
    "cardSage": "#212C1B",
    "cardSageSoft": "#222B1B",
    "cardSand": "#2B241F",
    "cardSandSoft": "#2A231E",
    "heroTaupe": "#2D2623",
    "caramelAccent": "#F5BC70",
    "ribbonTerracotta": "#8E4B32",
    "ribbonMoss": "#465F35",
}


def encode_font_data_uri(path: Path) -> str:
    raw = path.read_bytes()
    b64 = base64.b64encode(raw).decode("ascii")
    return f"data:font/ttf;base64,{b64}"


def encode_webp_data_uri(path: Path) -> str:
    raw = path.read_bytes()
    b64 = base64.b64encode(raw).decode("ascii")
    return f"data:image/webp;base64,{b64}"


def parse_color_block(source: str, val_name: str) -> dict[str, str]:
    pattern = rf"val\s+{re.escape(val_name)}\s*=\s*KmojiExtendedColors\((.*?)\n\)"
    match = re.search(pattern, source, flags=re.DOTALL)
    if not match:
        raise ValueError(f"Could not find {val_name} in {COLOR_KT}")
    block = match.group(1)
    tokens: dict[str, str] = {}
    for line_match in re.finditer(r"(\w+)\s*=\s*Color\(0xFF([0-9A-Fa-f]{6})\)", block):
        tokens[line_match.group(1)] = f"#{line_match.group(2).upper()}"
    if not tokens:
        raise ValueError(f"No color tokens parsed from {val_name}")
    return tokens


def parse_border_colors(source: str) -> list[dict[str, str]]:
    match = re.search(
        r"val\s+KmojiStickerBorderColors.*?=\s*listOf\((.*?)\n\)",
        source,
        flags=re.DOTALL,
    )
    if not match:
        raise ValueError(f"Could not find KmojiStickerBorderColors in {COLOR_KT}")
    block = match.group(1)
    colors: list[dict[str, str]] = []
    entry_re = re.compile(
        r'StickerBorderColorOption\(\s*name\s*=\s*"([^"]+)",\s*hex\s*=\s*"([^"]+)"',
        flags=re.DOTALL,
    )
    for m in entry_re.finditer(block):
        colors.append({"name": m.group(1), "hex": m.group(2).upper()})
    if len(colors) != 8:
        raise ValueError(f"Expected 8 KmojiStickerBorderColors, found {len(colors)}")
    return colors


def parse_studio_fonts(source: str) -> list[dict[str, str]]:
    match = re.search(
        r"enum\s+class\s+KmojiStudioFontOption\((.*?)\n\}",
        source,
        flags=re.DOTALL,
    )
    if not match:
        raise ValueError(f"Could not find KmojiStudioFontOption in {TYPE_KT}")
    block = match.group(1)
    fallback_map = {
        "be_vietnam_pro_bold": "'Be Vietnam Pro', system-ui, -apple-system, 'Segoe UI', sans-serif",
        "baloo2_extrabold": "'Baloo 2', 'Trebuchet MS', 'Segoe UI', sans-serif",
        "bangers_regular": "'Bangers', Impact, 'Arial Black', sans-serif",
        "jetbrains_mono_bold": "'JetBrains Mono', ui-monospace, 'Cascadia Code', Consolas, monospace",
    }
    weight_map = {
        "be_vietnam_pro_bold": "700",
        "baloo2_extrabold": "800",
        "bangers_regular": "400",
        "jetbrains_mono_bold": "700",
    }
    fonts: list[dict[str, str]] = []
    entry_re = re.compile(
        r'id\s*=\s*"([^"]+)",\s*displayLabel\s*=\s*"([^"]+)"',
        flags=re.DOTALL,
    )
    for m in entry_re.finditer(block):
        font_id = m.group(1)
        fonts.append(
            {
                "id": font_id,
                "label": m.group(2),
                "css": fallback_map.get(font_id, "system-ui, sans-serif"),
                "weight": weight_map.get(font_id, "700"),
            }
        )
    if len(fonts) != 4:
        raise ValueError(f"Expected 4 KmojiStudioFontOption entries, found {len(fonts)}")
    return fonts


def make_sticker_label(filename: str, tags: list[str]) -> str:
    stem = Path(filename).stem
    custom_labels = {
        "01_laugh": "Cười lớn",
        "02_rofl": "Cười lăn",
        "03_smile_hearts": "Thả tim",
        "04_heart_hug": "Ôm tim",
        "05_cry_loud": "Khóc lớn",
        "06_sad_pleading": "Năn nỉ",
        "07_angry": "Giận dỗi",
        "08_shocked": "Bất ngờ",
        "09_thinking": "Suy nghĩ",
        "10_sleepy": "Buồn ngủ",
        "11_cool": "Cực ngầu",
        "12_thumbs_up": "Đồng ý",
        "13_clap": "Vỗ tay",
        "14_mind_blown": "Nổ não",
        "15_party": "Chúc mừng",
        "16_sweat": "Cười trừ",
        "01_ok_la": "Ok la",
        "02_chiu_luon": "Chịu luôn",
        "03_het_cuu": "Hết cứu",
        "04_chay_deadline": "Chạy deadline",
        "05_di_ngu": "Đi ngủ",
        "06_an_chua": "Ăn chưa",
        "07_xin_loi": "Xin lỗi",
        "08_cam_on": "Cảm ơn",
        "09_di_choi": "Đi chơi",
        "10_hong_bien": "Hóng biến",
        "11_khong_nghe": "Không nghe",
        "12_tien_dau": "Tiền đâu",
        "13_quyet_tam": "Quyết tâm",
        "14_chot_don": "Chốt đơn",
    }
    if stem in custom_labels:
        return custom_labels[stem]
    if tags:
        return tags[0].capitalize()
    return re.sub(r"^\d+_", "", stem).replace("_", " ").capitalize()


def load_bundled_packs() -> tuple[list[dict[str, Any]], int]:
    favorites = {
        "kmoji_fluent_reactions_01",
        "kmoji_fluent_reactions_03",
        "kmoji_fluent_reactions_10",
        "kmoji_vn_daily_01",
        "kmoji_vn_daily_03",
    }
    descriptions = {
        "kmoji_fluent_reactions": "Bộ 16 biểu cảm 3D sắc nét, tìm kiếm nhanh tiếng Việt có dấu và không dấu.",
        "kmoji_vn_daily": "Câu cửa miệng hằng ngày: Ok la, Hết cứu, Chạy deadline, Chốt đơn.",
    }
    pack_order = ["kmoji_fluent_reactions", "kmoji_vn_daily"]
    packs: list[dict[str, Any]] = []
    raw_bytes = 0

    for pack_id in pack_order:
        pack_dir = BUNDLED_DIR / pack_id
        manifest = json.loads((pack_dir / "pack.json").read_text(encoding="utf-8"))
        cover_path = pack_dir / manifest["cover_file"]
        raw_bytes += cover_path.stat().st_size
        cover_uri = encode_webp_data_uri(cover_path)

        stickers: list[dict[str, Any]] = []
        for item in manifest["stickers"]:
            img_path = pack_dir / item["file"]
            raw_bytes += img_path.stat().st_size
            tags = list(item.get("tags", []))
            stickers.append(
                {
                    "id": item["sticker_id"],
                    "file": item["file"],
                    "label": make_sticker_label(item["file"], tags),
                    "tags": tags,
                    "isFavorite": item["sticker_id"] in favorites,
                    "src": encode_webp_data_uri(img_path),
                }
            )

        packs.append(
            {
                "packId": manifest["pack_id"],
                "name": manifest["name"],
                "author": manifest["author"],
                "license": manifest["license"],
                "attributionUrl": manifest.get("attribution_url", ""),
                "category": manifest["category"],
                "version": manifest.get("version", 1),
                "description": descriptions.get(pack_id, ""),
                "stickerCount": len(stickers),
                "sizeBytes": sum(int(s.get("size_bytes", 0)) for s in manifest["stickers"]),
                "coverSrc": cover_uri,
                "isBundled": True,
                "isDownloaded": pack_id == "kmoji_fluent_reactions" or pack_id == "kmoji_vn_daily",
                "isVisibleOnIme": True,
                "isCustom": False,
                "stickers": stickers,
            }
        )
    return packs, raw_bytes


def load_catalog() -> tuple[dict[str, Any], int]:
    catalog = json.loads(CATALOG_JSON.read_text(encoding="utf-8"))
    raw_bytes = 0
    packs_out: list[dict[str, Any]] = []
    descriptions = {
        "pack_fluent_mood_extra": "Mở rộng 24 sắc thái biểu cảm 3D từ vui tươi, ngầu đến bất ngờ.",
        "pack_fluent_animals": "20 thú cưng 3D đáng yêu: mèo, chó Shiba, gấu, thỏ, vịt và gấu trúc.",
        "pack_noto_hand_gestures": "18 cử chỉ tay trực quan phản hồi nhanh trong nhóm chat.",
        "pack_openmoji_food_vn": "Bộ 20 món ăn vặt và đồ uống Việt Nam: trà sữa, phở, bánh mì, cà phê sữa.",
        "pack_kmoji_student_pack": "16 meme sinh viên quen thuộc: chạy deadline, qua môn, hết tiền, đồ án.",
    }

    for pack in catalog["packs"]:
        cover_path = CATALOG_DIR / pack["cover_url"]
        raw_bytes += cover_path.stat().st_size
        cover_src = encode_webp_data_uri(cover_path)

        previews: list[dict[str, Any]] = []
        sample_tags = list(pack.get("sample_tags", []))
        for idx, rel in enumerate(pack.get("preview_urls", [])):
            p_path = CATALOG_DIR / rel
            if not p_path.exists():
                continue
            raw_bytes += p_path.stat().st_size
            stem = p_path.stem
            label = re.sub(r"^\d+_", "", stem).replace("_", " ").capitalize()
            previews.append(
                {
                    "id": f"{pack['pack_id']}_prev_{idx + 1}",
                    "label": label,
                    "tags": sample_tags[:3] + [label.lower()],
                    "isFavorite": False,
                    "src": encode_webp_data_uri(p_path),
                }
            )

        packs_out.append(
            {
                "packId": pack["pack_id"],
                "name": pack["name"],
                "author": pack["author"],
                "license": pack["license"],
                "attributionUrl": pack.get("attribution_url", ""),
                "category": pack["category"],
                "version": pack.get("version", 1),
                "stickerCount": pack["sticker_count"],
                "sizeBytes": pack["size_bytes"],
                "description": descriptions.get(pack["pack_id"], f"Bộ sticker {pack['name']}."),
                "coverSrc": cover_src,
                "previews": previews,
                "sampleTags": sample_tags,
                "isBundled": False,
                "isDownloaded": False,
                "isVisibleOnIme": True,
                "isCustom": False,
            }
        )

    return (
        {
            "catalogVersion": catalog.get("catalog_version", 1),
            "updatedAt": catalog.get("updated_at", ""),
            "categories": catalog.get("categories", []),
            "packs": packs_out,
        },
        raw_bytes,
    )


def build_payload() -> dict[str, Any]:
    color_src = COLOR_KT.read_text(encoding="utf-8")
    type_src = TYPE_KT.read_text(encoding="utf-8")

    # Stage 2: Color.kt is once again the single source of truth; merge preview-only derived tints.
    light_tokens = {
        **parse_color_block(color_src, "LightKmojiExtendedColors"),
        "cardApricotSoft": LIGHT_ORGANIC_TOKENS["cardApricotSoft"],
        "cardApricotLip": LIGHT_ORGANIC_TOKENS["cardApricotLip"],
        "cardSageSoft": LIGHT_ORGANIC_TOKENS["cardSageSoft"],
        "cardSandSoft": LIGHT_ORGANIC_TOKENS["cardSandSoft"],
        "ribbonTerracotta": LIGHT_ORGANIC_TOKENS["ribbonTerracotta"],
        "ribbonMoss": LIGHT_ORGANIC_TOKENS["ribbonMoss"],
    }
    dark_tokens = {
        **parse_color_block(color_src, "DarkKmojiExtendedColors"),
        "cardApricotSoft": DARK_ORGANIC_TOKENS["cardApricotSoft"],
        "cardApricotLip": DARK_ORGANIC_TOKENS["cardApricotLip"],
        "cardSageSoft": DARK_ORGANIC_TOKENS["cardSageSoft"],
        "cardSandSoft": DARK_ORGANIC_TOKENS["cardSandSoft"],
        "ribbonTerracotta": DARK_ORGANIC_TOKENS["ribbonTerracotta"],
        "ribbonMoss": DARK_ORGANIC_TOKENS["ribbonMoss"],
    }
    border_colors = parse_border_colors(color_src)
    studio_fonts = parse_studio_fonts(type_src)

    bundled_packs, bundled_bytes = load_bundled_packs()
    catalog, catalog_bytes = load_catalog()
    kaomoji = json.loads(KAOMOJI_JSON.read_text(encoding="utf-8"))
    quick_phrases = json.loads(QUICK_PHRASES_JSON.read_text(encoding="utf-8"))

    total_bundled_stickers = sum(len(p["stickers"]) for p in bundled_packs)
    total_preview_images = sum(len(p["previews"]) for p in catalog["packs"])

    return {
        "meta": {
            "appName": "Kmoji",
            "device": "Redmi Note 13 Pro 5G",
            "viewportWidth": 411,
            "viewportHeight": 860,
            "bundledStickerCount": total_bundled_stickers,
            "catalogPackCount": len(catalog["packs"]),
            "catalogPreviewCount": total_preview_images,
            "rawWebpBytes": bundled_bytes + catalog_bytes,
        },
        "themes": {
            "light": light_tokens,
            "dark": dark_tokens,
        },
        "borderColors": border_colors,
        "studioFonts": studio_fonts,
        "bundledPacks": bundled_packs,
        "catalog": catalog,
        "kaomoji": kaomoji,
        "quickPhrases": quick_phrases,
    }


HTML_TEMPLATE = r"""<!DOCTYPE html>
<html lang="vi" data-theme="light">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Kmoji — Organic Earthy Pastel Preview (Stage 1)</title>
<style>
__THEME_CSS__

* { box-sizing: border-box; margin: 0; padding: 0; -webkit-tap-highlight-color: transparent; }

html, body {
  min-height: 100vh;
  background: var(--shell-bg);
  color: var(--appTextPrimary);
  font-family: system-ui, -apple-system, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
  font-size: 14px;
  line-height: 1.4;
}

button, input, select, textarea { font-family: inherit; font-size: inherit; color: inherit; }
button { cursor: pointer; border: none; background: none; }
button:focus-visible, input:focus-visible, select:focus-visible, textarea:focus-visible {
  outline: 2px solid var(--imeAccent);
  outline-offset: 2px;
}

/* Scrollbar styling */
::-webkit-scrollbar { width: 5px; height: 5px; }
::-webkit-scrollbar-track { background: transparent; }
::-webkit-scrollbar-thumb { background: var(--appOutline); border-radius: 99px; }

/* Desktop Showcase Layout */
.showcase {
  display: grid;
  grid-template-columns: 336px minmax(0, 1fr);
  min-height: 100vh;
  gap: 0;
}

.sidebar {
  background: var(--appSurface);
  border-right: 1px solid var(--appOutline);
  padding: 18px 16px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  overflow-y: auto;
  max-height: 100vh;
  position: sticky;
  top: 0;
}

.brand-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--appOutline);
}
.brand-mark {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  display: grid;
  place-items: center;
  font-weight: 800;
  font-size: 18px;
  letter-spacing: -0.02em;
  flex-shrink: 0;
}
.brand-title { font-size: 16px; font-weight: 700; color: var(--appTextPrimary); line-height: 1.2; }
.brand-sub { font-size: 11px; color: var(--appTextSecondary); }

.side-section { display: flex; flex-direction: column; gap: 8px; }
.side-label {
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  color: var(--appTextSecondary);
}

.surface-nav { display: flex; flex-direction: column; gap: 6px; }
.surface-btn {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
  border-radius: 12px;
  border: 1px solid var(--appOutline);
  background: var(--appBackground);
  color: var(--appTextPrimary);
  text-align: left;
  transition: background 0.15s, border-color 0.15s;
}
.surface-btn:hover { background: var(--appSurfaceVariant); }
.surface-btn.active {
  background: var(--imeAccentContainer);
  border-color: var(--imeAccent);
  color: var(--appTextPrimary);
}
.surface-btn svg { width: 18px; height: 18px; flex-shrink: 0; color: var(--imeAccent); }
.surface-btn-meta { display: flex; flex-direction: column; min-width: 0; }
.surface-btn-title { font-size: 13px; font-weight: 600; }
.surface-btn-desc { font-size: 11px; color: var(--appTextSecondary); }

.seg-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.seg-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 10px;
  border-radius: 10px;
  border: 1px solid var(--appOutline);
  background: var(--appBackground);
  color: var(--appTextSecondary);
  font-size: 12px;
  font-weight: 600;
}
.seg-btn svg { width: 14px; height: 14px; }
.seg-btn.active {
  background: var(--imeAccent);
  border-color: var(--imeAccent);
  color: var(--imeKeyActionOn);
}

.token-card {
  border: 1px solid var(--appOutline);
  border-radius: 12px;
  padding: 10px;
  background: var(--appBackground);
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.token-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.token-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px;
  border-radius: 8px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  min-width: 0;
}
.token-swatch {
  width: 16px;
  height: 16px;
  border-radius: 5px;
  border: 1px solid rgba(128,128,128,0.35);
  flex-shrink: 0;
}
.token-text { min-width: 0; display: flex; flex-direction: column; }
.token-name { font-size: 10px; font-weight: 600; color: var(--appTextPrimary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.token-hex { font-size: 10px; font-family: ui-monospace, Consolas, monospace; color: var(--appTextSecondary); }

.border-swatches {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}
.border-chip {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  padding: 4px;
  border-radius: 8px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
}
.border-dot {
  width: 18px;
  height: 18px;
  border-radius: 99px;
  border: 1px solid rgba(128,128,128,0.4);
}
.border-chip span { font-size: 9px; color: var(--appTextSecondary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 100%; }

.font-list { display: flex; flex-direction: column; gap: 5px; }
.font-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 5px 8px;
  border-radius: 8px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  font-size: 12px;
}
.font-row code { font-size: 10px; color: var(--appTextSecondary); font-family: ui-monospace, Consolas, monospace; }

.meta-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.meta-pill {
  font-size: 11px;
  padding: 4px 8px;
  border-radius: 99px;
  background: var(--appSurfaceVariant);
  color: var(--appTextSecondary);
  border: 1px solid var(--appOutline);
}

/* Stage & Phone Frame */
.stage {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 20px;
  gap: 12px;
  overflow: auto;
}
.stage-bar {
  width: 411px;
  max-width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--appTextSecondary);
}
.stage-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 99px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  color: var(--appTextPrimary);
  font-weight: 600;
  font-size: 11px;
}
.dot-live { width: 7px; height: 7px; border-radius: 99px; background: var(--statusSuccess); }

.phone-bezel {
  width: 427px;
  height: 876px;
  border-radius: 46px;
  background: #14171D;
  padding: 8px;
  box-shadow: 0 28px 60px rgba(0,0,0,0.30), 0 0 0 2px #2D333F inset;
  position: relative;
  flex-shrink: 0;
}
.phone-screen {
  width: 411px;
  height: 860px;
  border-radius: 38px;
  overflow: hidden;
  background: var(--appBackground);
  display: flex;
  flex-direction: column;
  position: relative;
}

.status-bar {
  height: 30px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 600;
  color: var(--appTextPrimary);
  background: var(--appSurface);
  flex-shrink: 0;
  position: relative;
  z-index: 5;
}
.punch-hole {
  position: absolute;
  left: 50%;
  top: 8px;
  transform: translateX(-50%);
  width: 12px;
  height: 12px;
  border-radius: 99px;
  background: #0D0F13;
  box-shadow: 0 0 0 2px rgba(255,255,255,0.08);
}
.status-icons { display: flex; align-items: center; gap: 6px; }
.status-icons svg { width: 14px; height: 14px; }

.phone-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
}

/* HyperOS Bottom Inset Bar */
.nav-inset {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--appSurface);
  border-top: 1px solid var(--imeToolbarDivider);
  transition: height 0.15s ease;
}
.nav-inset.in-ime { background: var(--imeBackground); }
.nav-inset.mode-gesture { height: 18px; }
.nav-inset.mode-three { height: 48px; }
.gesture-pill {
  width: 118px;
  height: 4px;
  border-radius: 99px;
  background: var(--appTextSecondary);
  opacity: 0.55;
}
.three-btn-row {
  width: 100%;
  max-width: 280px;
  display: flex;
  align-items: center;
  justify-content: space-around;
  color: var(--appTextSecondary);
}
.three-btn-row svg { width: 18px; height: 18px; }

/* Toast */
.phone-toast {
  position: absolute;
  left: 16px;
  right: 16px;
  bottom: 66px;
  z-index: 40;
  background: var(--appTextPrimary);
  color: var(--appSurface);
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 500;
  text-align: center;
  box-shadow: 0 8px 24px rgba(0,0,0,0.28);
  opacity: 0;
  pointer-events: none;
  transform: translateY(8px);
  transition: opacity 0.18s ease, transform 0.18s ease;
}
.phone-toast.show { opacity: 1; transform: translateY(0); }

/* Common Mobile Components */
.app-topbar {
  height: 54px;
  padding: 0 12px;
  display: flex;
  align-items: center;
  gap: 8px;
  background: var(--appSurface);
  border-bottom: 1px solid var(--appOutline);
  flex-shrink: 0;
}
.app-topbar-title { font-size: 17px; font-weight: 700; flex: 1; min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.icon-btn {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--appTextPrimary);
  flex-shrink: 0;
}
.icon-btn:hover { background: var(--appSurfaceVariant); }
.icon-btn svg { width: 20px; height: 20px; }

.scroll-area {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px 14px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.bottom-nav {
  height: 60px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  background: var(--appSurface);
  border-top: 1px solid var(--appOutline);
  flex-shrink: 0;
}
.bnav-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  font-size: 10px;
  font-weight: 600;
  color: var(--appTextSecondary);
}
.bnav-btn svg { width: 20px; height: 20px; }
.bnav-btn.active { color: var(--imeAccent); }
.bnav-pill {
  padding: 3px 14px;
  border-radius: 99px;
  display: grid;
  place-items: center;
}
.bnav-btn.active .bnav-pill { background: var(--imeAccentContainer); }

.card {
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  border-radius: 16px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.card-title { font-size: 14px; font-weight: 700; color: var(--appTextPrimary); }
.card-sub { font-size: 12px; color: var(--appTextSecondary); }

.chip-row {
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding-bottom: 2px;
  flex-shrink: 0;
}
.chip {
  padding: 7px 12px;
  border-radius: 99px;
  border: 1px solid var(--appOutline);
  background: var(--appSurface);
  color: var(--appTextSecondary);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
}
.chip.active {
  background: var(--imeAccentContainer);
  border-color: var(--imeAccent);
  color: var(--appTextPrimary);
}

.field-input {
  width: 100%;
  padding: 9px 12px;
  border-radius: 12px;
  border: 1px solid var(--appOutline);
  background: var(--appSurface);
  color: var(--appTextPrimary);
  font-size: 13px;
}
.search-wrap {
  position: relative;
  display: flex;
  align-items: center;
}
.search-wrap svg {
  position: absolute;
  left: 11px;
  width: 16px;
  height: 16px;
  color: var(--appTextSecondary);
  pointer-events: none;
}
.search-wrap .field-input { padding-left: 34px; padding-right: 30px; }
.search-clear {
  position: absolute;
  right: 8px;
  width: 22px;
  height: 22px;
  border-radius: 99px;
  display: grid;
  place-items: center;
  color: var(--appTextSecondary);
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 9px 14px;
  border-radius: 11px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.btn svg { width: 15px; height: 15px; }
.btn-primary { background: var(--imeAccent); color: var(--imeKeyActionOn); }
.btn-primary:hover { filter: brightness(0.95); }
.btn-tonal { background: var(--imeAccentContainer); color: var(--appTextPrimary); }
.btn-outline { background: var(--appSurface); border: 1px solid var(--appOutline); color: var(--appTextPrimary); }
.btn-success { background: var(--statusSuccessBg); color: var(--statusSuccess); border: 1px solid var(--statusSuccess); }
.btn-danger { background: var(--statusErrorBg); color: var(--statusError); border: 1px solid var(--statusError); }
.btn-sm { padding: 6px 10px; font-size: 11px; border-radius: 9px; }
.btn-block { width: 100%; }
.btn:disabled { opacity: 0.45; cursor: not-allowed; }

.banner {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 11px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 500;
}
.banner svg { width: 16px; height: 16px; flex-shrink: 0; }
.banner-warn { background: var(--statusWarningBg); color: var(--statusWarning); border: 1px solid var(--statusWarning); }
.banner-error { background: var(--statusErrorBg); color: var(--statusError); border: 1px solid var(--statusError); }
.banner-ok { background: var(--statusSuccessBg); color: var(--statusSuccess); border: 1px solid var(--statusSuccess); }

/* Toggle Switch */
.switch {
  width: 42px;
  height: 24px;
  border-radius: 99px;
  background: var(--appOutline);
  position: relative;
  flex-shrink: 0;
  transition: background 0.16s;
}
.switch::after {
  content: '';
  position: absolute;
  top: 3px;
  left: 3px;
  width: 18px;
  height: 18px;
  border-radius: 99px;
  background: #FFFFFF;
  transition: transform 0.16s;
  box-shadow: 0 1px 3px rgba(0,0,0,0.25);
}
.switch.on { background: var(--imeAccent); }
.switch.on::after { transform: translateX(18px); }

/* Catalog Pack Card */
.pack-card {
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  border-radius: 16px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.pack-head { display: flex; align-items: center; gap: 10px; }
.pack-cover {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  background: var(--appSurfaceVariant);
  padding: 4px;
  object-fit: contain;
  flex-shrink: 0;
  border: 1px solid var(--appOutline);
}
.pack-info { flex: 1; min-width: 0; }
.pack-name { font-size: 14px; font-weight: 700; color: var(--appTextPrimary); }
.pack-meta { font-size: 11px; color: var(--appTextSecondary); margin-top: 2px; }
.badge-row { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 4px; }
.tag-pill {
  font-size: 10px;
  font-weight: 600;
  padding: 2px 7px;
  border-radius: 6px;
  background: var(--appSurfaceVariant);
  color: var(--appTextSecondary);
}
.preview-strip {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}
.preview-tile {
  aspect-ratio: 1;
  border-radius: 10px;
  background: var(--appSurfaceVariant);
  padding: 5px;
  display: grid;
  place-items: center;
  border: 1px solid var(--appOutline);
}
.preview-tile img { width: 100%; height: 100%; object-fit: contain; }
.progress-track {
  width: 100%;
  height: 6px;
  border-radius: 99px;
  background: var(--appSurfaceVariant);
  overflow: hidden;
}
.progress-fill { height: 100%; background: var(--imeAccent); transition: width 0.12s linear; }

/* Grid 4 col */
.sticker-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 7px;
}
.sticker-cell {
  aspect-ratio: 1;
  border-radius: 12px;
  background: var(--appSurfaceVariant);
  border: 1px solid var(--appOutline);
  padding: 5px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  position: relative;
  transition: transform 0.08s, border-color 0.12s;
}
.sticker-cell:active { transform: scale(0.95); }
.sticker-cell:hover { border-color: var(--imeAccent); }
.sticker-cell img { width: 100%; height: 100%; object-fit: contain; pointer-events: none; }
.fav-star {
  position: absolute;
  top: 3px;
  right: 3px;
  width: 18px;
  height: 18px;
  border-radius: 99px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  display: grid;
  place-items: center;
  color: var(--appTextSecondary);
}
.fav-star.on { color: #F59E0B; border-color: #F59E0B; }
.fav-star svg { width: 10px; height: 10px; }

/* Sticker Editor Item */
.editor-sticker-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 9px;
  border-radius: 12px;
  border: 1px solid var(--appOutline);
  background: var(--appBackground);
}
.editor-sticker-row img {
  width: 52px;
  height: 52px;
  object-fit: contain;
  border-radius: 10px;
  background: var(--appSurfaceVariant);
  padding: 4px;
  flex-shrink: 0;
}
.editor-sticker-body { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6px; }

/* Onboarding */
.step-bars { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
.step-bar { height: 6px; border-radius: 99px; background: var(--appOutline); }
.step-bar.done { background: var(--imeAccent); }
.onboard-art {
  width: 100%;
  height: 126px;
  border-radius: 14px;
  background: var(--imeAccentContainer);
  display: grid;
  place-items: center;
  color: var(--imeAccent);
  overflow: hidden;
}
.onboard-art svg {
  width: 56px;
  height: 56px;
  display: block;
}
.check-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border-radius: 12px;
  border: 1px solid var(--appOutline);
  background: var(--appBackground);
  cursor: pointer;
}
.check-item.done { border-color: var(--statusSuccess); background: var(--statusSuccessBg); }
.check-box {
  width: 22px;
  height: 22px;
  border-radius: 7px;
  border: 2px solid var(--appOutline);
  background: var(--appSurface);
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: var(--statusSuccess);
}
.check-item.done .check-box { border-color: var(--statusSuccess); background: var(--appSurface); }
.check-box svg { width: 14px; height: 14px; }

/* Studio */
.studio-steps {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 4px;
  padding: 8px 10px;
  background: var(--appSurface);
  border-bottom: 1px solid var(--appOutline);
  flex-shrink: 0;
}
.studio-step-btn {
  padding: 6px 2px;
  border-radius: 9px;
  font-size: 10px;
  font-weight: 700;
  color: var(--appTextSecondary);
  background: var(--appBackground);
  border: 1px solid var(--appOutline);
  text-align: center;
}
.studio-step-btn.active {
  background: var(--imeAccent);
  border-color: var(--imeAccent);
  color: var(--imeKeyActionOn);
}
.studio-step-btn.done {
  background: var(--imeAccentContainer);
  border-color: var(--imeAccent);
  color: var(--appTextPrimary);
}
.studio-canvas-wrap {
  padding: 10px 14px 6px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  background: var(--appBackground);
  flex-shrink: 0;
}
.checkerboard {
  width: 248px;
  height: 248px;
  border-radius: 16px;
  border: 1px solid var(--appOutline);
  background-image:
    linear-gradient(45deg, var(--appSurfaceVariant) 25%, transparent 25%),
    linear-gradient(-45deg, var(--appSurfaceVariant) 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, var(--appSurfaceVariant) 75%),
    linear-gradient(-45deg, transparent 75%, var(--appSurfaceVariant) 75%);
  background-size: 18px 18px;
  background-position: 0 0, 0 9px, 9px -9px, -9px 0;
  background-color: var(--appSurface);
  position: relative;
  overflow: hidden;
  touch-action: none;
}
.checkerboard.bg-dark { background: #121417; }
.checkerboard.bg-light { background: #FFFFFF; }
#studio-canvas {
  width: 100%;
  height: 100%;
  display: block;
  cursor: crosshair;
}
.brush-cursor {
  position: absolute;
  border-radius: 99px;
  border: 2px solid var(--imeAccent);
  background: rgba(61, 36, 28, 0.14);
  pointer-events: none;
  transform: translate(-50%, -50%);
  display: none;
}
.color-palette-row {
  display: flex;
  gap: 7px;
  flex-wrap: wrap;
}
.swatch-btn {
  width: 28px;
  height: 28px;
  border-radius: 99px;
  border: 2px solid var(--appOutline);
  position: relative;
}
.swatch-btn.active {
  border-color: var(--imeAccent);
  box-shadow: 0 0 0 2px var(--imeAccentContainer);
  transform: scale(1.1);
}
.studio-footer {
  padding: 8px 14px;
  background: var(--appSurface);
  border-top: 1px solid var(--appOutline);
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

/* Range Slider */
input[type="range"] {
  width: 100%;
  accent-color: var(--imeAccent);
  cursor: pointer;
}

/* IME Surface */
.chat-app-bar {
  padding: 8px 10px;
  background: var(--appSurface);
  border-bottom: 1px solid var(--appOutline);
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex-shrink: 0;
}
.chat-messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  background: var(--appBackground);
}
.msg-bubble {
  max-width: 82%;
  padding: 8px 11px;
  border-radius: 14px;
  font-size: 12px;
  line-height: 1.35;
}
.msg-in {
  align-self: flex-start;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  color: var(--appTextPrimary);
  border-bottom-left-radius: 4px;
}
.msg-out {
  align-self: flex-end;
  background: var(--imeAccentContainer);
  border: 1px solid var(--imeAccent);
  color: var(--appTextPrimary);
  border-bottom-right-radius: 4px;
}
.msg-sticker {
  align-self: flex-end;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  border-radius: 14px;
  padding: 6px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}
.msg-sticker img { width: 92px; height: 92px; object-fit: contain; }
.tier-tag {
  font-size: 9px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 99px;
  background: var(--appSurfaceVariant);
  color: var(--appTextSecondary);
}

.chat-draft-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  background: var(--appSurface);
  border-top: 1px solid var(--appOutline);
  flex-shrink: 0;
}

.ime-drawer-outer {
  background: var(--imeBackground);
  border-top: 1px solid var(--imeToolbarDivider);
  flex-shrink: 0;
  transition: padding 0.15s ease;
}
.ime-drawer {
  display: flex;
  flex-direction: column;
  background: var(--imeBackground);
  transition: height 0.15s ease;
  overflow: hidden;
}
.ime-topbar {
  height: 44px;
  padding: 4px 6px;
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--imeToolbarSurface);
  border-bottom: 1px solid var(--imeToolbarDivider);
  flex-shrink: 0;
}
.ime-back-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 8px;
  border-radius: 9px;
  background: var(--imeKeyFunctional);
  color: var(--imeTextPrimary);
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
}
.ime-back-btn svg { width: 14px; height: 14px; }
.ime-search-input {
  flex: 1;
  min-width: 0;
  height: 32px;
  padding: 0 10px;
  border-radius: 9px;
  border: 1px solid var(--imeToolbarDivider);
  background: var(--imeKeyNormal);
  color: var(--imeTextPrimary);
  font-size: 12px;
}
.ime-plus-btn {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
.ime-plus-btn svg { width: 16px; height: 16px; }

.ime-fallback {
  height: 44px;
  padding: 4px 8px;
  background: var(--statusWarningBg);
  border-bottom: 1px solid var(--statusWarning);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-shrink: 0;
  position: relative;
  overflow: hidden;
}
.ime-fallback-bar {
  position: absolute;
  left: 0;
  bottom: 0;
  height: 3px;
  background: var(--statusWarning);
  transition: width 0.1s linear;
}
.ime-fallback-text { font-size: 11px; font-weight: 600; color: var(--statusWarning); min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.ime-tabs {
  height: 34px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  border-bottom: 1px solid var(--imeToolbarDivider);
  background: var(--imeToolbarSurface);
  flex-shrink: 0;
}
.ime-tab {
  font-size: 11px;
  font-weight: 600;
  color: var(--imeTextSecondary);
  border-bottom: 2px solid transparent;
}
.ime-tab.active {
  color: var(--imeAccent);
  border-bottom-color: var(--imeAccent);
  background: var(--imeAccentContainer);
}

.ime-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 7px;
}

.ime-pack-bar {
  height: 40px;
  border-top: 1px solid var(--imeToolbarDivider);
  background: var(--imeToolbarSurface);
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 0 6px;
  overflow-x: auto;
  flex-shrink: 0;
}
.ime-pack-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 8px;
  font-size: 10px;
  font-weight: 600;
  color: var(--imeTextSecondary);
  white-space: nowrap;
  flex-shrink: 0;
  border: 1px solid transparent;
}
.ime-pack-btn.active {
  background: var(--imeKeyNormal);
  color: var(--imeTextPrimary);
  border-color: var(--imeAccent);
}
.ime-pack-btn img { width: 18px; height: 18px; object-fit: contain; }
.ime-pack-btn svg { width: 14px; height: 14px; }

.kaomoji-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 5px;
}
.kaomoji-key {
  padding: 8px 4px;
  border-radius: 8px;
  background: var(--imeKeyNormal);
  border: 1px solid var(--imeToolbarDivider);
  color: var(--imeTextPrimary);
  font-size: 12px;
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kaomoji-key:active { background: var(--imeKeyNormalPressed); }
.emoji-grid {
  display: grid;
  grid-template-columns: repeat(8, 1fr);
  gap: 4px;
}
.emoji-key {
  aspect-ratio: 1;
  border-radius: 8px;
  background: var(--imeKeyNormal);
  border: 1px solid var(--imeToolbarDivider);
  font-size: 18px;
  display: grid;
  place-items: center;
}
.emoji-key:active { background: var(--imeKeyNormalPressed); }

.clip-item {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 7px 8px;
  border-radius: 9px;
  background: var(--imeKeyNormal);
  border: 1px solid var(--imeToolbarDivider);
  margin-bottom: 6px;
}
.clip-item.pinned { border-color: var(--imeAccent); }
.clip-text { font-size: 11px; color: var(--imeTextPrimary); word-break: break-word; }
.clip-meta { display: flex; align-items: center; justify-content: space-between; gap: 6px; font-size: 10px; color: var(--imeTextSecondary); }

/* Modal sheet inside phone */
.sheet-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(0,0,0,0.45);
  z-index: 30;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  padding: 12px;
}
.sheet-box {
  width: 100%;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  border-radius: 18px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 80%;
  overflow-y: auto;
}

.empty-box {
  padding: 24px 12px;
  text-align: center;
  color: var(--appTextSecondary);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}
.empty-box svg { width: 28px; height: 28px; opacity: 0.65; }

.row-between { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.row-gap { display: flex; align-items: center; gap: 6px; }
.flex-1 { flex: 1; min-width: 0; }
.hidden { display: none !important; }

/* Responsive */
@media (max-width: 860px) {
  .showcase { grid-template-columns: 1fr; }
  .sidebar { position: static; max-height: none; border-right: none; border-bottom: 1px solid var(--appOutline); }
  .stage { padding: 14px 8px 24px; }
}

/* =====================================================================
 * Stage 1: Organic Earthy Pastel Identity + Hybrid Hub Layout
 * Pure Espresso / Apricot / Sage / Warm Taupe / Warm Cream
 * Zero Material Blue, Coral, or Navy
 * ===================================================================== */
html, body {
  font-family: 'Be Vietnam Pro', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif;
  background: var(--shell-bg);
  color: var(--appTextPrimary);
}

.phone-bezel {
  border-radius: 44px;
  padding: 10px;
  background: #231C18;
  box-shadow: var(--phone-shadow);
}
.phone-screen {
  border-radius: 34px;
  background: var(--appBackground);
  color: var(--appTextPrimary);
  position: relative;
}
.status-bar {
  background: transparent;
  color: var(--appTextPrimary);
}

/* Desktop Sidebar refinements */
.sidebar {
  background: var(--appSurface);
  border-right: 1px solid var(--appOutline);
}
.brand-mark {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  background: var(--cardApricot);
  color: #3D241C;
  border-radius: 13px;
  box-shadow: 0 3px 0 var(--cardApricotLip);
  font-weight: 800;
  font-size: 20px;
}
html[data-theme="dark"] .brand-mark {
  background: var(--imeAccent);
  color: #2A1811;
  box-shadow: 0 3px 0 #A8793E;
}
.brand-title {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 19px;
  color: var(--appTextPrimary);
}
.surface-btn {
  border-radius: 16px;
  border: 1.5px solid var(--appOutline);
  background: var(--appBackground);
}
.surface-btn.active {
  background: var(--imeAccentContainer);
  border-color: var(--imeAccent);
}
.surface-btn.active .surface-btn-title {
  color: var(--appTextPrimary);
}
.seg-btn {
  border-radius: 999px;
  font-weight: 700;
}
.seg-btn.active {
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  border-color: var(--imeAccent);
}
.token-card {
  border-radius: 18px;
  border: 1px solid var(--appOutline);
  background: var(--appBackground);
}
.wcag-note {
  font-size: 11px;
  color: var(--statusSuccess);
  background: var(--statusSuccessBg);
  padding: 6px 9px;
  border-radius: 10px;
  font-weight: 600;
  line-height: 1.35;
}
.stage-badge {
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  border-radius: 999px;
  color: var(--appTextPrimary);
  font-weight: 700;
}
.dot-live {
  background: var(--statusSuccess);
  box-shadow: 0 0 0 3px var(--statusSuccessBg);
}

/* Shared organic controls */
.btn {
  border-radius: 999px;
  font-weight: 700;
  letter-spacing: 0.01em;
}
.btn-primary {
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  border: 1px solid transparent;
}
.btn-primary:hover {
  filter: brightness(1.06);
}
.btn-tonal {
  background: var(--imeAccentContainer);
  color: var(--appTextPrimary);
  border: 1px solid var(--appOutline);
}
.btn-outline {
  background: var(--appSurface);
  color: var(--appTextPrimary);
  border: 1.5px solid var(--appOutline);
}
.btn-success {
  background: var(--statusSuccessBg);
  color: var(--statusSuccess);
  border: 1px solid var(--statusSuccess);
}
.btn-danger {
  background: var(--statusErrorBg);
  color: var(--statusError);
  border: 1px solid var(--statusError);
}
.card {
  border-radius: 22px;
  border: 1px solid var(--appOutline);
  background: var(--appSurface);
  padding: 14px;
  gap: 10px;
}
.card-title {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 15px;
  color: var(--appTextPrimary);
  letter-spacing: -0.01em;
}
.field-input {
  border-radius: 999px;
  border: 1.5px solid var(--appOutline);
  background: var(--appSurface);
  color: var(--appTextPrimary);
}
textarea.field-input {
  border-radius: 16px;
}
.chip {
  border-radius: 999px;
  border: 1.5px solid var(--appOutline);
  background: var(--appSurface);
  color: var(--appTextSecondary);
  font-weight: 700;
  padding: 6px 12px;
  white-space: nowrap;
  flex-shrink: 0;
}
.chip.active {
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  border-color: var(--imeAccent);
}
.switch {
  background: var(--appOutline);
}
.switch.on {
  background: var(--statusSuccess);
}
html[data-theme="dark"] .switch.on {
  background: #5E8040;
}

/* Scroll area leaves room for floating bottom bar — prevent flex children from shrinking */
.scroll-area > * {
  flex-shrink: 0;
}
.scroll-area.has-floating-nav {
  padding: 10px 14px 96px;
  gap: 12px;
}

/* Companion top bar (sub-screens) */
.app-topbar {
  background: var(--appBackground);
  border-bottom: 1px solid var(--appOutline);
  padding: 10px 14px;
}
.app-topbar-title {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 19px;
  color: var(--appTextPrimary);
}

/* ===== Home Hub (Hybrid Image 1 + Image 2) ===== */
.hub-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 2px 2px 0;
}
.hub-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.hub-logo {
  width: 44px;
  height: 44px;
  border-radius: 15px;
  background: var(--cardApricot);
  color: #3D241C;
  box-shadow: 0 4px 0 var(--cardApricotLip);
  display: grid;
  place-items: center;
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 24px;
  font-weight: 800;
  flex-shrink: 0;
}
html[data-theme="dark"] .hub-logo {
  background: var(--imeAccent);
  color: #2A1811;
  box-shadow: 0 4px 0 #A8793E;
}
.hub-greet {
  font-size: 11px;
  font-weight: 600;
  color: var(--appTextSecondary);
  line-height: 1.15;
}
.hub-title {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 22px;
  font-weight: 800;
  color: var(--appTextPrimary);
  line-height: 1.1;
  letter-spacing: -0.02em;
}
.hub-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.hub-studio-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 8px 13px;
  border-radius: 999px;
  background: var(--cardApricot);
  color: #3D241C;
  font-size: 12px;
  font-weight: 800;
  box-shadow: 0 2px 0 var(--cardApricotLip);
}
html[data-theme="dark"] .hub-studio-pill {
  background: var(--imeAccent);
  color: #2A1811;
  box-shadow: 0 2px 0 #A8793E;
}
.hub-studio-pill svg { width: 14px; height: 14px; }
.hub-gear-btn {
  width: 38px;
  height: 38px;
  border-radius: 999px;
  background: var(--appSurfaceVariant);
  border: 1px solid var(--appOutline);
  color: var(--appTextPrimary);
  display: grid;
  place-items: center;
}
.hub-gear-btn svg { width: 18px; height: 18px; }

/* Warm Taupe IME Status Banner (Image 2 signature) */
.hero-taupe-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 14px;
  border-radius: 22px;
  background: var(--heroTaupe);
  color: #FAF7F2;
  width: 100%;
  text-align: left;
  transition: transform 0.15s ease;
}
.hero-taupe-banner:active { transform: scale(0.99); }
.hero-shield {
  width: 40px;
  height: 40px;
  border-radius: 13px;
  background: #F8CA88;
  color: #3D241C;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  box-shadow: 0 3px 0 #C48A3B;
}
.hero-shield svg { width: 20px; height: 20px; }
.hero-banner-copy { flex: 1; min-width: 0; }
.hero-banner-title {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 14px;
  color: #FAF7F2;
  line-height: 1.2;
}
.hero-banner-sub {
  font-size: 11px;
  color: #E7DDD3;
  line-height: 1.25;
}
.hero-ring {
  width: 44px;
  height: 44px;
  position: relative;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
.hero-ring svg { width: 44px; height: 44px; transform: rotate(-90deg); }
.hero-ring span {
  position: absolute;
  font-size: 10px;
  font-weight: 800;
  color: #FAF7F2;
}

/* Circular shortcut row (Image 2 signature) */
.shortcut-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  padding: 2px 0;
}
.shortcut-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--appTextPrimary);
  font-size: 11px;
  font-weight: 700;
}
.shortcut-circle {
  width: 54px;
  height: 54px;
  border-radius: 999px;
  background: var(--appSurface);
  border: 1.5px solid var(--appOutline);
  display: grid;
  place-items: center;
  color: var(--caramelAccent);
  transition: transform 0.15s ease, background 0.15s ease;
}
.shortcut-item:hover .shortcut-circle {
  background: var(--imeAccentContainer);
  transform: translateY(-2px);
}
.shortcut-circle svg { width: 22px; height: 22px; }

/* Featured Sticker Grid (Image 1 structure + Image 2 pastel tones) */
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.section-heading {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 18px;
  font-weight: 800;
  color: var(--appTextPrimary);
  letter-spacing: -0.015em;
}
.section-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 700;
  color: var(--caramelAccent);
}
.section-link svg { width: 14px; height: 14px; }

.featured-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 9px;
}
.featured-tile {
  aspect-ratio: 1;
  border-radius: 18px;
  padding: 7px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(61, 36, 28, 0.06);
  transition: transform 0.15s ease;
}
.featured-tile:hover { transform: translateY(-2px); }
.featured-tile.tint-apricot { background: var(--cardApricotSoft); }
.featured-tile.tint-sage { background: var(--cardSageSoft); }
.featured-tile.tint-sand { background: var(--cardSandSoft); }
.featured-tile img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

/* Pastel Catalog Pack Cards (Image 2 signature) */
.organic-pack-card {
  border-radius: 22px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  position: relative;
  overflow: hidden;
  border: 1px solid rgba(61, 36, 28, 0.08);
}
.organic-pack-card.tone-apricot { background: var(--cardApricot); }
.organic-pack-card.tone-sage { background: var(--cardSage); }
.pack-ribbon {
  position: absolute;
  top: 0;
  right: 16px;
  min-width: 30px;
  padding: 5px 7px 7px;
  border-radius: 0 0 10px 10px;
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 12px;
  font-weight: 800;
  color: #FAF7F2;
  text-align: center;
  line-height: 1;
}
.organic-pack-card.tone-apricot .pack-ribbon { background: var(--ribbonTerracotta); }
.organic-pack-card.tone-sage .pack-ribbon { background: var(--ribbonMoss); }
.organic-pack-top {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-right: 40px;
}
.organic-pack-cover {
  width: 50px;
  height: 50px;
  border-radius: 15px;
  background: rgba(255, 255, 255, 0.72);
  padding: 4px;
  object-fit: contain;
  flex-shrink: 0;
}
html[data-theme="dark"] .organic-pack-cover {
  background: rgba(255, 255, 255, 0.10);
}
.organic-pack-name {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 16px;
  font-weight: 800;
  color: var(--appTextPrimary);
  line-height: 1.15;
}
.organic-pack-meta {
  font-size: 11px;
  font-weight: 600;
  color: #543D32;
}
html[data-theme="dark"] .organic-pack-meta {
  color: var(--appTextSecondary);
}
.organic-preview-strip {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 7px;
}
.organic-preview-tile {
  aspect-ratio: 1;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.76);
  padding: 5px;
  display: grid;
  place-items: center;
}
html[data-theme="dark"] .organic-preview-tile {
  background: rgba(255, 255, 255, 0.08);
}
.organic-preview-tile img { width: 100%; height: 100%; object-fit: contain; }
.organic-pack-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.organic-tag-pill {
  font-size: 10px;
  font-weight: 700;
  padding: 4px 9px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.65);
  color: #3D241C;
}
html[data-theme="dark"] .organic-tag-pill {
  background: rgba(255, 255, 255, 0.12);
  color: var(--appTextPrimary);
}
.organic-cta-espresso {
  padding: 8px 16px;
  border-radius: 999px;
  background: #3D241C;
  color: #FAF7F2;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}
html[data-theme="dark"] .organic-cta-espresso {
  background: #F5BC70;
  color: #2A1811;
}
.organic-cta-sage {
  padding: 8px 14px;
  border-radius: 999px;
  background: var(--statusSuccessBg);
  color: var(--statusSuccess);
  border: 1px solid var(--statusSuccess);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

/* Search wrapper — fix icon overlapping placeholder text */
.search-wrap {
  display: flex;
  align-items: center;
  gap: 7px;
  background: var(--appSurface);
  border: 1.5px solid var(--appOutline);
  border-radius: 999px;
  padding: 0 12px;
  height: 42px;
  position: relative;
}
.search-wrap svg {
  position: static !important;
  left: auto !important;
  width: 16px;
  height: 16px;
  color: var(--appTextSecondary);
  flex-shrink: 0;
  pointer-events: none;
}
.search-wrap .field-input {
  border: none !important;
  background: transparent !important;
  padding: 0 !important;
  height: 100%;
  flex: 1;
  min-width: 0;
  font-size: 12px;
}
.search-wrap .search-clear {
  position: static !important;
  padding: 2px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
/* Category chips wrap cleanly — zero horizontal scrollbar or clipped pills */
.chip-row {
  flex-wrap: wrap;
  overflow-x: visible;
  scrollbar-width: none;
  gap: 6px;
}
.chip-row .chip {
  font-size: 11px;
  padding: 5px 10px;
}
.ime-body .chip-row {
  flex-wrap: nowrap;
  overflow-x: auto;
  scrollbar-width: none;
  padding-right: 14px;
  -webkit-mask-image: linear-gradient(to right, #000 90%, transparent 100%);
  mask-image: linear-gradient(to right, #000 90%, transparent 100%);
}
.ime-body .chip-row::-webkit-scrollbar {
  display: none;
}
/* Theme-aware toast pill (warm Espresso in Light, soft Espresso card in Dark) */
.phone-toast {
  background: #3D241C !important;
  color: #FAF7F2 !important;
  border: 1px solid rgba(250, 247, 242, 0.14);
  border-radius: 999px;
  padding: 8px 14px;
  font-size: 11px;
  font-weight: 700;
}
html[data-theme="dark"] .phone-toast {
  background: var(--appSurface) !important;
  color: var(--appTextPrimary) !important;
  border: 1px solid var(--imeAccent);
}

/* Floating Bottom Navigation Bar (Image 2 signature) */
.floating-bottom-nav {
  position: absolute;
  left: 14px;
  right: 14px;
  bottom: 10px;
  height: 62px;
  border-radius: 28px;
  background: var(--appSurface);
  border: 1px solid var(--appOutline);
  box-shadow: 0 10px 26px rgba(61, 36, 28, 0.14);
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  align-items: center;
  padding: 0 12px;
  z-index: 20;
}
html[data-theme="dark"] .floating-bottom-nav {
  box-shadow: 0 10px 28px rgba(0, 0, 0, 0.55);
}
.fbnav-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  color: var(--appTextSecondary);
  font-size: 10px;
  font-weight: 700;
  height: 100%;
}
.fbnav-circle {
  width: 40px;
  height: 40px;
  border-radius: 999px;
  display: grid;
  place-items: center;
  transition: background 0.15s ease, color 0.15s ease;
}
.fbnav-circle svg { width: 20px; height: 20px; }
.fbnav-btn.active .fbnav-circle {
  background: var(--imeAccent);
  color: var(--imeKeyActionOn);
  width: 44px;
  height: 44px;
}
.fbnav-btn.active .fbnav-label { display: none; }

/* My Packs (Leaderboard Row Rhythm - Image 2) */
.mypacks-summary {
  border-radius: 22px;
  background: var(--cardSage);
  padding: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.mypacks-stat-num {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 20px;
  font-weight: 800;
  color: var(--appTextPrimary);
  line-height: 1;
}
.mypacks-stat-lbl {
  font-size: 11px;
  font-weight: 600;
  color: #465738;
}
html[data-theme="dark"] .mypacks-stat-lbl { color: var(--appTextSecondary); }

.leaderboard-row {
  border-radius: 20px;
  background: var(--appSurface);
  border: 1.5px solid var(--appOutline);
  padding: 11px 12px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.leaderboard-row.selected-rank {
  border-color: var(--imeAccent);
  background: var(--appSurface);
}
.lb-rank {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 14px;
  color: var(--appTextSecondary);
  width: 22px;
  text-align: center;
  flex-shrink: 0;
}
.lb-avatar {
  width: 44px;
  height: 44px;
  border-radius: 999px;
  padding: 5px;
  object-fit: contain;
  flex-shrink: 0;
}
.lb-avatar.av-0 { background: var(--cardApricotSoft); }
.lb-avatar.av-1 { background: var(--cardSageSoft); }
.lb-avatar.av-2 { background: var(--cardSandSoft); }

/* Settings Profile View (Image 2 signature) */
.profile-hero-wrap {
  margin: -10px -14px 0;
  display: flex;
  flex-direction: column;
}
.profile-sage-hero {
  background: var(--cardSage);
  padding: 20px 18px 34px;
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}
.profile-sage-hero .hero-hills {
  position: absolute;
  inset: auto 0 0 0;
  width: 100%;
  height: 82px;
  pointer-events: none;
  opacity: 0.35;
}
.profile-avatar-ring {
  width: 72px;
  height: 72px;
  border-radius: 999px;
  background: #FAF7F2;
  border: 3px solid var(--imeAccent);
  display: grid;
  place-items: center;
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 30px;
  font-weight: 800;
  color: #3D241C;
  z-index: 1;
}
.profile-name {
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 18px;
  font-weight: 800;
  color: var(--appTextPrimary);
  z-index: 1;
}
.profile-stats {
  display: flex;
  align-items: center;
  gap: 24px;
  z-index: 1;
}
.profile-stat { text-align: center; }
.profile-stat strong {
  display: block;
  font-family: 'KmojiDisplay', 'Baloo 2', system-ui, sans-serif;
  font-size: 16px;
  color: var(--appTextPrimary);
}
.profile-stat span {
  font-size: 11px;
  font-weight: 600;
  color: #465738;
}
html[data-theme="dark"] .profile-stat span { color: var(--appTextSecondary); }

.profile-sheet {
  margin-top: -20px;
  border-radius: 28px 28px 0 0;
  background: var(--appSurface);
  padding: 16px 14px 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  z-index: 2;
  border-top: 1px solid var(--appOutline);
}
.profile-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid var(--appOutline);
}
.profile-row:last-child { border-bottom: none; }
.profile-icon-circle {
  width: 38px;
  height: 38px;
  border-radius: 999px;
  background: var(--imeAccentContainer);
  color: var(--caramelAccent);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
.profile-icon-circle svg { width: 18px; height: 18px; }

/* Onboarding pastel curved hero (SVG strictly 56x56, zero overlap!) */
.onboard-hero-card {
  border-radius: 26px;
  overflow: hidden;
  border: 1px solid var(--appOutline);
  background: var(--appSurface);
}
.onboard-hero-band {
  padding: 18px 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  overflow: hidden;
}
.onboard-hero-band.band-1 { background: var(--cardSage); }
.onboard-hero-band.band-2 { background: var(--cardApricot); }
.onboard-hero-band.band-3 { background: var(--cardSageSoft); }
.onboard-art {
  width: 96px;
  height: 96px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.72);
  display: grid;
  place-items: center;
  overflow: hidden;
  margin: 0 auto;
  flex-shrink: 0;
}
html[data-theme="dark"] .onboard-art { background: rgba(255, 255, 255, 0.12); }
.onboard-art svg {
  width: 52px;
  height: 52px;
  display: block;
  color: var(--appTextPrimary);
}
.onboard-body {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.step-bars {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
}
.step-bar {
  height: 6px;
  border-radius: 999px;
  background: var(--appSurfaceVariant);
}
.step-bar.done {
  background: var(--imeAccent);
}

/* Studio Step 4 font chips wrap cleanly — zero right-edge clipping */
.font-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.font-chip-row .chip {
  font-size: 11px;
  padding: 6px 10px;
}

/* Studio canvas warm backdrop */
.checkerboard {
  border-radius: 22px;
  border: 1.5px solid var(--appOutline);
  background-color: #FAF7F2;
  background-image:
    linear-gradient(45deg, #ECE4D8 25%, transparent 25%),
    linear-gradient(-45deg, #ECE4D8 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, #ECE4D8 75%),
    linear-gradient(-45deg, transparent 75%, #ECE4D8 75%);
}
.checkerboard.bg-dark { background: #141110; }
.checkerboard.bg-light { background: #FFFFFF; }
.studio-step-btn { border-radius: 999px; }

/* IME Bottom Pack Bar — hide raw scrollbar, sleek fade edge & compact pills */
.ime-pack-bar {
  height: 44px;
  padding: 0 18px 0 8px;
  gap: 5px;
  background: var(--imeToolbarSurface);
  border-top: 1px solid var(--imeToolbarDivider);
  overflow-x: auto;
  scrollbar-width: none;
  -webkit-mask-image: linear-gradient(to right, #000 91%, transparent 100%);
  mask-image: linear-gradient(to right, #000 91%, transparent 100%);
}
.ime-pack-bar::-webkit-scrollbar {
  display: none;
}
.ime-pack-btn {
  padding: 5px 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  color: var(--imeTextSecondary);
  flex-shrink: 0;
}
.ime-pack-btn span {
  max-width: 68px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ime-pack-btn.active {
  background: var(--imeKeyNormal);
  color: var(--imeTextPrimary);
  border-color: var(--imeAccent);
}
.ime-plus-btn {
  border-radius: 999px;
  background: var(--imeAccentContainer);
  color: var(--caramelAccent);
  border: 1px solid var(--appOutline);
}
.ime-back-btn {
  border-radius: 999px;
  background: var(--imeKeyFunctional);
  color: var(--imeTextPrimary);
}
.ime-search-input {
  border-radius: 999px;
  background: var(--imeKeyNormal);
  border: 1px solid var(--imeToolbarDivider);
}
.ime-fallback {
  background: var(--statusWarningBg);
  border-bottom: 1px solid var(--statusWarning);
}
.ime-fallback-bar { background: var(--statusWarning); }
.ime-fallback-text { color: var(--statusWarning); }
.ime-tab.active {
  color: var(--imeAccent);
  border-bottom-color: var(--imeAccent);
  background: var(--imeAccentContainer);
}

/* Sticker cells warm organic rounding */
.sticker-cell {
  border-radius: 14px;
  border: 1px solid var(--appOutline);
  background: var(--appSurface);
}
.sticker-cell:hover {
  border-color: var(--imeAccent);
}
.fav-star.on {
  color: #D4882A;
}

/* Nav inset */
.nav-inset {
  background: var(--appBackground);
}
.nav-inset.in-ime {
  background: var(--imeBackground);
}
.gesture-pill {
  background: var(--appTextPrimary);
  opacity: 0.35;
}

</style>
</head>
<body>
<div class="showcase">
  <!-- LEFT CONTROL SIDEBAR -->
  <aside class="sidebar">
    <div class="brand-head">
      <div class="brand-mark">K</div>
      <div>
        <div class="brand-title">Kmoji Preview</div>
        <div class="brand-sub">Organic Earthy Pastel | Stage 1</div>
      </div>
    </div>

    <div class="side-section">
      <div class="side-label">Bề mặt tương tác (Surface)</div>
      <nav class="surface-nav" id="surface-nav">
        <button type="button" class="surface-btn active" data-surface="companion">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/></svg>
          <span class="surface-btn-meta">
            <span class="surface-btn-title">Companion App</span>
            <span class="surface-btn-desc">Kho Sticker, Bộ của tôi, Onboarding, Cài đặt</span>
          </span>
        </button>
        <button type="button" class="surface-btn" data-surface="studio">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 19l7-7 3 3-7 7-3-3z"/><path d="M18 13l-1.5-7.5L2 2l3.5 14.5L13 18l5-5z"/><path d="M2 2l7.586 7.586"/></svg>
          <span class="surface-btn-meta">
            <span class="surface-btn-title">Sticker Studio 5 bước</span>
            <span class="surface-btn-desc">Tách nền, cọ Canvas, viền 8 màu, 4 font chữ</span>
          </span>
        </button>
        <button type="button" class="surface-btn" data-surface="ime">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="20" height="16" rx="2"/><path d="M6 8h.01M10 8h.01M14 8h.01M18 8h.01M8 12h.01M12 12h.01M16 12h.01M7 16h10"/></svg>
          <span class="surface-btn-meta">
            <span class="surface-btn-title">Bàn phím phụ IME</span>
            <span class="surface-btn-desc">Telegram / Messenger / Zalo live chat</span>
          </span>
        </button>
      </nav>
    </div>

    <div class="side-section">
      <div class="side-label">Hệ màu (docs/DESIGN.md)</div>
      <div class="seg-row">
        <button type="button" class="seg-btn active" data-theme-toggle="light">Sáng Pastel</button>
        <button type="button" class="seg-btn" data-theme-toggle="dark">Espresso AMOLED</button>
      </div>
    </div>

    <div class="side-section">
      <div class="side-label">Điều hướng HyperOS</div>
      <div class="seg-row">
        <button type="button" class="seg-btn active" data-nav-toggle="gesture">Cử chỉ HyperOS</button>
        <button type="button" class="seg-btn" data-nav-toggle="three">3 nút điều hướng</button>
      </div>
    </div>

    <div class="side-section">
      <div class="side-label">Organic Earthy Pastel Tokens</div>
      <div class="token-card">
        <div class="wcag-note">Thuần 100% Espresso / Apricot / Sage / Warm Taupe. 25/25 cặp đạt WCAG 2.1 AA/AAA (5.39:1 - 16.47:1).</div>
        <div class="token-grid" id="token-grid"></div>
        <div class="side-label" style="margin-top:2px;">8 KmojiStickerBorderColors</div>
        <div class="border-swatches" id="border-swatches"></div>
        <div class="side-label" style="margin-top:2px;">4 Studio Fonts (Type.kt)</div>
        <div class="font-list" id="font-list"></div>
      </div>
    </div>

    <div class="side-section">
      <div class="side-label">Gói dữ liệu nhúng offline</div>
      <div class="meta-stats" id="meta-stats"></div>
    </div>
  </aside>

  <!-- CENTER PHONE MOCKUP -->
  <main class="stage">
    <div class="stage-bar">
      <span class="stage-badge"><span class="dot-live"></span><span id="stage-surface-label">Companion App</span></span>
      <span id="stage-geom-label">411x860 | IME 300dp | Lề 3dp</span>
    </div>

    <div class="phone-bezel">
      <div class="phone-screen" id="phone-screen">
        <!-- Status bar -->
        <div class="status-bar">
          <span>09:41</span>
          <div class="punch-hole"></div>
          <div class="status-icons">
            <svg viewBox="0 0 24 24" fill="currentColor"><path d="M2 18h3v3H2v-3zm5-4h3v7H7v-7zm5-4h3v11h-3V10zm5-4h3v15h-3V6z"/></svg>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M5 12.55a11 11 0 0 1 14.08 0M1.42 9a16 16 0 0 1 21.16 0M8.53 16.11a6 6 0 0 1 6.95 0"/><circle cx="12" cy="20" r="1" fill="currentColor"/></svg>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="18" height="10" rx="2"/><path d="M22 11v2"/><rect x="4" y="9" width="12" height="6" rx="1" fill="currentColor" stroke="none"/></svg>
          </div>
        </div>

        <!-- Phone Body -->
        <div class="phone-body" id="phone-body"></div>

        <!-- HyperOS Nav Inset -->
        <div class="nav-inset mode-gesture" id="nav-inset"></div>

        <!-- Toast -->
        <div class="phone-toast" id="phone-toast"></div>
      </div>
    </div>
  </main>
</div>

<script>
(function() {
  "use strict";

  const DATA = __KMOJI_PAYLOAD_JSON__;

  // Unicode emojis are used strictly inside the IME Emoji picker dataset below.
  const EMOJI_ITEMS = [
    "\u{1F600}","\u{1F602}","\u{1F923}","\u{1F60A}","\u{1F60D}","\u{1F618}","\u{1F60E}","\u{1F973}",
    "\u{1F62D}","\u{1F97A}","\u{1F621}","\u{1F631}","\u{1F914}","\u{1F634}","\u{1F92F}","\u{1F605}",
    "\u{1F44D}","\u{1F44F}","\u{1F64F}","\u{1F44C}","\u{270C}\u{FE0F}","\u{1F4AA}","\u{1F91D}","\u{1F44B}",
    "\u{2764}\u{FE0F}","\u{1F525}","\u{2728}","\u{1F389}","\u{1F4AF}","\u{2B50}","\u{1F340}","\u{2615}"
  ];

  const KAOMOJI_GROUP_LABELS = {
    happy: "Vui",
    sad: "Buồn",
    shock: "Bất ngờ",
    love: "Yêu thương",
    decor: "Trang trí"
  };

  const MAX_PACK_NAME = 40;
  const MAX_UNDO_STEPS = 15;
  const MAX_TEXT_LAYERS = 3;
  const MAX_PINNED_CLIPS = 20;

  const ICONS = {
    catalog: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h10"/><circle cx="19" cy="18" r="2"/></svg>',
    packs: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5z"/><path d="M2 17l10 5 10-5M2 12l10 5 10-5"/></svg>',
    setup: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.85 1 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="M21 21l-4.35-4.35"/></svg>',
    back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18l-6-6 6-6"/></svg>',
    close: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6L6 18M6 6l12 12"/></svg>',
    plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>',
    up: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 15l-6-6-6 6"/></svg>',
    down: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 9l6 6 6-6"/></svg>',
    check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M20 6L9 17l-5-5"/></svg>',
    star: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87L18.18 22 12 18.56 5.82 22 7 14.14l-5-4.87 6.91-1.01L12 2z"/></svg>',
    clock: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>',
    trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/></svg>',
    share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.59 13.51l6.83 3.98M15.41 6.51l-6.82 3.98"/></svg>',
    wifiOff: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 1l22 22M16.72 11.06A10.94 10.94 0 0 1 19 12.55M5 12.55a10.94 10.94 0 0 1 5.17-2.39M10.71 5.05A16 16 0 0 1 22.58 9M1.42 9a15.91 15.91 0 0 1 4.7-2.88M8.53 16.11a6 6 0 0 1 6.95 0"/><circle cx="12" cy="20" r="1" fill="currentColor"/></svg>',
    pin: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 17v5M9 3h6l-1 7 3 3H7l3-3-1-7z"/></svg>',
    send: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z"/></svg>',
    kbd: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="5" width="20" height="14" rx="2"/><path d="M6 9h.01M10 9h.01M14 9h.01M18 9h.01M8 13h8"/></svg>',
    warn: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><path d="M12 9v4M12 17h.01"/></svg>',
    upload: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M17 8l-5-5-5 5M12 3v12"/></svg>',
    undo: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 7v6h6"/><path d="M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13"/></svg>',
    redo: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 7v6h-6"/><path d="M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7"/></svg>',
    shield: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M9 12l2 2 4-4"/></svg>',
    chevronRight: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18l6-6-6-6"/></svg>',
    smile: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M8 14s1.5 2 4 2 4-2 4-2M9 9h.01M15 9h.01"/></svg>',
    message: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>',
    palette: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><circle cx="9" cy="10" r="1"/><circle cx="15" cy="10" r="1"/><circle cx="12" cy="15" r="1"/></svg>',
    sliders: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"/></svg>',
    broom: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3v10M5 13h14l-2 8H7l-2-8z"/></svg>'
  };

  function escapeHtml(str) {
    return String(str == null ? "" : str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function normalizeVi(raw) {
    return String(raw || "")
      .trim()
      .toLowerCase()
      .replace(/đ/g, "d")
      .replace(/Đ/g, "d")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "");
  }

  function formatSize(bytes) {
    if (!bytes) return "0 KB";
    if (bytes < 1024 * 1024) return Math.round(bytes / 1024) + " KB";
    return (bytes / (1024 * 1024)).toFixed(2) + " MB";
  }

  // Deep clone initial packs
  function initMyPacks() {
    const bundled = DATA.bundledPacks.map(function(p) {
      return {
        packId: p.packId,
        name: p.name,
        author: p.author,
        license: p.license,
        category: p.category,
        description: p.description,
        isBundled: true,
        isCustom: false,
        isVisibleOnIme: true,
        stickers: p.stickers.map(function(s) {
          return {
            id: s.id,
            label: s.label,
            tags: s.tags.slice(),
            isFavorite: Boolean(s.isFavorite),
            src: s.src
          };
        })
      };
    });
    const custom = {
      packId: "custom_my_stickers",
      name: "Của tôi",
      author: "Sticker Studio",
      license: "User Content",
      category: "vn_meme",
      description: "Các sticker bạn tự tạo trong Sticker Studio 5 bước.",
      isBundled: false,
      isCustom: true,
      isVisibleOnIme: true,
      stickers: [
        {
          id: "custom_seed_1",
          label: "Hết cứu",
          tags: ["hết cứu", "meme", "của tôi"],
          isFavorite: true,
          src: DATA.bundledPacks[1].stickers[2].src
        }
      ]
    };
    return [custom].concat(bundled);
  }

  function initCatalogEntries() {
    const fromBundled = DATA.bundledPacks.map(function(p) {
      return {
        packId: p.packId,
        name: p.name,
        author: p.author,
        license: p.license,
        attributionUrl: p.attributionUrl,
        category: p.category,
        version: p.version,
        stickerCount: p.stickerCount,
        sizeBytes: p.sizeBytes,
        description: p.description,
        coverSrc: p.coverSrc,
        previews: p.stickers.slice(0, 4).map(function(s) {
          return { id: s.id, label: s.label, tags: s.tags, src: s.src, isFavorite: s.isFavorite };
        }),
        allStickers: p.stickers,
        sampleTags: p.stickers.slice(0, 4).reduce(function(acc, s) { return acc.concat(s.tags.slice(0, 2)); }, []),
        isBundled: true,
        status: "downloaded",
        progress: 100
      };
    });
    const fromRemote = DATA.catalog.packs.map(function(p) {
      return {
        packId: p.packId,
        name: p.name,
        author: p.author,
        license: p.license,
        attributionUrl: p.attributionUrl,
        category: p.category,
        version: p.version,
        stickerCount: p.stickerCount,
        sizeBytes: p.sizeBytes,
        description: p.description,
        coverSrc: p.coverSrc,
        previews: p.previews,
        allStickers: p.previews,
        sampleTags: p.sampleTags,
        isBundled: false,
        status: "not_downloaded",
        progress: 0
      };
    });
    return fromBundled.concat(fromRemote);
  }

  const state = {
    surface: "companion",
    theme: "light",
    navMode: "gesture",

    // Companion App
    compTab: "catalog", // catalog | my_packs | onboarding | settings
    catalogCategory: "all",
    catalogSearch: "",
    catalogOffline: false,
    catalogEntries: initCatalogEntries(),
    detailPackId: null,
    editingPackId: null,
    showQuickPhraseEditor: false,
    shareSheetPackId: null,
    newPackNameInput: "",
    newPackError: "",
    renameError: "",
    myPacks: initMyPacks(),

    // Onboarding
    onboardStep: 1,
    imeEnabled: false,
    defaultPicked: false,
    testInput: "",
    checkAutostart: false,
    checkBattery: false,
    checkEdgeMargin: false,

    // Settings
    imeHeightDp: 300,
    hyperOsMarginDp: 3,
    autoReturnGboard: false,
    clipboardEnabled: true,
    cacheKb: 18842, // 18.4 MB
    cacheClearedNotice: false,
    quickPhrases: DATA.quickPhrases.map(function(qp, idx) {
      return { id: "qp_" + (idx + 1), label: qp.label, content: qp.content };
    }),
    qpDraftLabel: "",
    qpDraftContent: "",
    qpEditId: null,

    // Studio
    studioStep: 1,
    studioSourceSrc: DATA.bundledPacks[1].stickers[2].src,
    studioSourceLabel: "Hết cứu",
    studioSourcePackTab: "kmoji_vn_daily",
    studioAiSegment: true,
    studioManualCut: false,
    studioBrushMode: "erase",
    studioBrushSize: 32,
    studioOutlineWidth: 10,
    studioBorderColorIdx: 0,
    studioBackdrop: "checker", // checker | light | dark
    studioTextLayers: [
      { id: 1, text: "Hết cứu rồi!", fontId: DATA.studioFonts[0].id, colorIdx: 0, stroke: true, pos: "bottom" }
    ],
    studioActiveLayerId: 1,
    studioNextLayerId: 2,
    studioSavePackId: "custom_my_stickers",
    studioSaveTags: "hết cứu, meme, studio",
    studioNewPackDraft: "",
    studioUndoCount: 0,
    studioRedoCount: 0,

    // IME
    chatApp: "telegram", // telegram | messenger | zalo
    imeTab: "sticker", // sticker | kaomoji | clipboard | phrases
    imeSearch: "",
    imeSelectedPackId: "custom_my_stickers",
    imeKaomojiGroup: "happy", // happy | sad | shock | love | decor | emoji | recent
    imeRecentKaomoji: ["(＾▽＾)", "(╥﹏╥)"],
    recentStickerIds: ["kmoji_vn_daily_03", "kmoji_fluent_reactions_01", "kmoji_fluent_reactions_03", "kmoji_vn_daily_01"],
    chatDraft: "",
    chatMessages: [
      { id: 1, from: "in", kind: "text", text: "Nay deadline ổn không bạn?" },
      { id: 2, from: "out", kind: "text", text: "Thử mở Kmoji IME gửi sticker ngay bên dưới." }
    ],
    nextMsgId: 3,
    fallbackActive: false,
    fallbackSecondsLeft: 0,
    fallbackStickerSrc: null,
    fallbackStickerLabel: "",
    showQuickSendSheet: false,
    clipboardError: "",
    clipboardNotice: "",
    clipboardEntries: [
      { id: "c1", text: "Cảm ơn bạn nhiều nha, lát mình gửi file.", pinned: true, time: "Đã ghim" },
      { id: "c2", text: "https://github.com/NgQKhanh2906/Kmoji", pinned: true, time: "Đã ghim" },
      { id: "c3", text: "Phòng họp B204 lúc 14h00 chiều nay", pinned: false, time: "2 phút trước" },
      { id: "c4", text: "Ok la, chốt phương án này nhé.", pinned: false, time: "8 phút trước" }
    ],
    nextClipId: 5
  };

  let toastTimer = null;
  let fallbackTimer = null;
  const downloadTimers = {};

  function showToast(msg) {
    const el = document.getElementById("phone-toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function() { el.classList.remove("show"); }, 2400);
  }

  function allMyStickers() {
    const map = {};
    state.myPacks.forEach(function(pack) {
      pack.stickers.forEach(function(s) {
        if (!map[s.id]) map[s.id] = s;
      });
    });
    return Object.keys(map).map(function(k) { return map[k]; });
  }

  function findStickerById(id) {
    for (let i = 0; i < state.myPacks.length; i++) {
      const found = state.myPacks[i].stickers.find(function(s) { return s.id === id; });
      if (found) return found;
    }
    return null;
  }

  // ===== SIDEBAR & TOKEN INSPECTOR =====
  function renderInspector() {
    const tokens = DATA.themes[state.theme];
    const keys = [
      "appBackground", "appSurface",
      "appTextPrimary", "appTextSecondary",
      "cardApricot", "cardSage",
      "cardSand", "heroTaupe",
      "caramelAccent", "imeBackground",
      "statusSuccess", "statusError"
    ];
    const grid = document.getElementById("token-grid");
    grid.innerHTML = keys.map(function(k) {
      const hex = tokens[k] || "#000000";
      return '<div class="token-item">' +
        '<span class="token-swatch" style="background:' + escapeHtml(hex) + '"></span>' +
        '<span class="token-text"><span class="token-name">' + escapeHtml(k) + '</span><span class="token-hex">' + escapeHtml(hex) + '</span></span>' +
      '</div>';
    }).join("");

    document.getElementById("border-swatches").innerHTML = DATA.borderColors.map(function(c) {
      return '<div class="border-chip" title="' + escapeHtml(c.name + " " + c.hex) + '">' +
        '<span class="border-dot" style="background:' + escapeHtml(c.hex) + '"></span>' +
        '<span>' + escapeHtml(c.name) + '</span>' +
      '</div>';
    }).join("");

    document.getElementById("font-list").innerHTML = DATA.studioFonts.map(function(f) {
      return '<div class="font-row">' +
        '<span style="font-family:' + escapeHtml(f.css) + ';font-weight:' + escapeHtml(f.weight) + '">' + escapeHtml(f.label) + '</span>' +
        '<code>' + escapeHtml(f.id) + '</code>' +
      '</div>';
    }).join("");

    const rawKb = Math.round(DATA.meta.rawWebpBytes / 1024);
    document.getElementById("meta-stats").innerHTML =
      '<span class="meta-pill">' + DATA.meta.bundledStickerCount + ' sticker gốc WebP</span>' +
      '<span class="meta-pill">' + DATA.meta.catalogPackCount + ' bộ Catalog</span>' +
      '<span class="meta-pill">' + DATA.meta.catalogPreviewCount + ' ảnh preview</span>' +
      '<span class="meta-pill">WebP thô: ' + rawKb + ' KB</span>';
  }

  function updateSidebarChrome() {
    document.documentElement.setAttribute("data-theme", state.theme);
    document.querySelectorAll("[data-surface]").forEach(function(btn) {
      btn.classList.toggle("active", btn.getAttribute("data-surface") === state.surface);
    });
    document.querySelectorAll("[data-theme-toggle]").forEach(function(btn) {
      btn.classList.toggle("active", btn.getAttribute("data-theme-toggle") === state.theme);
    });
    document.querySelectorAll("[data-nav-toggle]").forEach(function(btn) {
      btn.classList.toggle("active", btn.getAttribute("data-nav-toggle") === state.navMode);
    });

    const names = {
      companion: "Companion App",
      studio: "Sticker Studio 5 bước",
      ime: "Bàn phím phụ IME"
    };
    document.getElementById("stage-surface-label").textContent = names[state.surface];
    document.getElementById("stage-geom-label").textContent =
      "411x860 | IME " + state.imeHeightDp + "dp | Lề " + state.hyperOsMarginDp + "dp";

    const inset = document.getElementById("nav-inset");
    inset.className = "nav-inset mode-" + state.navMode + (state.surface === "ime" ? " in-ime" : "");
    if (state.navMode === "gesture") {
      inset.innerHTML = '<span class="gesture-pill"></span>';
    } else {
      inset.innerHTML =
        '<div class="three-btn-row">' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h16"/></svg>' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="6" width="12" height="12" rx="2"/></svg>' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18l-6-6 6-6"/></svg>' +
        '</div>';
    }
    renderInspector();
  }

  // ===== SURFACE 1: COMPANION APP (Organic Earthy Pastel Hub) =====
  function renderCompanion(root) {
    let headerTitle = "Kho Sticker";
    let showBack = false;
    let useCustomTopbar = true;
    let bodyHtml = "";

    if (state.compTab === "catalog" && state.detailPackId) {
      const p = state.catalogEntries.find(function(x) { return x.packId === state.detailPackId; });
      headerTitle = p ? p.name : "Chi tiết bộ";
      showBack = true;
      bodyHtml = renderPackDetailHtml(p);
    } else if (state.compTab === "my_packs" && state.editingPackId) {
      const p = state.myPacks.find(function(x) { return x.packId === state.editingPackId; });
      headerTitle = "Chỉnh sửa bộ";
      showBack = true;
      bodyHtml = renderPackEditorHtml(p);
    } else if (state.compTab === "settings" && state.showQuickPhraseEditor) {
      headerTitle = "Mẫu câu nhanh";
      showBack = true;
      bodyHtml = renderQuickPhraseEditorHtml();
    } else if (state.compTab === "catalog") {
      useCustomTopbar = false;
      bodyHtml = renderCatalogHtml();
    } else if (state.compTab === "my_packs") {
      headerTitle = "Bộ của tôi";
      bodyHtml = renderMyPacksHtml();
    } else if (state.compTab === "onboarding") {
      headerTitle = "Thiết lập & Redmi";
      showBack = true;
      bodyHtml = renderOnboardingHtml();
    } else {
      useCustomTopbar = false;
      bodyHtml = renderSettingsHtml();
    }

    const activeNav = state.compTab === "onboarding" ? "settings" : state.compTab;
    const bottomNav =
      '<nav class="floating-bottom-nav" aria-label="Điều hướng chính">' +
        floatingNavBtn("catalog", activeNav, "Kho Sticker", ICONS.catalog) +
        floatingNavBtn("my_packs", activeNav, "Bộ của tôi", ICONS.packs) +
        floatingNavBtn("settings", activeNav, "Cài đặt", ICONS.settings) +
      '</nav>';

    const topBar = useCustomTopbar
      ? '<div class="app-topbar">' +
          (showBack ? '<button type="button" class="icon-btn" id="comp-back-btn" aria-label="Quay lại">' + ICONS.back + '</button>' : '') +
          '<div class="app-topbar-title">' + escapeHtml(headerTitle) + '</div>' +
          '<button type="button" class="btn btn-tonal btn-sm" id="comp-open-studio">' + ICONS.plus + '<span>Studio</span></button>' +
        '</div>'
      : '';

    const shareModal = state.shareSheetPackId ? renderShareSheetHtml(state.shareSheetPackId) : "";

    root.innerHTML =
      topBar +
      '<div class="scroll-area has-floating-nav">' + bodyHtml + '</div>' +
      bottomNav +
      shareModal;

    bindCompanionEvents(root);
  }

  function floatingNavBtn(id, activeNav, label, icon) {
    const active = activeNav === id ? " active" : "";
    return '<button type="button" class="fbnav-btn' + active + '" data-comp-tab="' + id + '" aria-label="' + escapeHtml(label) + '">' +
      '<span class="fbnav-circle">' + icon + '</span>' +
      '<span class="fbnav-label">' + escapeHtml(label) + '</span>' +
    '</button>';
  }

  function renderCatalogHtml() {
    const q = normalizeVi(state.catalogSearch);
    const filtered = state.catalogEntries.filter(function(p) {
      const catOk = state.catalogCategory === "all" || p.category === state.catalogCategory;
      if (!catOk) return false;
      if (!q) return true;
      const hitName = normalizeVi(p.name).indexOf(q) !== -1;
      const hitAuthor = normalizeVi(p.author).indexOf(q) !== -1;
      const hitTag = (p.sampleTags || []).some(function(t) { return normalizeVi(t).indexOf(q) !== -1; });
      return hitName || hitAuthor || hitTag;
    });

    const totalBundled = DATA.meta.bundledStickerCount;
    const readyCount = (state.imeEnabled ? 1 : 0) + (state.defaultPicked ? 1 : 0) + (state.checkAutostart ? 1 : 0);
    const readinessPct = readyCount === 0 ? 100 : Math.round((readyCount / 3) * 100);
    const dashOffset = (113.1 * (1 - readinessPct / 100)).toFixed(1);

    const headerHtml =
      '<div class="hub-header">' +
        '<div class="hub-brand">' +
          '<div class="hub-logo">K</div>' +
          '<div>' +
            '<div class="hub-greet">Xin chào,</div>' +
            '<div class="hub-title">Kmoji</div>' +
          '</div>' +
        '</div>' +
        '<div class="hub-actions">' +
          '<button type="button" class="hub-studio-pill" id="comp-open-studio">' + ICONS.plus + '<span>Studio</span></button>' +
          '<button type="button" class="hub-gear-btn" data-comp-tab="settings" aria-label="Cài đặt">' + ICONS.settings + '</button>' +
        '</div>' +
      '</div>';

    const bannerHtml =
      '<button type="button" class="hero-taupe-banner" data-comp-tab="onboarding">' +
        '<span class="hero-shield">' + ICONS.shield + '</span>' +
        '<span class="hero-banner-copy">' +
          '<span class="hero-banner-title" style="display:block;">Kmoji IME sẵn sàng!</span>' +
          '<span class="hero-banner-sub" style="display:block;">' + totalBundled + ' sticker sẵn • Chạm xem checklist</span>' +
        '</span>' +
        '<span class="hero-ring">' +
          '<svg viewBox="0 0 44 44"><circle cx="22" cy="22" r="18" fill="none" stroke="rgba(250,247,242,0.22)" stroke-width="4"/><circle cx="22" cy="22" r="18" fill="none" stroke="#F8CA88" stroke-width="4" stroke-linecap="round" stroke-dasharray="113.1" stroke-dashoffset="' + dashOffset + '"/></svg>' +
          '<span>' + readinessPct + '%</span>' +
        '</span>' +
      '</button>';

    const shortcutsHtml =
      '<div class="shortcut-row">' +
        '<button type="button" class="shortcut-item" id="hub-sc-studio"><span class="shortcut-circle">' + ICONS.plus + '</span><span>Tạo mới</span></button>' +
        '<button type="button" class="shortcut-item" data-comp-tab="my_packs"><span class="shortcut-circle">' + ICONS.packs + '</span><span>Bộ của tôi</span></button>' +
        '<button type="button" class="shortcut-item" id="hub-sc-kaomoji"><span class="shortcut-circle">' + ICONS.smile + '</span><span>Kaomoji</span></button>' +
        '<button type="button" class="shortcut-item" id="hub-sc-phrases"><span class="shortcut-circle">' + ICONS.message + '</span><span>Mẫu câu</span></button>' +
      '</div>';

    const featuredStickers = DATA.bundledPacks[0].stickers.slice(0, 4).concat(DATA.bundledPacks[1].stickers.slice(0, 4));
    const tints = ["tint-apricot", "tint-sage", "tint-sand", "tint-apricot", "tint-sage", "tint-sand", "tint-apricot", "tint-sage"];
    const featuredHtml =
      '<div class="section-head">' +
        '<div class="section-heading">Sticker nổi bật</div>' +
        '<button type="button" class="section-link" id="hub-see-all-ime"><span>Mở bàn phím</span>' + ICONS.chevronRight + '</button>' +
      '</div>' +
      '<div class="featured-grid">' +
        featuredStickers.map(function(s, i) {
          return '<button type="button" class="featured-tile ' + tints[i % tints.length] + '" data-hub-sticker="' + escapeHtml(s.label) + '" title="' + escapeHtml(s.label) + '">' +
            '<img src="' + s.src + '" alt="' + escapeHtml(s.label) + '">' +
          '</button>';
        }).join("") +
      '</div>';

    const offlineBar = state.catalogOffline
      ? '<div class="banner banner-warn">' + ICONS.wifiOff + '<span class="flex-1">Đang ở chế độ ngoại tuyến - hiển thị dữ liệu lưu đệm.</span>' +
        '<button type="button" class="btn btn-outline btn-sm" id="catalog-retry-btn">Thử lại</button></div>'
      : '';

    const chips = DATA.catalog.categories.map(function(c) {
      const active = state.catalogCategory === c.id ? " active" : "";
      return '<button type="button" class="chip' + active + '" data-cat="' + escapeHtml(c.id) + '">' + escapeHtml(c.label) + '</button>';
    }).join("");

    const cards = filtered.length === 0
      ? '<div class="empty-box">' + ICONS.search + '<div>Không tìm thấy bộ sticker phù hợp.</div>' +
        '<button type="button" class="btn btn-outline btn-sm" id="catalog-reset-btn">Xóa bộ lọc</button></div>'
      : filtered.map(function(p, idx) {
          const tone = idx % 2 === 0 ? "tone-apricot" : "tone-sage";
          const ribbonNum = (idx + 1 < 10 ? "0" : "") + (idx + 1);
          let actionHtml = "";
          if (p.status === "downloaded") {
            actionHtml = '<button type="button" class="organic-cta-espresso" data-open-detail="' + escapeHtml(p.packId) + '">Mở ngay</button>';
          } else if (p.status === "downloading") {
            actionHtml = '<span class="organic-cta-sage">' + p.progress + '%</span>';
          } else {
            actionHtml = '<button type="button" class="organic-cta-espresso" data-dl-pack="' + escapeHtml(p.packId) + '">Tải về</button>';
          }

          const previews = p.previews.slice(0, 4).map(function(pr) {
            return '<div class="organic-preview-tile"><img src="' + pr.src + '" alt="' + escapeHtml(pr.label) + '"></div>';
          }).join("");

          const progressBar = p.status === "downloading"
            ? '<div class="progress-track"><div class="progress-fill" style="width:' + p.progress + '%"></div></div>'
            : '';

          return '<article class="organic-pack-card ' + tone + '">' +
            '<span class="pack-ribbon">' + ribbonNum + '</span>' +
            '<div class="organic-pack-top">' +
              '<img class="organic-pack-cover" src="' + p.coverSrc + '" alt="' + escapeHtml(p.name) + '">' +
              '<div class="pack-info">' +
                '<div class="organic-pack-name">' + escapeHtml(p.name) + '</div>' +
                '<div class="organic-pack-meta">' + escapeHtml(p.author) + ' | ' + p.stickerCount + ' sticker | ' + formatSize(p.sizeBytes) + '</div>' +
              '</div>' +
            '</div>' +
            progressBar +
            '<div class="organic-preview-strip">' + previews + '</div>' +
            '<div class="organic-pack-footer">' +
              '<span class="organic-tag-pill">' + (p.status === "downloaded" ? 'Đã tải' : escapeHtml(p.license)) + '</span>' +
              actionHtml +
            '</div>' +
          '</article>';
        }).join("");

    return headerHtml +
      bannerHtml +
      shortcutsHtml +
      featuredHtml +
      '<div class="section-head" style="margin-top:2px;"><div class="section-heading">Khám phá bộ sticker</div></div>' +
      '<div class="row-between">' +
        '<div class="search-wrap flex-1">' +
          ICONS.search +
          '<input type="text" class="field-input" id="catalog-search" placeholder="Tìm không dấu (vd: het cuu, tra sua)" value="' + escapeHtml(state.catalogSearch) + '">' +
          (state.catalogSearch ? '<button type="button" class="search-clear" id="catalog-clear-search">' + ICONS.close + '</button>' : '') +
        '</div>' +
        '<button type="button" class="btn btn-sm ' + (state.catalogOffline ? 'btn-danger' : 'btn-outline') + '" id="catalog-offline-toggle" title="Giả lập ngoại tuyến">Offline</button>' +
      '</div>' +
      offlineBar +
      '<div class="chip-row">' + chips + '</div>' +
      cards;
  }

  function renderPackDetailHtml(p) {
    if (!p) return '<div class="empty-box">Không tìm thấy bộ sticker.</div>';
    const grid = p.allStickers.map(function(s) {
      return '<div class="sticker-cell" title="' + escapeHtml(s.label) + '"><img src="' + s.src + '" alt="' + escapeHtml(s.label) + '"></div>';
    }).join("");

    let dlBtn = '';
    if (p.status === "downloaded") {
      dlBtn = '<button type="button" class="btn btn-success flex-1" disabled>' + ICONS.check + ' Đã tải về máy</button>';
      if (!p.isBundled) {
        dlBtn += '<button type="button" class="btn btn-danger" data-remove-pack="' + escapeHtml(p.packId) + '">Gỡ</button>';
      }
    } else if (p.status === "downloading") {
      dlBtn = '<button type="button" class="btn btn-tonal flex-1" disabled>Đang tải ' + p.progress + '%</button>';
    } else {
      dlBtn = '<button type="button" class="btn btn-primary flex-1" data-dl-pack="' + escapeHtml(p.packId) + '">Tải về (' + formatSize(p.sizeBytes) + ')</button>';
    }

    return '<div class="organic-pack-card tone-apricot">' +
        '<div class="organic-pack-top" style="padding-right:0;">' +
          '<img class="organic-pack-cover" style="width:64px;height:64px;" src="' + p.coverSrc + '" alt="' + escapeHtml(p.name) + '">' +
          '<div class="pack-info">' +
            '<div class="organic-pack-name" style="font-size:18px;">' + escapeHtml(p.name) + '</div>' +
            '<div class="organic-pack-meta">Tác giả: ' + escapeHtml(p.author) + '</div>' +
            '<div class="organic-pack-meta">' + p.stickerCount + ' sticker | ' + formatSize(p.sizeBytes) + ' | ' + escapeHtml(p.license) + '</div>' +
          '</div>' +
        '</div>' +
        '<div style="font-size:12px;color:var(--appTextPrimary);">' + escapeHtml(p.description) + '</div>' +
        '<div class="row-gap">' + dlBtn +
          '<button type="button" class="btn btn-outline" data-open-share="' + escapeHtml(p.packId) + '">' + ICONS.share + '</button>' +
        '</div>' +
        (p.status === "downloading" ? '<div class="progress-track"><div class="progress-fill" style="width:' + p.progress + '%"></div></div>' : '') +
      '</div>' +
      '<div class="card">' +
        '<div class="card-title">Xem trước sticker (' + p.allStickers.length + ')</div>' +
        '<div class="sticker-grid-4">' + grid + '</div>' +
      '</div>';
  }

  function renderMyPacksHtml() {
    const visibleCount = state.myPacks.filter(function(x) { return x.isVisibleOnIme; }).length;
    const summaryCard =
      '<div class="mypacks-summary">' +
        '<div>' +
          '<div class="mypacks-stat-num">' + state.myPacks.length + ' bộ</div>' +
          '<div class="mypacks-stat-lbl">' + visibleCount + ' bộ đang hiện trên IME</div>' +
        '</div>' +
        '<button type="button" class="organic-cta-espresso" id="mypacks-open-studio-btn">+ Tạo sticker</button>' +
      '</div>';

    const createCard =
      '<div class="card">' +
        '<div class="row-between"><span class="card-title">Tạo bộ cá nhân mới</span><span class="card-sub">' + state.newPackNameInput.length + '/' + MAX_PACK_NAME + '</span></div>' +
        '<div class="row-gap">' +
          '<input type="text" class="field-input flex-1" id="new-pack-name" maxlength="60" placeholder="Tên bộ sticker (tối đa 40 ký tự)" value="' + escapeHtml(state.newPackNameInput) + '">' +
          '<button type="button" class="btn btn-primary" id="create-pack-btn">Tạo bộ</button>' +
        '</div>' +
        (state.newPackError ? '<div class="banner banner-error">' + ICONS.warn + '<span>' + escapeHtml(state.newPackError) + '</span></div>' : '') +
      '</div>';

    const list = state.myPacks.map(function(p, idx) {
      const thumb = p.stickers[0] ? p.stickers[0].src : DATA.bundledPacks[0].coverSrc;
      const rankLabel = (idx + 1 < 10 ? "0" : "") + (idx + 1);
      return '<article class="leaderboard-row' + (idx === 0 ? ' selected-rank' : '') + '">' +
        '<div class="pack-head">' +
          '<span class="lb-rank">' + rankLabel + '</span>' +
          '<img class="lb-avatar av-' + (idx % 3) + '" src="' + thumb + '" alt="' + escapeHtml(p.name) + '">' +
          '<div class="pack-info">' +
            '<div class="organic-pack-name" style="font-size:14px;">' + escapeHtml(p.name) + '</div>' +
            '<div class="card-sub">' + p.stickers.length + ' sticker | ' + escapeHtml(p.isCustom ? "Bộ cá nhân" : p.author) + '</div>' +
          '</div>' +
          '<button type="button" class="switch ' + (p.isVisibleOnIme ? 'on' : '') + '" data-toggle-vis="' + escapeHtml(p.packId) + '" title="Hiện trên bàn phím IME" aria-label="Hiện trên bàn phím"></button>' +
        '</div>' +
        '<div class="row-between">' +
          '<div class="row-gap">' +
            '<button type="button" class="btn btn-outline btn-sm" data-move-pack="' + idx + ':-1" ' + (idx === 0 ? 'disabled' : '') + '>' + ICONS.up + '</button>' +
            '<button type="button" class="btn btn-outline btn-sm" data-move-pack="' + idx + ':1" ' + (idx === state.myPacks.length - 1 ? 'disabled' : '') + '>' + ICONS.down + '</button>' +
            '<button type="button" class="btn btn-outline btn-sm" data-open-share="' + escapeHtml(p.packId) + '">' + ICONS.share + '<span>Chia sẻ</span></button>' +
          '</div>' +
          '<button type="button" class="btn btn-tonal btn-sm" data-edit-pack="' + escapeHtml(p.packId) + '">Chỉnh sửa</button>' +
        '</div>' +
      '</article>';
    }).join("");

    return summaryCard + createCard + list;
  }

  function renderPackEditorHtml(p) {
    if (!p) return '<div class="empty-box">Không tìm thấy bộ sticker.</div>';
    const otherPacks = state.myPacks.filter(function(x) { return x.packId !== p.packId; });

    const stickersHtml = p.stickers.length === 0
      ? '<div class="empty-box">Bộ này chưa có sticker nào. Mở Sticker Studio để tạo thêm.</div>'
      : p.stickers.map(function(s) {
          const moveOptions = otherPacks.map(function(op) {
            return '<option value="' + escapeHtml(op.packId) + '">' + escapeHtml(op.name) + '</option>';
          }).join("");
          return '<div class="editor-sticker-row">' +
            '<img src="' + s.src + '" alt="' + escapeHtml(s.label) + '">' +
            '<div class="editor-sticker-body">' +
              '<div class="row-between"><strong style="font-size:12px;">' + escapeHtml(s.label) + '</strong>' +
              '<button type="button" class="btn btn-danger btn-sm" data-del-sticker="' + escapeHtml(s.id) + '">' + ICONS.trash + '</button></div>' +
              '<input type="text" class="field-input" style="padding:6px 10px;font-size:11px;" data-edit-tags="' + escapeHtml(s.id) + '" value="' + escapeHtml(s.tags.join(", ")) + '" placeholder="Nhãn tìm kiếm">' +
              (otherPacks.length ? (
                '<div class="row-gap">' +
                  '<select class="field-input flex-1" style="padding:5px 8px;font-size:11px;" data-move-target="' + escapeHtml(s.id) + '">' + moveOptions + '</select>' +
                  '<button type="button" class="btn btn-outline btn-sm" data-move-sticker="' + escapeHtml(s.id) + '">Chuyển bộ</button>' +
                '</div>'
              ) : '') +
            '</div>' +
          '</div>';
        }).join("");

    return '<div class="card">' +
        '<div class="row-between"><span class="card-title">Đổi tên bộ</span><span class="card-sub" id="rename-count">' + p.name.length + '/' + MAX_PACK_NAME + '</span></div>' +
        '<div class="row-gap">' +
          '<input type="text" class="field-input flex-1" id="rename-pack-input" maxlength="60" value="' + escapeHtml(p.name) + '">' +
          '<button type="button" class="btn btn-primary" id="rename-pack-btn">Lưu tên</button>' +
        '</div>' +
        (state.renameError ? '<div class="banner banner-error">' + ICONS.warn + '<span>' + escapeHtml(state.renameError) + '</span></div>' : '') +
      '</div>' +
      '<div class="card">' +
        '<div class="row-between"><span class="card-title">Danh sách sticker (' + p.stickers.length + ')</span>' +
        '<button type="button" class="btn btn-outline btn-sm" data-open-share="' + escapeHtml(p.packId) + '">' + ICONS.share + '<span>Chia sẻ</span></button></div>' +
        stickersHtml +
      '</div>';
  }

  function renderShareSheetHtml(packId) {
    const p = state.myPacks.find(function(x) { return x.packId === packId; }) ||
              state.catalogEntries.find(function(x) { return x.packId === packId; });
    const name = p ? p.name : packId;
    return '<div class="sheet-backdrop" id="share-backdrop">' +
      '<div class="sheet-box">' +
        '<div class="row-between"><div class="card-title">Chia sẻ: ' + escapeHtml(name) + '</div>' +
        '<button type="button" class="icon-btn" id="close-share-sheet">' + ICONS.close + '</button></div>' +
        '<div class="card-sub">Chọn ứng dụng đích để mô phỏng Android Share Sheet:</div>' +
        '<div class="seg-row" style="grid-template-columns:1fr 1fr 1fr;">' +
          '<button type="button" class="btn btn-primary" data-share-app="Zalo">Zalo</button>' +
          '<button type="button" class="btn btn-tonal" data-share-app="Messenger">Messenger</button>' +
          '<button type="button" class="btn btn-success" data-share-app="Telegram">Telegram</button>' +
        '</div>' +
      '</div>' +
    '</div>';
  }

  function renderOnboardingHtml() {
    const bars = [1, 2, 3].map(function(i) {
      return '<div class="step-bar' + (i <= state.onboardStep ? ' done' : '') + '"></div>';
    }).join("");

    let art = ICONS.kbd;
    let title = "Bật bàn phím phụ Kmoji";
    let body = "";
    if (state.onboardStep === 1) {
      art = ICONS.kbd;
      title = "Bật bàn phím phụ Kmoji";
      body = '<div class="card-sub">Mở Cài đặt bàn phím và bật Kmoji để dùng Sticker, Kaomoji và Clipboard.</div>' +
        '<button type="button" class="btn ' + (state.imeEnabled ? 'btn-success' : 'btn-primary') + ' btn-block" id="onboard-enable-btn">' +
          (state.imeEnabled ? ICONS.check + ' Đã bật bàn phím Kmoji' : 'Mở cài đặt bàn phím') +
        '</button>';
    } else if (state.onboardStep === 2) {
      art = ICONS.setup;
      title = "Chọn Kmoji làm mặc định";
      body = '<div class="card-sub">Chọn Kmoji trong hộp thoại chuyển bàn phím rồi gõ thử tiếng Việt bên dưới.</div>' +
        '<button type="button" class="btn ' + (state.defaultPicked ? 'btn-success' : 'btn-primary') + ' btn-block" id="onboard-default-btn">' +
          (state.defaultPicked ? ICONS.check + ' Đã chọn mặc định' : 'Chọn bàn phím mặc định') +
        '</button>' +
        '<input type="text" class="field-input" id="onboard-test-input" placeholder="Gõ thử hoặc dán sticker tại đây..." value="' + escapeHtml(state.testInput) + '">';
    } else {
      art = ICONS.shield;
      title = "Checklist tối ưu Redmi / HyperOS";
      body = '<div class="card-sub">Hoàn tất 3 mục để HyperOS không tự tắt bàn phím Kmoji khi chạy nền.</div>' +
        checkItemHtml("autostart", "Tự khởi chạy (Autostart)", "Cài đặt > Ứng dụng > Kmoji > Tự khởi chạy: Bật", state.checkAutostart) +
        checkItemHtml("battery", "Tiết kiệm pin: Không hạn chế", "Thông tin ứng dụng > Tiết kiệm pin > Không hạn chế", state.checkBattery) +
        checkItemHtml("margin", "Lề ngang chống cử chỉ Back", "Đang đặt lề ngang " + state.hyperOsMarginDp + "dp (khuyến nghị 3-12dp)", state.checkEdgeMargin);
    }

    return '<div class="onboard-hero-card">' +
        '<div class="onboard-hero-band band-' + state.onboardStep + '">' +
          '<span class="organic-tag-pill">Bước ' + state.onboardStep + ' / 3</span>' +
          '<div class="onboard-art">' + art + '</div>' +
        '</div>' +
        '<div class="onboard-body">' +
          '<div class="step-bars">' + bars + '</div>' +
          '<div class="card-title" style="font-size:17px;">' + escapeHtml(title) + '</div>' +
          body +
        '</div>' +
      '</div>' +
      '<div class="row-between">' +
        '<button type="button" class="btn btn-outline" id="onboard-prev" ' + (state.onboardStep === 1 ? 'disabled' : '') + '>Quay lại</button>' +
        '<button type="button" class="btn btn-primary" id="onboard-next">' + (state.onboardStep === 3 ? 'Hoàn tất' : 'Tiếp theo') + '</button>' +
      '</div>';
  }

  function checkItemHtml(key, title, sub, done) {
    return '<div class="check-item' + (done ? ' done' : '') + '" data-check-item="' + key + '">' +
      '<span class="check-box">' + (done ? ICONS.check : '') + '</span>' +
      '<div class="flex-1"><div style="font-size:12px;font-weight:700;">' + escapeHtml(title) + '</div>' +
      '<div class="card-sub">' + escapeHtml(sub) + '</div></div>' +
    '</div>';
  }

  function renderSettingsHtml() {
    const cacheLabel = state.cacheKb === 0 ? "0 KB" : (state.cacheKb / 1024).toFixed(1) + " MB";
    const hillsSvg =
      '<svg class="hero-hills" viewBox="0 0 400 82" preserveAspectRatio="none" fill="none">' +
        '<path d="M0 58 Q90 12 200 44 T400 32 V82 H0Z" fill="#7D9E5C"/>' +
        '<path d="M0 68 Q130 34 260 60 T400 50 V82 H0Z" fill="#5D7D3E"/>' +
      '</svg>';

    return '<div class="profile-hero-wrap">' +
        '<div class="profile-sage-hero">' +
          hillsSvg +
          '<div class="profile-avatar-ring">K</div>' +
          '<div class="profile-name">Kmoji v1.0.0</div>' +
          '<div class="profile-stats">' +
            '<div class="profile-stat"><strong>' + DATA.meta.bundledStickerCount + '</strong><span>Sticker sẵn</span></div>' +
            '<div class="profile-stat"><strong>' + cacheLabel + '</strong><span>Cache GIF/PNG</span></div>' +
          '</div>' +
        '</div>' +
        '<div class="profile-sheet">' +
          '<div class="profile-row" style="flex-direction:column;align-items:stretch;">' +
            '<div class="row-gap">' +
              '<span class="profile-icon-circle">' + ICONS.palette + '</span>' +
              '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Chế độ giao diện</div><div class="card-sub">Organic Earthy Pastel / Warm Espresso AMOLED</div></div>' +
            '</div>' +
            '<div class="seg-row" style="margin-top:8px;">' +
              '<button type="button" class="seg-btn ' + (state.theme === 'light' ? 'active' : '') + '" data-set-theme="light">Sáng Pastel</button>' +
              '<button type="button" class="seg-btn ' + (state.theme === 'dark' ? 'active' : '') + '" data-set-theme="dark">Espresso AMOLED</button>' +
            '</div>' +
          '</div>' +
          '<div class="profile-row" style="flex-direction:column;align-items:stretch;">' +
            '<div class="row-gap">' +
              '<span class="profile-icon-circle">' + ICONS.sliders + '</span>' +
              '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Kích thước và lề HyperOS</div><div class="card-sub">Chiều cao ngăn IME & vùng tránh cử chỉ Back</div></div>' +
            '</div>' +
            '<div style="margin-top:8px;display:flex;flex-direction:column;gap:6px;">' +
              '<div class="row-between"><span class="card-sub">Chiều cao IME (260-340dp)</span><strong id="lbl-ime-h">' + state.imeHeightDp + 'dp</strong></div>' +
              '<input type="range" id="set-ime-height" min="260" max="340" step="10" value="' + state.imeHeightDp + '">' +
              '<div class="row-between"><span class="card-sub">Lề ngang HyperOS (0-12dp)</span><strong id="lbl-ime-m">' + state.hyperOsMarginDp + 'dp</strong></div>' +
              '<input type="range" id="set-ime-margin" min="0" max="12" step="1" value="' + state.hyperOsMarginDp + '">' +
            '</div>' +
          '</div>' +
          '<div class="profile-row">' +
            '<span class="profile-icon-circle">' + ICONS.kbd + '</span>' +
            '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Tự quay lại Gboard</div><div class="card-sub">Chuyển về bàn phím chữ sau khi gửi</div></div>' +
            '<button type="button" class="switch ' + (state.autoReturnGboard ? 'on' : '') + '" id="set-autoreturn"></button>' +
          '</div>' +
          '<div class="profile-row">' +
            '<span class="profile-icon-circle">' + ICONS.shield + '</span>' +
            '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Clipboard Monitor an toàn</div><div class="card-sub">Tự bỏ qua OTP / ô nhập mật khẩu</div></div>' +
            '<button type="button" class="switch ' + (state.clipboardEnabled ? 'on' : '') + '" id="set-clipboard"></button>' +
          '</div>' +
          '<button type="button" class="profile-row" style="width:100%;text-align:left;" id="open-qp-editor">' +
            '<span class="profile-icon-circle">' + ICONS.message + '</span>' +
            '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Mẫu câu nhanh</div><div class="card-sub">' + state.quickPhrases.length + ' mẫu đồng bộ với bàn phím IME</div></div>' +
            ICONS.chevronRight +
          '</button>' +
          '<button type="button" class="profile-row" style="width:100%;text-align:left;" id="set-open-onboarding">' +
            '<span class="profile-icon-circle">' + ICONS.setup + '</span>' +
            '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Onboarding & Redmi Checklist</div><div class="card-sub">Xem lại hướng dẫn bật bàn phím & tối ưu pin</div></div>' +
            ICONS.chevronRight +
          '</button>' +
          '<div class="profile-row">' +
            '<span class="profile-icon-circle">' + ICONS.broom + '</span>' +
            '<div class="flex-1"><div style="font-weight:700;font-size:13px;">Xóa bộ nhớ đệm</div><div class="card-sub">Hiện tại: ' + cacheLabel + '</div></div>' +
            '<button type="button" class="btn btn-outline btn-sm" id="set-clear-cache">Xóa</button>' +
          '</div>' +
          (state.cacheClearedNotice ? '<div class="banner banner-ok">' + ICONS.check + '<span>Đã xóa sạch cache GIF/PNG tạm (0 KB).</span></div>' : '') +
        '</div>' +
      '</div>';
  }

  function renderQuickPhraseEditorHtml() {
    const isEditing = Boolean(state.qpEditId);
    const items = state.quickPhrases.map(function(qp) {
      return '<div class="editor-sticker-row">' +
        '<div class="editor-sticker-body">' +
          '<div class="row-between"><strong style="font-size:12px;">' + escapeHtml(qp.label) + '</strong>' +
          '<div class="row-gap">' +
            '<button type="button" class="btn btn-outline btn-sm" data-qp-edit="' + escapeHtml(qp.id) + '">Sửa</button>' +
            '<button type="button" class="btn btn-danger btn-sm" data-qp-del="' + escapeHtml(qp.id) + '">' + ICONS.trash + '</button>' +
          '</div></div>' +
          '<div class="card-sub">' + escapeHtml(qp.content) + '</div>' +
        '</div>' +
      '</div>';
    }).join("");

    return '<div class="card">' +
        '<div class="card-title">' + (isEditing ? 'Cập nhật mẫu câu' : 'Thêm mẫu câu mới') + '</div>' +
        '<input type="text" class="field-input" id="qp-label-input" placeholder="Nhãn ngắn (vd: Cảm ơn)" value="' + escapeHtml(state.qpDraftLabel) + '">' +
        '<textarea class="field-input" id="qp-content-input" rows="2" placeholder="Nội dung chèn nhanh vào ô chat...">' + escapeHtml(state.qpDraftContent) + '</textarea>' +
        '<div class="row-gap">' +
          (isEditing ? '<button type="button" class="btn btn-outline" id="qp-cancel-edit">Hủy</button>' : '') +
          '<button type="button" class="btn btn-primary flex-1" id="qp-save-btn">' + (isEditing ? 'Lưu thay đổi' : 'Thêm mẫu câu') + '</button>' +
        '</div>' +
      '</div>' +
      '<div class="card">' +
        '<div class="card-title">Danh sách đồng bộ IME (' + state.quickPhrases.length + ')</div>' +
        (items || '<div class="empty-box">Chưa có mẫu câu nào.</div>') +
      '</div>';
  }

  function startPackDownload(packId) {
    const entry = state.catalogEntries.find(function(x) { return x.packId === packId; });
    if (!entry || entry.status === "downloading" || entry.status === "downloaded") return;
    entry.status = "downloading";
    entry.progress = 8;
    renderCurrentSurface();

    clearInterval(downloadTimers[packId]);
    downloadTimers[packId] = setInterval(function() {
      entry.progress = Math.min(100, entry.progress + 23);
      if (entry.progress >= 100) {
        clearInterval(downloadTimers[packId]);
        entry.status = "downloaded";
        const exists = state.myPacks.some(function(mp) { return mp.packId === entry.packId; });
        if (!exists) {
          state.myPacks.push({
            packId: entry.packId,
            name: entry.name,
            author: entry.author,
            license: entry.license,
            category: entry.category,
            description: entry.description,
            isBundled: false,
            isCustom: false,
            isVisibleOnIme: true,
            stickers: entry.allStickers.map(function(s) {
              return { id: s.id, label: s.label, tags: s.tags.slice(), isFavorite: false, src: s.src };
            })
          });
        }
        showToast("Đã tải xong: " + entry.name);
      }
      if (state.surface === "companion" && state.compTab === "catalog") {
        renderCurrentSurface();
      }
    }, 180);
  }

  function bindCompanionEvents(root) {
    const backBtn = root.querySelector("#comp-back-btn");
    if (backBtn) backBtn.addEventListener("click", function() {
      state.detailPackId = null;
      state.editingPackId = null;
      state.showQuickPhraseEditor = false;
      state.renameError = "";
      renderCurrentSurface();
    });

    const openStudioBtn = root.querySelector("#comp-open-studio");
    if (openStudioBtn) openStudioBtn.addEventListener("click", function() {
      setSurface("studio");
    });
    const myPacksStudioBtn = root.querySelector("#mypacks-open-studio-btn");
    if (myPacksStudioBtn) myPacksStudioBtn.addEventListener("click", function() {
      setSurface("studio");
    });
    const hubScStudio = root.querySelector("#hub-sc-studio");
    if (hubScStudio) hubScStudio.addEventListener("click", function() {
      setSurface("studio");
    });
    const hubScKaomoji = root.querySelector("#hub-sc-kaomoji");
    if (hubScKaomoji) hubScKaomoji.addEventListener("click", function() {
      state.imeTab = "kaomoji";
      setSurface("ime");
    });
    const hubScPhrases = root.querySelector("#hub-sc-phrases");
    if (hubScPhrases) hubScPhrases.addEventListener("click", function() {
      state.imeTab = "phrases";
      setSurface("ime");
    });
    const hubSeeAllIme = root.querySelector("#hub-see-all-ime");
    if (hubSeeAllIme) hubSeeAllIme.addEventListener("click", function() {
      state.imeTab = "sticker";
      setSurface("ime");
    });
    root.querySelectorAll("[data-hub-sticker]").forEach(function(tile) {
      tile.addEventListener("click", function() {
        showToast("Đã chọn \"" + tile.getAttribute("data-hub-sticker") + "\" — mở IME để gửi");
      });
    });

    root.querySelectorAll("[data-comp-tab]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.compTab = btn.getAttribute("data-comp-tab");
        state.detailPackId = null;
        state.editingPackId = null;
        state.showQuickPhraseEditor = false;
        renderCurrentSurface();
      });
    });

    // Catalog events
    const searchEl = root.querySelector("#catalog-search");
    if (searchEl) searchEl.addEventListener("input", function() {
      const pos = searchEl.selectionStart;
      state.catalogSearch = searchEl.value;
      renderCurrentSurface();
      const next = document.getElementById("catalog-search");
      if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch (e) {} }
    });
    const clearSearch = root.querySelector("#catalog-clear-search");
    if (clearSearch) clearSearch.addEventListener("click", function() {
      state.catalogSearch = "";
      renderCurrentSurface();
    });
    const offlineToggle = root.querySelector("#catalog-offline-toggle");
    if (offlineToggle) offlineToggle.addEventListener("click", function() {
      state.catalogOffline = !state.catalogOffline;
      renderCurrentSurface();
    });
    const retryBtn = root.querySelector("#catalog-retry-btn");
    if (retryBtn) retryBtn.addEventListener("click", function() {
      state.catalogOffline = false;
      showToast("Đã kết nối lại kho sticker.");
      renderCurrentSurface();
    });
    const resetBtn = root.querySelector("#catalog-reset-btn");
    if (resetBtn) resetBtn.addEventListener("click", function() {
      state.catalogCategory = "all";
      state.catalogSearch = "";
      renderCurrentSurface();
    });
    root.querySelectorAll("[data-cat]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.catalogCategory = btn.getAttribute("data-cat");
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-dl-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        startPackDownload(btn.getAttribute("data-dl-pack"));
      });
    });
    root.querySelectorAll("[data-remove-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const pid = btn.getAttribute("data-remove-pack");
        const entry = state.catalogEntries.find(function(x) { return x.packId === pid; });
        if (entry) { entry.status = "not_downloaded"; entry.progress = 0; }
        state.myPacks = state.myPacks.filter(function(mp) { return mp.packId !== pid; });
        showToast("Đã gỡ bộ sticker khỏi thiết bị.");
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-open-detail]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.detailPackId = btn.getAttribute("data-open-detail");
        renderCurrentSurface();
      });
    });

    // My Packs events
    const newPackInput = root.querySelector("#new-pack-name");
    if (newPackInput) newPackInput.addEventListener("input", function() {
      state.newPackNameInput = newPackInput.value;
      const counter = newPackInput.closest(".card").querySelector(".card-sub");
      if (counter) counter.textContent = newPackInput.value.length + "/" + MAX_PACK_NAME;
    });
    const createPackBtn = root.querySelector("#create-pack-btn");
    if (createPackBtn) createPackBtn.addEventListener("click", function() {
      const trimmed = state.newPackNameInput.trim();
      if (!trimmed) {
        state.newPackError = "Tên bộ sticker không được để trống.";
        renderCurrentSurface();
        return;
      }
      if (trimmed.length > MAX_PACK_NAME) {
        state.newPackError = "Tên bộ tối đa " + MAX_PACK_NAME + " ký tự (hiện " + trimmed.length + ").";
        renderCurrentSurface();
        return;
      }
      const id = "custom_" + Date.now();
      state.myPacks.unshift({
        packId: id,
        name: trimmed,
        author: "Người dùng",
        license: "User Content",
        category: "vn_meme",
        description: "Bộ sticker cá nhân.",
        isBundled: false,
        isCustom: true,
        isVisibleOnIme: true,
        stickers: []
      });
      state.newPackNameInput = "";
      state.newPackError = "";
      showToast("Đã tạo bộ: " + trimmed);
      renderCurrentSurface();
    });
    root.querySelectorAll("[data-toggle-vis]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const pid = btn.getAttribute("data-toggle-vis");
        const p = state.myPacks.find(function(x) { return x.packId === pid; });
        if (p) {
          p.isVisibleOnIme = !p.isVisibleOnIme;
          showToast((p.isVisibleOnIme ? "Hiện" : "Ẩn") + " \"" + p.name + "\" trên IME");
          renderCurrentSurface();
        }
      });
    });
    root.querySelectorAll("[data-move-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const parts = btn.getAttribute("data-move-pack").split(":");
        const idx = parseInt(parts[0], 10);
        const delta = parseInt(parts[1], 10);
        const target = idx + delta;
        if (target < 0 || target >= state.myPacks.length) return;
        const item = state.myPacks.splice(idx, 1)[0];
        state.myPacks.splice(target, 0, item);
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-edit-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.editingPackId = btn.getAttribute("data-edit-pack");
        state.renameError = "";
        renderCurrentSurface();
      });
    });

    // Pack Editor events
    const renameInput = root.querySelector("#rename-pack-input");
    if (renameInput) renameInput.addEventListener("input", function() {
      const cnt = document.getElementById("rename-count");
      if (cnt) cnt.textContent = renameInput.value.length + "/" + MAX_PACK_NAME;
    });
    const renameBtn = root.querySelector("#rename-pack-btn");
    if (renameBtn) renameBtn.addEventListener("click", function() {
      const val = (document.getElementById("rename-pack-input").value || "").trim();
      if (!val) { state.renameError = "Tên bộ không được để trống."; renderCurrentSurface(); return; }
      if (val.length > MAX_PACK_NAME) { state.renameError = "Tên bộ tối đa " + MAX_PACK_NAME + " ký tự."; renderCurrentSurface(); return; }
      const p = state.myPacks.find(function(x) { return x.packId === state.editingPackId; });
      if (p) p.name = val;
      state.renameError = "";
      showToast("Đã đổi tên thành: " + val);
      renderCurrentSurface();
    });
    root.querySelectorAll("[data-edit-tags]").forEach(function(input) {
      input.addEventListener("change", function() {
        const sid = input.getAttribute("data-edit-tags");
        const p = state.myPacks.find(function(x) { return x.packId === state.editingPackId; });
        const s = p ? p.stickers.find(function(item) { return item.id === sid; }) : null;
        if (s) {
          s.tags = input.value.split(",").map(function(t) { return t.trim(); }).filter(Boolean);
          showToast("Đã cập nhật nhãn tìm kiếm.");
        }
      });
    });
    root.querySelectorAll("[data-del-sticker]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const sid = btn.getAttribute("data-del-sticker");
        const p = state.myPacks.find(function(x) { return x.packId === state.editingPackId; });
        if (p) {
          p.stickers = p.stickers.filter(function(item) { return item.id !== sid; });
          showToast("Đã xóa sticker khỏi bộ.");
          renderCurrentSurface();
        }
      });
    });
    root.querySelectorAll("[data-move-sticker]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const sid = btn.getAttribute("data-move-sticker");
        const sel = root.querySelector('[data-move-target="' + sid + '"]');
        const targetId = sel ? sel.value : null;
        const srcPack = state.myPacks.find(function(x) { return x.packId === state.editingPackId; });
        const dstPack = state.myPacks.find(function(x) { return x.packId === targetId; });
        if (!srcPack || !dstPack) return;
        const idx = srcPack.stickers.findIndex(function(item) { return item.id === sid; });
        if (idx === -1) return;
        const moved = srcPack.stickers.splice(idx, 1)[0];
        dstPack.stickers.push(moved);
        showToast("Đã chuyển sang \"" + dstPack.name + "\"");
        renderCurrentSurface();
      });
    });

    // Share sheet
    root.querySelectorAll("[data-open-share]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.shareSheetPackId = btn.getAttribute("data-open-share");
        renderCurrentSurface();
      });
    });
    const closeShare = root.querySelector("#close-share-sheet");
    if (closeShare) closeShare.addEventListener("click", function() {
      state.shareSheetPackId = null;
      renderCurrentSurface();
    });
    const shareBackdrop = root.querySelector("#share-backdrop");
    if (shareBackdrop) shareBackdrop.addEventListener("click", function(e) {
      if (e.target === shareBackdrop) { state.shareSheetPackId = null; renderCurrentSurface(); }
    });
    root.querySelectorAll("[data-share-app]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const app = btn.getAttribute("data-share-app");
        state.shareSheetPackId = null;
        showToast("Đã mở mô phỏng chia sẻ trực tiếp sang " + app);
        renderCurrentSurface();
      });
    });

    // Onboarding
    const enBtn = root.querySelector("#onboard-enable-btn");
    if (enBtn) enBtn.addEventListener("click", function() {
      state.imeEnabled = !state.imeEnabled;
      renderCurrentSurface();
    });
    const defBtn = root.querySelector("#onboard-default-btn");
    if (defBtn) defBtn.addEventListener("click", function() {
      state.defaultPicked = !state.defaultPicked;
      renderCurrentSurface();
    });
    const testInput = root.querySelector("#onboard-test-input");
    if (testInput) testInput.addEventListener("input", function() {
      state.testInput = testInput.value;
    });
    root.querySelectorAll("[data-check-item]").forEach(function(el) {
      el.addEventListener("click", function() {
        const k = el.getAttribute("data-check-item");
        if (k === "autostart") state.checkAutostart = !state.checkAutostart;
        if (k === "battery") state.checkBattery = !state.checkBattery;
        if (k === "margin") state.checkEdgeMargin = !state.checkEdgeMargin;
        renderCurrentSurface();
      });
    });
    const obPrev = root.querySelector("#onboard-prev");
    if (obPrev) obPrev.addEventListener("click", function() {
      state.onboardStep = Math.max(1, state.onboardStep - 1);
      renderCurrentSurface();
    });
    const obNext = root.querySelector("#onboard-next");
    if (obNext) obNext.addEventListener("click", function() {
      if (state.onboardStep < 3) {
        state.onboardStep += 1;
        renderCurrentSurface();
      } else {
        showToast("Hoàn tất thiết lập! Chuyển sang bàn phím IME.");
        setSurface("ime");
      }
    });

    // Settings
    root.querySelectorAll("[data-set-theme]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.theme = btn.getAttribute("data-set-theme");
        updateSidebarChrome();
        renderCurrentSurface();
      });
    });
    const hSlider = root.querySelector("#set-ime-height");
    if (hSlider) hSlider.addEventListener("input", function() {
      state.imeHeightDp = parseInt(hSlider.value, 10);
      document.getElementById("lbl-ime-h").textContent = state.imeHeightDp + "dp";
      updateSidebarChrome();
    });
    const mSlider = root.querySelector("#set-ime-margin");
    if (mSlider) mSlider.addEventListener("input", function() {
      state.hyperOsMarginDp = parseInt(mSlider.value, 10);
      document.getElementById("lbl-ime-m").textContent = state.hyperOsMarginDp + "dp";
      updateSidebarChrome();
    });
    const arToggle = root.querySelector("#set-autoreturn");
    if (arToggle) arToggle.addEventListener("click", function() {
      state.autoReturnGboard = !state.autoReturnGboard;
      renderCurrentSurface();
    });
    const cbToggle = root.querySelector("#set-clipboard");
    if (cbToggle) cbToggle.addEventListener("click", function() {
      state.clipboardEnabled = !state.clipboardEnabled;
      renderCurrentSurface();
    });
    const clearCacheBtn = root.querySelector("#set-clear-cache");
    if (clearCacheBtn) clearCacheBtn.addEventListener("click", function() {
      state.cacheKb = 0;
      state.cacheClearedNotice = true;
      showToast("Đã dọn sạch cache GIF/PNG (0 KB).");
      renderCurrentSurface();
    });
    const openObBtn = root.querySelector("#set-open-onboarding");
    if (openObBtn) openObBtn.addEventListener("click", function() {
      state.compTab = "onboarding";
      state.onboardStep = 1;
      renderCurrentSurface();
    });
    const openQpBtn = root.querySelector("#open-qp-editor");
    if (openQpBtn) openQpBtn.addEventListener("click", function() {
      state.showQuickPhraseEditor = true;
      renderCurrentSurface();
    });

    // Quick Phrase CRUD
    const qpLabel = root.querySelector("#qp-label-input");
    if (qpLabel) qpLabel.addEventListener("input", function() { state.qpDraftLabel = qpLabel.value; });
    const qpContent = root.querySelector("#qp-content-input");
    if (qpContent) qpContent.addEventListener("input", function() { state.qpDraftContent = qpContent.value; });
    const qpCancel = root.querySelector("#qp-cancel-edit");
    if (qpCancel) qpCancel.addEventListener("click", function() {
      state.qpEditId = null; state.qpDraftLabel = ""; state.qpDraftContent = "";
      renderCurrentSurface();
    });
    const qpSave = root.querySelector("#qp-save-btn");
    if (qpSave) qpSave.addEventListener("click", function() {
      const label = state.qpDraftLabel.trim();
      const content = state.qpDraftContent.trim();
      if (!label || !content) { showToast("Vui lòng nhập đầy đủ nhãn và nội dung."); return; }
      if (state.qpEditId) {
        const item = state.quickPhrases.find(function(x) { return x.id === state.qpEditId; });
        if (item) { item.label = label; item.content = content; }
        state.qpEditId = null;
        showToast("Đã cập nhật mẫu câu.");
      } else {
        state.quickPhrases.push({ id: "qp_" + Date.now(), label: label, content: content });
        showToast("Đã thêm mẫu câu mới.");
      }
      state.qpDraftLabel = ""; state.qpDraftContent = "";
      renderCurrentSurface();
    });
    root.querySelectorAll("[data-qp-edit]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const id = btn.getAttribute("data-qp-edit");
        const item = state.quickPhrases.find(function(x) { return x.id === id; });
        if (item) {
          state.qpEditId = item.id; state.qpDraftLabel = item.label; state.qpDraftContent = item.content;
          renderCurrentSurface();
        }
      });
    });
    root.querySelectorAll("[data-qp-del]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const id = btn.getAttribute("data-qp-del");
        state.quickPhrases = state.quickPhrases.filter(function(x) { return x.id !== id; });
        if (state.qpEditId === id) { state.qpEditId = null; state.qpDraftLabel = ""; state.qpDraftContent = ""; }
        showToast("Đã xóa mẫu câu.");
        renderCurrentSurface();
      });
    });
  }

  // ===== SURFACE 2: STICKER STUDIO 5 BƯỚC =====
  const STUDIO_SIZE = 320;
  let studioOrigCanvas = document.createElement("canvas");
  studioOrigCanvas.width = STUDIO_SIZE; studioOrigCanvas.height = STUDIO_SIZE;
  let studioMaskCanvas = document.createElement("canvas");
  studioMaskCanvas.width = STUDIO_SIZE; studioMaskCanvas.height = STUDIO_SIZE;
  let studioCutCanvas = document.createElement("canvas");
  studioCutCanvas.width = STUDIO_SIZE; studioCutCanvas.height = STUDIO_SIZE;
  let studioOutlineCanvas = document.createElement("canvas");
  studioOutlineCanvas.width = STUDIO_SIZE; studioOutlineCanvas.height = STUDIO_SIZE;

  let studioUndoStack = [];
  let studioRedoStack = [];
  let studioImageLoaded = false;
  let studioDrawing = false;

  function loadStudioImage(src, label) {
    state.studioSourceSrc = src;
    state.studioSourceLabel = label || "Ảnh tùy chỉnh";
    const img = new Image();
    img.onload = function() {
      const octx = studioOrigCanvas.getContext("2d");
      octx.clearRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);
      const pad = 28;
      const maxDim = STUDIO_SIZE - pad * 2;
      const scale = Math.min(maxDim / img.width, maxDim / img.height);
      const w = img.width * scale;
      const h = img.height * scale;
      octx.drawImage(img, (STUDIO_SIZE - w) / 2, (STUDIO_SIZE - h) / 2, w, h);

      resetStudioMask();
      studioImageLoaded = true;
      renderStudioCanvas();
    };
    img.src = src;
  }

  function resetStudioMask() {
    const mctx = studioMaskCanvas.getContext("2d");
    mctx.clearRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);
    mctx.drawImage(studioOrigCanvas, 0, 0);

    // Light AI segment heuristic if enabled for opaque photos (removes near-corner bg)
    if (state.studioAiSegment) {
      const imgData = mctx.getImageData(0, 0, STUDIO_SIZE, STUDIO_SIZE);
      const d = imgData.data;
      const cornerAlpha = d[3];
      if (cornerAlpha > 200) {
        const bgR = d[0], bgG = d[1], bgB = d[2];
        for (let i = 0; i < d.length; i += 4) {
          const dr = d[i] - bgR, dg = d[i + 1] - bgG, db = d[i + 2] - bgB;
          if (Math.sqrt(dr * dr + dg * dg + db * db) < 42) {
            d[i + 3] = 0;
          }
        }
        mctx.putImageData(imgData, 0, 0);
      }
    }
    if (state.studioManualCut) {
      mctx.save();
      mctx.globalCompositeOperation = "destination-in";
      mctx.beginPath();
      mctx.ellipse(STUDIO_SIZE / 2, STUDIO_SIZE / 2, STUDIO_SIZE * 0.41, STUDIO_SIZE * 0.41, 0, 0, Math.PI * 2);
      mctx.fill();
      mctx.restore();
    }

    studioUndoStack = [];
    studioRedoStack = [];
    state.studioUndoCount = 0;
    state.studioRedoCount = 0;
  }

  function pushStudioSnapshot() {
    const mctx = studioMaskCanvas.getContext("2d");
    studioUndoStack.push(mctx.getImageData(0, 0, STUDIO_SIZE, STUDIO_SIZE));
    if (studioUndoStack.length > MAX_UNDO_STEPS) studioUndoStack.shift();
    studioRedoStack = [];
    state.studioUndoCount = studioUndoStack.length;
    state.studioRedoCount = 0;
    updateStudioHistoryButtons();
  }

  function updateStudioHistoryButtons() {
    const u = document.getElementById("st-undo");
    const r = document.getElementById("st-redo");
    const b = document.getElementById("st-hist-badge");
    if (u) u.disabled = studioUndoStack.length === 0;
    if (r) r.disabled = studioRedoStack.length === 0;
    if (b) b.textContent = "Undo " + studioUndoStack.length + "/" + MAX_UNDO_STEPS + " | Redo " + studioRedoStack.length;
  }

  function renderStudioCanvas() {
    const canvas = document.getElementById("studio-canvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    ctx.clearRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);

    // Compose outline via radial stamp onto offscreen canvas
    const outlineW = state.studioOutlineWidth;
    const borderColor = DATA.borderColors[state.studioBorderColorIdx].hex;

    if (outlineW > 0) {
      const cctx = studioCutCanvas.getContext("2d");
      cctx.clearRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);
      cctx.drawImage(studioMaskCanvas, 0, 0);
      cctx.globalCompositeOperation = "source-in";
      cctx.fillStyle = borderColor;
      cctx.fillRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);
      cctx.globalCompositeOperation = "source-over";

      const octx = studioOutlineCanvas.getContext("2d");
      octx.clearRect(0, 0, STUDIO_SIZE, STUDIO_SIZE);
      const r = outlineW * 0.72;
      const steps = 16;
      for (let i = 0; i < steps; i++) {
        const ang = (Math.PI * 2 * i) / steps;
        octx.drawImage(studioCutCanvas, Math.cos(ang) * r, Math.sin(ang) * r);
      }
      ctx.drawImage(studioOutlineCanvas, 0, 0);
    }

    ctx.drawImage(studioMaskCanvas, 0, 0);

    // Text layers
    state.studioTextLayers.forEach(function(layer, idx) {
      if (!layer.text) return;
      const fontObj = DATA.studioFonts.find(function(f) { return f.id === layer.fontId; }) || DATA.studioFonts[0];
      const colorHex = DATA.borderColors[layer.colorIdx] ? DATA.borderColors[layer.colorIdx].hex : "#FFFFFF";
      const y = layer.pos === "top" ? 42 : (layer.pos === "center" ? STUDIO_SIZE / 2 : STUDIO_SIZE - 26 - (idx * 0));
      ctx.save();
      ctx.font = fontObj.weight + " 28px " + fontObj.css;
      ctx.textAlign = "center";
      ctx.textBaseline = "middle";
      ctx.lineJoin = "round";
      if (layer.stroke) {
        ctx.lineWidth = 6;
        ctx.strokeStyle = colorHex === "#111317" ? "#FFFFFF" : "#111317";
        ctx.strokeText(layer.text, STUDIO_SIZE / 2, y);
      }
      ctx.fillStyle = colorHex;
      ctx.fillText(layer.text, STUDIO_SIZE / 2, y);
      ctx.restore();
    });
  }

  function applyStudioBrush(clientX, clientY) {
    const canvas = document.getElementById("studio-canvas");
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const x = ((clientX - rect.left) / rect.width) * STUDIO_SIZE;
    const y = ((clientY - rect.top) / rect.height) * STUDIO_SIZE;
    const radius = state.studioBrushSize / 2;

    const mctx = studioMaskCanvas.getContext("2d");
    mctx.save();
    mctx.beginPath();
    mctx.arc(x, y, radius, 0, Math.PI * 2);
    mctx.clip();
    if (state.studioBrushMode === "erase") {
      mctx.clearRect(x - radius - 2, y - radius - 2, radius * 2 + 4, radius * 2 + 4);
    } else {
      mctx.drawImage(studioOrigCanvas, 0, 0);
    }
    mctx.restore();
    renderStudioCanvas();
  }

  function renderStudio(root) {
    const stepLabels = ["Chọn ảnh", "Tách nền", "Cọ", "Viền & Chữ", "Lưu"];
    const stepperHtml = stepLabels.map(function(lbl, i) {
      const s = i + 1;
      const cls = s === state.studioStep ? " active" : (s < state.studioStep ? " done" : "");
      return '<button type="button" class="studio-step-btn' + cls + '" data-st-step="' + s + '">' + s + '. ' + lbl + '</button>';
    }).join("");

    const bgCls = state.studioBackdrop === "dark" ? " bg-dark" : (state.studioBackdrop === "light" ? " bg-light" : "");

    let panelHtml = "";
    if (state.studioStep === 1) {
      const activePack = DATA.bundledPacks.find(function(p) { return p.packId === state.studioSourcePackTab; }) || DATA.bundledPacks[0];
      const tabs = DATA.bundledPacks.map(function(p) {
        return '<button type="button" class="chip' + (p.packId === activePack.packId ? ' active' : '') + '" data-st-pack="' + p.packId + '">' + escapeHtml(p.name) + '</button>';
      }).join("");
      const grid = activePack.stickers.map(function(s) {
        return '<button type="button" class="sticker-cell" data-st-pick="' + escapeHtml(s.id) + '" title="' + escapeHtml(s.label) + '"><img src="' + s.src + '" alt="' + escapeHtml(s.label) + '"></button>';
      }).join("");
      panelHtml = '<div class="card">' +
          '<div class="row-between"><span class="card-title">Tải ảnh từ thiết bị</span>' +
          '<label class="btn btn-primary btn-sm" style="cursor:pointer;">' + ICONS.upload + '<span>Chọn file ảnh</span>' +
          '<input type="file" id="st-upload-input" accept="image/*" style="display:none;"></label></div>' +
          '<div class="card-sub">Hoặc chọn sticker mẫu bên dưới để chỉnh sửa:</div>' +
          '<div class="chip-row">' + tabs + '</div>' +
          '<div class="sticker-grid-4">' + grid + '</div>' +
        '</div>';
    } else if (state.studioStep === 2) {
      panelHtml = '<div class="card">' +
          '<div class="card-title">Tách nền thông minh</div>' +
          '<div class="row-between">' +
            '<div class="flex-1"><div style="font-weight:600;font-size:13px;">AI Segment tự động</div><div class="card-sub">Phát hiện chủ thể và loại bỏ màu nền góc ảnh</div></div>' +
            '<button type="button" class="switch ' + (state.studioAiSegment ? 'on' : '') + '" id="st-ai-toggle"></button>' +
          '</div>' +
          '<div class="row-between">' +
            '<div class="flex-1"><div style="font-weight:600;font-size:13px;">Cắt thủ công (Fallback)</div><div class="card-sub">Áp dụng mặt nạ bo tròn khi ảnh nền phức tạp</div></div>' +
            '<button type="button" class="switch ' + (state.studioManualCut ? 'on' : '') + '" id="st-manual-toggle"></button>' +
          '</div>' +
          '<button type="button" class="btn btn-outline btn-sm" id="st-reprocess">Chạy lại tách nền</button>' +
        '</div>';
    } else if (state.studioStep === 3) {
      panelHtml = '<div class="card">' +
          '<div class="row-between"><span class="card-title">Cọ mặt nạ (Canvas)</span><span class="tag-pill" id="st-hist-badge">Undo ' + studioUndoStack.length + '/' + MAX_UNDO_STEPS + ' | Redo ' + studioRedoStack.length + '</span></div>' +
          '<div class="seg-row">' +
            '<button type="button" class="seg-btn ' + (state.studioBrushMode === 'erase' ? 'active' : '') + '" data-st-brush="erase">Tẩy (Erase)</button>' +
            '<button type="button" class="seg-btn ' + (state.studioBrushMode === 'restore' ? 'active' : '') + '" data-st-brush="restore">Khôi phục (Restore)</button>' +
          '</div>' +
          '<div class="row-between"><span class="card-sub">Kích thước cọ (12-80px)</span><strong id="st-brush-val">' + state.studioBrushSize + 'px</strong></div>' +
          '<input type="range" id="st-brush-size" min="12" max="80" step="2" value="' + state.studioBrushSize + '">' +
          '<div class="seg-row" style="grid-template-columns:1fr 1fr 1fr;">' +
            '<button type="button" class="btn btn-outline btn-sm" id="st-undo" ' + (studioUndoStack.length === 0 ? 'disabled' : '') + '>' + ICONS.undo + ' Undo</button>' +
            '<button type="button" class="btn btn-outline btn-sm" id="st-redo" ' + (studioRedoStack.length === 0 ? 'disabled' : '') + '>' + ICONS.redo + ' Redo</button>' +
            '<button type="button" class="btn btn-outline btn-sm" id="st-reset-mask">Đặt lại</button>' +
          '</div>' +
          '<div class="card-sub">Chạm hoặc kéo trực tiếp trên khung ảnh phía trên để tẩy / khôi phục.</div>' +
        '</div>';
    } else if (state.studioStep === 4) {
      const borderSwatches = DATA.borderColors.map(function(c, idx) {
        return '<button type="button" class="swatch-btn' + (idx === state.studioBorderColorIdx ? ' active' : '') + '" style="background:' + c.hex + '" data-st-border="' + idx + '" title="' + escapeHtml(c.name) + '"></button>';
      }).join("");
      const activeLayer = state.studioTextLayers.find(function(l) { return l.id === state.studioActiveLayerId; }) || state.studioTextLayers[0];
      const layerChips = state.studioTextLayers.map(function(l, i) {
        return '<button type="button" class="chip' + (activeLayer && l.id === activeLayer.id ? ' active' : '') + '" data-st-layer="' + l.id + '">Lớp ' + (i + 1) + '</button>';
      }).join("");
      const fontBtns = DATA.studioFonts.map(function(f) {
        return '<button type="button" class="chip' + (activeLayer && activeLayer.fontId === f.id ? ' active' : '') + '" style="font-family:' + escapeHtml(f.css) + ';font-weight:' + f.weight + '" data-st-font="' + f.id + '">' + escapeHtml(f.label) + '</button>';
      }).join("");
      const textSwatches = DATA.borderColors.map(function(c, idx) {
        return '<button type="button" class="swatch-btn' + (activeLayer && idx === activeLayer.colorIdx ? ' active' : '') + '" style="width:24px;height:24px;background:' + c.hex + '" data-st-tcolor="' + idx + '" title="' + escapeHtml(c.name) + '"></button>';
      }).join("");

      panelHtml = '<div class="card">' +
          '<div class="row-between"><span class="card-title">Độ dày viền (0-24px)</span><strong id="st-out-val">' + state.studioOutlineWidth + 'px</strong></div>' +
          '<input type="range" id="st-outline-width" min="0" max="24" step="1" value="' + state.studioOutlineWidth + '">' +
          '<div class="card-sub">Màu viền sticker (8 màu Color.kt):</div>' +
          '<div class="color-palette-row">' + borderSwatches + '</div>' +
        '</div>' +
        '<div class="card">' +
          '<div class="row-between"><span class="card-title">Lớp chữ (' + state.studioTextLayers.length + '/' + MAX_TEXT_LAYERS + ')</span>' +
          '<div class="row-gap">' +
            '<button type="button" class="btn btn-tonal btn-sm" id="st-add-layer" ' + (state.studioTextLayers.length >= MAX_TEXT_LAYERS ? 'disabled' : '') + '>+ Thêm lớp</button>' +
            (activeLayer ? '<button type="button" class="btn btn-danger btn-sm" id="st-del-layer">' + ICONS.trash + '</button>' : '') +
          '</div></div>' +
          '<div class="chip-row">' + layerChips + '</div>' +
          (activeLayer ? (
            '<input type="text" class="field-input" id="st-layer-text" placeholder="Nhập chữ trên sticker..." value="' + escapeHtml(activeLayer.text) + '">' +
            '<div class="font-chip-row">' + fontBtns + '</div>' +
            '<div class="row-between">' +
              '<div class="color-palette-row">' + textSwatches + '</div>' +
              '<button type="button" class="btn btn-sm ' + (activeLayer.stroke ? 'btn-primary' : 'btn-outline') + '" id="st-layer-stroke">Viền chữ</button>' +
            '</div>' +
            '<div class="seg-row" style="grid-template-columns:1fr 1fr 1fr;">' +
              '<button type="button" class="btn btn-sm ' + (activeLayer.pos === 'top' ? 'btn-tonal' : 'btn-outline') + '" data-st-pos="top">Trên</button>' +
              '<button type="button" class="btn btn-sm ' + (activeLayer.pos === 'center' ? 'btn-tonal' : 'btn-outline') + '" data-st-pos="center">Giữa</button>' +
              '<button type="button" class="btn btn-sm ' + (activeLayer.pos === 'bottom' ? 'btn-tonal' : 'btn-outline') + '" data-st-pos="bottom">Dưới</button>' +
            '</div>'
          ) : '<div class="card-sub">Chưa có lớp chữ. Nhấn "+ Thêm lớp" để tạo.</div>') +
        '</div>';
    } else {
      const packOpts = state.myPacks.map(function(p) {
        return '<option value="' + escapeHtml(p.packId) + '"' + (p.packId === state.studioSavePackId ? ' selected' : '') + '>' + escapeHtml(p.name) + ' (' + p.stickers.length + ')</option>';
      }).join("");
      panelHtml = '<div class="card">' +
          '<div class="card-title">Lưu vào Bộ của tôi & IME</div>' +
          '<label class="card-sub">Nhãn tìm kiếm (cách nhau bằng dấu phẩy)</label>' +
          '<input type="text" class="field-input" id="st-save-tags" value="' + escapeHtml(state.studioSaveTags) + '" placeholder="vd: het cuu, vui, meme">' +
          '<label class="card-sub">Chọn bộ đích</label>' +
          '<select class="field-input" id="st-save-pack">' + packOpts + '</select>' +
          '<div class="row-gap">' +
            '<input type="text" class="field-input flex-1" id="st-new-pack-input" maxlength="40" placeholder="Hoặc tạo bộ mới (<=40 ký tự)" value="' + escapeHtml(state.studioNewPackDraft) + '">' +
            '<button type="button" class="btn btn-outline btn-sm" id="st-create-pack-btn">Tạo</button>' +
          '</div>' +
          '<button type="button" class="btn btn-primary btn-block" id="st-save-final">' + ICONS.check + ' Lưu sticker vào bộ</button>' +
        '</div>';
    }

    root.innerHTML =
      '<div class="app-topbar">' +
        '<div class="app-topbar-title">Sticker Studio 5 bước</div>' +
        '<button type="button" class="btn btn-tonal btn-sm" id="st-go-ime">Thử trên IME</button>' +
      '</div>' +
      '<div class="studio-steps">' + stepperHtml + '</div>' +
      '<div class="studio-canvas-wrap">' +
        '<div class="checkerboard' + bgCls + '" id="st-board">' +
          '<canvas id="studio-canvas" width="' + STUDIO_SIZE + '" height="' + STUDIO_SIZE + '"></canvas>' +
          '<span class="brush-cursor" id="st-brush-cursor"></span>' +
        '</div>' +
        '<div class="row-gap">' +
          '<button type="button" class="btn btn-sm ' + (state.studioBackdrop === 'checker' ? 'btn-tonal' : 'btn-outline') + '" data-st-bg="checker">Trong suốt</button>' +
          '<button type="button" class="btn btn-sm ' + (state.studioBackdrop === 'light' ? 'btn-tonal' : 'btn-outline') + '" data-st-bg="light">Nền sáng</button>' +
          '<button type="button" class="btn btn-sm ' + (state.studioBackdrop === 'dark' ? 'btn-tonal' : 'btn-outline') + '" data-st-bg="dark">Nền tối</button>' +
        '</div>' +
      '</div>' +
      '<div class="scroll-area" style="padding-top:6px;">' + panelHtml + '</div>' +
      '<div class="studio-footer">' +
        '<button type="button" class="btn btn-outline flex-1" id="st-prev-step" ' + (state.studioStep === 1 ? 'disabled' : '') + '>Bước trước</button>' +
        '<button type="button" class="btn btn-primary flex-1" id="st-next-step">' + (state.studioStep === 5 ? 'Lưu ngay' : 'Bước tiếp') + '</button>' +
      '</div>';

    if (!studioImageLoaded) {
      loadStudioImage(state.studioSourceSrc, state.studioSourceLabel);
    } else {
      renderStudioCanvas();
    }
    bindStudioEvents(root);
  }

  function saveStudioStickerToPack() {
    const canvas = document.getElementById("studio-canvas");
    if (!canvas) return;
    let dataUrl;
    try {
      dataUrl = canvas.toDataURL("image/webp", 0.92);
      if (dataUrl.indexOf("data:image/webp") !== 0) dataUrl = canvas.toDataURL("image/png");
    } catch (e) {
      dataUrl = canvas.toDataURL("image/png");
    }
    const targetPack = state.myPacks.find(function(p) { return p.packId === state.studioSavePackId; }) || state.myPacks[0];
    const tags = state.studioSaveTags.split(",").map(function(t) { return t.trim(); }).filter(Boolean);
    const labelText = (state.studioTextLayers[0] && state.studioTextLayers[0].text.trim()) || state.studioSourceLabel;
    const newId = "studio_" + Date.now();
    targetPack.stickers.unshift({
      id: newId,
      label: labelText,
      tags: tags.length ? tags : ["studio", "của tôi"],
      isFavorite: false,
      src: dataUrl
    });
    state.imeSelectedPackId = targetPack.packId;
    state.recentStickerIds.unshift(newId);
    showToast("Đã lưu sticker vào \"" + targetPack.name + "\" và đồng bộ IME!");
  }

  function bindStudioEvents(root) {
    const goIme = root.querySelector("#st-go-ime");
    if (goIme) goIme.addEventListener("click", function() { setSurface("ime"); });

    root.querySelectorAll("[data-st-step]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioStep = parseInt(btn.getAttribute("data-st-step"), 10);
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-st-bg]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioBackdrop = btn.getAttribute("data-st-bg");
        renderCurrentSurface();
      });
    });

    const prev = root.querySelector("#st-prev-step");
    if (prev) prev.addEventListener("click", function() {
      state.studioStep = Math.max(1, state.studioStep - 1);
      renderCurrentSurface();
    });
    const next = root.querySelector("#st-next-step");
    if (next) next.addEventListener("click", function() {
      if (state.studioStep < 5) {
        state.studioStep += 1;
        renderCurrentSurface();
      } else {
        saveStudioStickerToPack();
      }
    });

    // Step 1
    root.querySelectorAll("[data-st-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioSourcePackTab = btn.getAttribute("data-st-pack");
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-st-pick]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const sid = btn.getAttribute("data-st-pick");
        const pack = DATA.bundledPacks.find(function(p) { return p.packId === state.studioSourcePackTab; });
        const s = pack ? pack.stickers.find(function(x) { return x.id === sid; }) : null;
        if (s) {
          loadStudioImage(s.src, s.label);
          showToast("Đã chọn ảnh: " + s.label);
        }
      });
    });
    const upload = root.querySelector("#st-upload-input");
    if (upload) upload.addEventListener("change", function() {
      const file = upload.files && upload.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = function(ev) {
        loadStudioImage(String(ev.target.result), file.name.replace(/\.[^.]+$/, ""));
        showToast("Đã tải ảnh từ máy: " + file.name);
      };
      reader.readAsDataURL(file);
    });

    // Step 2
    const aiTog = root.querySelector("#st-ai-toggle");
    if (aiTog) aiTog.addEventListener("click", function() {
      state.studioAiSegment = !state.studioAiSegment;
      resetStudioMask(); renderStudioCanvas(); renderCurrentSurface();
    });
    const manTog = root.querySelector("#st-manual-toggle");
    if (manTog) manTog.addEventListener("click", function() {
      state.studioManualCut = !state.studioManualCut;
      resetStudioMask(); renderStudioCanvas(); renderCurrentSurface();
    });
    const reProc = root.querySelector("#st-reprocess");
    if (reProc) reProc.addEventListener("click", function() {
      resetStudioMask(); renderStudioCanvas(); showToast("Đã chạy lại tách nền.");
    });

    // Step 3 (Canvas brush)
    const canvas = root.querySelector("#studio-canvas");
    const cursor = root.querySelector("#st-brush-cursor");
    const board = root.querySelector("#st-board");
    if (canvas && board && cursor) {
      const moveCursor = function(e) {
        const rect = board.getBoundingClientRect();
        const scale = rect.width / STUDIO_SIZE;
        cursor.style.width = (state.studioBrushSize * scale) + "px";
        cursor.style.height = (state.studioBrushSize * scale) + "px";
        cursor.style.left = (e.clientX - rect.left) + "px";
        cursor.style.top = (e.clientY - rect.top) + "px";
        cursor.style.display = state.studioStep === 3 ? "block" : "none";
      };
      canvas.addEventListener("pointerdown", function(e) {
        if (state.studioStep !== 3) return;
        studioDrawing = true;
        pushStudioSnapshot();
        canvas.setPointerCapture(e.pointerId);
        applyStudioBrush(e.clientX, e.clientY);
        moveCursor(e);
      });
      canvas.addEventListener("pointermove", function(e) {
        if (state.studioStep !== 3) return;
        moveCursor(e);
        if (studioDrawing) applyStudioBrush(e.clientX, e.clientY);
      });
      canvas.addEventListener("pointerup", function() { studioDrawing = false; });
      canvas.addEventListener("pointerleave", function() {
        studioDrawing = false;
        cursor.style.display = "none";
      });
    }
    root.querySelectorAll("[data-st-brush]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioBrushMode = btn.getAttribute("data-st-brush");
        renderCurrentSurface();
      });
    });
    const brushSlider = root.querySelector("#st-brush-size");
    if (brushSlider) brushSlider.addEventListener("input", function() {
      state.studioBrushSize = parseInt(brushSlider.value, 10);
      const lbl = document.getElementById("st-brush-val");
      if (lbl) lbl.textContent = state.studioBrushSize + "px";
    });
    const undoBtn = root.querySelector("#st-undo");
    if (undoBtn) undoBtn.addEventListener("click", function() {
      if (!studioUndoStack.length) return;
      const mctx = studioMaskCanvas.getContext("2d");
      studioRedoStack.push(mctx.getImageData(0, 0, STUDIO_SIZE, STUDIO_SIZE));
      if (studioRedoStack.length > MAX_UNDO_STEPS) studioRedoStack.shift();
      const prevImg = studioUndoStack.pop();
      mctx.putImageData(prevImg, 0, 0);
      renderStudioCanvas();
      updateStudioHistoryButtons();
    });
    const redoBtn = root.querySelector("#st-redo");
    if (redoBtn) redoBtn.addEventListener("click", function() {
      if (!studioRedoStack.length) return;
      const mctx = studioMaskCanvas.getContext("2d");
      studioUndoStack.push(mctx.getImageData(0, 0, STUDIO_SIZE, STUDIO_SIZE));
      const nextImg = studioRedoStack.pop();
      mctx.putImageData(nextImg, 0, 0);
      renderStudioCanvas();
      updateStudioHistoryButtons();
    });
    const resetMaskBtn = root.querySelector("#st-reset-mask");
    if (resetMaskBtn) resetMaskBtn.addEventListener("click", function() {
      resetStudioMask();
      renderStudioCanvas();
      updateStudioHistoryButtons();
      showToast("Đã khôi phục mặt nạ ban đầu.");
    });

    // Step 4
    const outSlider = root.querySelector("#st-outline-width");
    if (outSlider) outSlider.addEventListener("input", function() {
      state.studioOutlineWidth = parseInt(outSlider.value, 10);
      const lbl = document.getElementById("st-out-val");
      if (lbl) lbl.textContent = state.studioOutlineWidth + "px";
      renderStudioCanvas();
    });
    root.querySelectorAll("[data-st-border]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioBorderColorIdx = parseInt(btn.getAttribute("data-st-border"), 10);
        renderStudioCanvas();
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-st-layer]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.studioActiveLayerId = parseInt(btn.getAttribute("data-st-layer"), 10);
        renderCurrentSurface();
      });
    });
    const addLayer = root.querySelector("#st-add-layer");
    if (addLayer) addLayer.addEventListener("click", function() {
      if (state.studioTextLayers.length >= MAX_TEXT_LAYERS) return;
      const id = state.studioNextLayerId++;
      state.studioTextLayers.push({
        id: id,
        text: "Chữ lớp " + id,
        fontId: DATA.studioFonts[1].id,
        colorIdx: 2,
        stroke: true,
        pos: state.studioTextLayers.length === 1 ? "top" : "center"
      });
      state.studioActiveLayerId = id;
      renderCurrentSurface();
    });
    const delLayer = root.querySelector("#st-del-layer");
    if (delLayer) delLayer.addEventListener("click", function() {
      state.studioTextLayers = state.studioTextLayers.filter(function(l) { return l.id !== state.studioActiveLayerId; });
      state.studioActiveLayerId = state.studioTextLayers[0] ? state.studioTextLayers[0].id : 0;
      renderCurrentSurface();
    });
    const layerText = root.querySelector("#st-layer-text");
    if (layerText) layerText.addEventListener("input", function() {
      const l = state.studioTextLayers.find(function(x) { return x.id === state.studioActiveLayerId; });
      if (l) { l.text = layerText.value; renderStudioCanvas(); }
    });
    root.querySelectorAll("[data-st-font]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const l = state.studioTextLayers.find(function(x) { return x.id === state.studioActiveLayerId; });
        if (l) { l.fontId = btn.getAttribute("data-st-font"); renderCurrentSurface(); }
      });
    });
    root.querySelectorAll("[data-st-tcolor]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const l = state.studioTextLayers.find(function(x) { return x.id === state.studioActiveLayerId; });
        if (l) { l.colorIdx = parseInt(btn.getAttribute("data-st-tcolor"), 10); renderCurrentSurface(); }
      });
    });
    const strokeBtn = root.querySelector("#st-layer-stroke");
    if (strokeBtn) strokeBtn.addEventListener("click", function() {
      const l = state.studioTextLayers.find(function(x) { return x.id === state.studioActiveLayerId; });
      if (l) { l.stroke = !l.stroke; renderCurrentSurface(); }
    });
    root.querySelectorAll("[data-st-pos]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const l = state.studioTextLayers.find(function(x) { return x.id === state.studioActiveLayerId; });
        if (l) { l.pos = btn.getAttribute("data-st-pos"); renderCurrentSurface(); }
      });
    });

    // Step 5
    const tagsInput = root.querySelector("#st-save-tags");
    if (tagsInput) tagsInput.addEventListener("input", function() { state.studioSaveTags = tagsInput.value; });
    const packSel = root.querySelector("#st-save-pack");
    if (packSel) packSel.addEventListener("change", function() { state.studioSavePackId = packSel.value; });
    const newPackInp = root.querySelector("#st-new-pack-input");
    if (newPackInp) newPackInp.addEventListener("input", function() { state.studioNewPackDraft = newPackInp.value; });
    const createPackBtn = root.querySelector("#st-create-pack-btn");
    if (createPackBtn) createPackBtn.addEventListener("click", function() {
      const name = state.studioNewPackDraft.trim();
      if (!name || name.length > MAX_PACK_NAME) { showToast("Tên bộ phải từ 1 đến 40 ký tự."); return; }
      const id = "custom_" + Date.now();
      state.myPacks.unshift({
        packId: id, name: name, author: "Người dùng", license: "User Content",
        category: "vn_meme", description: "Bộ tạo từ Sticker Studio.",
        isBundled: false, isCustom: true, isVisibleOnIme: true, stickers: []
      });
      state.studioSavePackId = id;
      state.studioNewPackDraft = "";
      showToast("Đã tạo bộ mới: " + name);
      renderCurrentSurface();
    });
    const saveFinal = root.querySelector("#st-save-final");
    if (saveFinal) saveFinal.addEventListener("click", saveStudioStickerToPack);
  }

  // ===== SURFACE 3: BÀN PHÍM PHỤ IME =====
  function getImeVisibleStickers() {
    const q = normalizeVi(state.imeSearch);
    const pool = allMyStickers();
    if (q) {
      return pool.filter(function(s) {
        if (normalizeVi(s.label).indexOf(q) !== -1) return true;
        return s.tags.some(function(t) { return normalizeVi(t).indexOf(q) !== -1; });
      });
    }
    if (state.imeSelectedPackId === "recent") {
      return state.recentStickerIds.map(findStickerById).filter(Boolean);
    }
    if (state.imeSelectedPackId === "favorites") {
      return pool.filter(function(s) { return s.isFavorite; });
    }
    const pack = state.myPacks.find(function(p) { return p.packId === state.imeSelectedPackId && p.isVisibleOnIme; });
    return pack ? pack.stickers : pool;
  }

  function triggerZaloFallback(sticker) {
    clearInterval(fallbackTimer);
    state.fallbackActive = true;
    state.fallbackSecondsLeft = 5.0;
    state.fallbackStickerSrc = sticker.src;
    state.fallbackStickerLabel = sticker.label;

    if (state.clipboardEnabled) {
      state.clipboardEntries.unshift({
        id: "c_" + (state.nextClipId++),
        text: "[Sticker] " + sticker.label + " (Tầng 3 Clipboard)",
        pinned: false,
        time: "Vừa sao chép"
      });
    }

    fallbackTimer = setInterval(function() {
      state.fallbackSecondsLeft = Math.max(0, state.fallbackSecondsLeft - 0.1);
      const txt = document.getElementById("fallback-text");
      const bar = document.getElementById("fallback-bar");
      if (txt) txt.textContent = "Zalo: Đã copy \"" + state.fallbackStickerLabel + "\" (" + state.fallbackSecondsLeft.toFixed(1) + "s)";
      if (bar) bar.style.width = ((state.fallbackSecondsLeft / 5.0) * 100) + "%";
      if (state.fallbackSecondsLeft <= 0) {
        clearInterval(fallbackTimer);
        state.fallbackActive = false;
        if (state.surface === "ime") renderCurrentSurface();
      }
    }, 100);
  }

  function sendStickerFromIme(sticker) {
    state.recentStickerIds = [sticker.id].concat(state.recentStickerIds.filter(function(id) { return id !== sticker.id; })).slice(0, 16);

    const tierMap = {
      telegram: "Tầng 1: WebP CommitContent",
      messenger: "Tầng 2: GIF Cache Transcoded",
      zalo: "Tầng 3 Clipboard + Tầng 4 Gửi nhanh"
    };
    state.chatMessages.push({
      id: state.nextMsgId++,
      from: "out",
      kind: "sticker",
      src: sticker.src,
      label: sticker.label,
      tier: tierMap[state.chatApp]
    });

    if (state.chatApp === "zalo") {
      triggerZaloFallback(sticker);
      showToast("Zalo không nhận CommitContent -> Đã copy & bật Gửi nhanh 5s.");
    } else if (state.chatApp === "messenger") {
      showToast("Messenger: Đã chuyển WebP sang GIF Cache và gửi.");
    } else {
      showToast("Telegram: Đã gửi WebP qua CommitContent API.");
    }

    if (state.autoReturnGboard) {
      setTimeout(function() { showToast("Auto-return: Đã chuyển về Gboard."); }, 650);
    }
    renderCurrentSurface();
  }

  function renderIme(root) {
    const appMeta = {
      telegram: { label: "Telegram (Tầng 1 WebP)" },
      messenger: { label: "Messenger (Tầng 2 GIF Cache)" },
      zalo: { label: "Zalo (Tầng 3 + Tầng 4)" }
    };

    const msgsHtml = state.chatMessages.map(function(m) {
      if (m.kind === "sticker") {
        return '<div class="msg-sticker">' +
          '<img src="' + m.src + '" alt="' + escapeHtml(m.label) + '">' +
          '<span class="tier-tag">' + escapeHtml(m.tier) + '</span>' +
        '</div>';
      }
      return '<div class="msg-bubble ' + (m.from === 'out' ? 'msg-out' : 'msg-in') + '">' + escapeHtml(m.text) + '</div>';
    }).join("");

    const topBarHtml = state.fallbackActive
      ? '<div class="ime-fallback">' +
          '<span class="ime-fallback-text" id="fallback-text">Zalo: Đã copy "' + escapeHtml(state.fallbackStickerLabel) + '" (' + state.fallbackSecondsLeft.toFixed(1) + 's)</span>' +
          '<button type="button" class="btn btn-primary btn-sm" id="ime-quick-send">Gửi nhanh</button>' +
          '<span class="ime-fallback-bar" id="fallback-bar" style="width:' + ((state.fallbackSecondsLeft / 5.0) * 100) + '%;"></span>' +
        '</div>'
      : '<div class="ime-topbar">' +
          '<button type="button" class="ime-back-btn" id="ime-back-gboard">' + ICONS.kbd + '<span>Quay lại Gboard</span></button>' +
          '<input type="text" class="ime-search-input" id="ime-search-input" placeholder="Tìm (vd: het cuu)..." value="' + escapeHtml(state.imeSearch) + '">' +
          '<button type="button" class="ime-plus-btn" id="ime-open-studio" title="Mở Sticker Studio">' + ICONS.plus + '</button>' +
        '</div>';

    let bodyHtml = "";
    let packBarHtml = "";

    if (state.imeTab === "sticker") {
      const stickers = getImeVisibleStickers();
      bodyHtml = stickers.length === 0
        ? '<div class="empty-box">' + ICONS.search + '<div>Không có sticker khớp "' + escapeHtml(state.imeSearch) + '".</div></div>'
        : '<div class="sticker-grid-4">' + stickers.map(function(s) {
            return '<div class="sticker-cell" data-ime-send="' + escapeHtml(s.id) + '" title="' + escapeHtml(s.label + " — " + s.tags.join(", ")) + '">' +
              '<img src="' + s.src + '" alt="' + escapeHtml(s.label) + '">' +
              '<button type="button" class="fav-star' + (s.isFavorite ? ' on' : '') + '" data-ime-fav="' + escapeHtml(s.id) + '" title="Yêu thích">' + ICONS.star + '</button>' +
            '</div>';
          }).join("") + '</div>';

      const visiblePacks = state.myPacks.filter(function(p) { return p.isVisibleOnIme; });
      packBarHtml = '<div class="ime-pack-bar">' +
        '<button type="button" class="ime-pack-btn' + (state.imeSelectedPackId === 'recent' ? ' active' : '') + '" data-ime-pack="recent">' + ICONS.clock + '<span>Gần đây</span></button>' +
        '<button type="button" class="ime-pack-btn' + (state.imeSelectedPackId === 'favorites' ? ' active' : '') + '" data-ime-pack="favorites">' + ICONS.star + '<span>Yêu thích</span></button>' +
        visiblePacks.map(function(p) {
          const thumb = p.stickers[0] ? '<img src="' + p.stickers[0].src + '" alt="">' : '';
          return '<button type="button" class="ime-pack-btn' + (state.imeSelectedPackId === p.packId ? ' active' : '') + '" data-ime-pack="' + escapeHtml(p.packId) + '">' + thumb + '<span>' + escapeHtml(p.name) + '</span></button>';
        }).join("") +
      '</div>';
    } else if (state.imeTab === "kaomoji") {
      const groupChips = ['recent', 'happy', 'sad', 'shock', 'love', 'decor', 'emoji'].map(function(g) {
        const label = g === 'recent' ? 'Gần đây' : (g === 'emoji' ? 'Emoji' : KAOMOJI_GROUP_LABELS[g]);
        return '<button type="button" class="chip' + (state.imeKaomojiGroup === g ? ' active' : '') + '" style="padding:4px 9px;font-size:10px;" data-kao-group="' + g + '">' + escapeHtml(label) + '</button>';
      }).join("");

      let gridHtml = "";
      if (state.imeKaomojiGroup === "emoji") {
        gridHtml = '<div class="emoji-grid">' + EMOJI_ITEMS.map(function(em) {
          return '<button type="button" class="emoji-key" data-insert-text="' + escapeHtml(em) + '">' + em + '</button>';
        }).join("") + '</div>';
      } else {
        const list = state.imeKaomojiGroup === "recent"
          ? state.imeRecentKaomoji
          : (DATA.kaomoji[state.imeKaomojiGroup] || []);
        gridHtml = list.length === 0
          ? '<div class="empty-box">Chưa có Kaomoji gần đây.</div>'
          : '<div class="kaomoji-grid">' + list.map(function(k) {
              return '<button type="button" class="kaomoji-key" data-insert-kao="' + escapeHtml(k) + '">' + escapeHtml(k) + '</button>';
            }).join("") + '</div>';
      }
      bodyHtml = '<div class="chip-row" style="margin-bottom:6px;">' + groupChips + '</div>' + gridHtml;
    } else if (state.imeTab === "clipboard") {
      const pinnedCount = state.clipboardEntries.filter(function(c) { return c.pinned; }).length;
      const controls =
        '<div class="row-gap" style="margin-bottom:6px;flex-wrap:wrap;">' +
          '<button type="button" class="btn btn-outline btn-sm" id="clip-sim-text">Copy mẫu</button>' +
          '<button type="button" class="btn btn-outline btn-sm" id="clip-sim-otp">Copy OTP nhạy cảm</button>' +
          '<button type="button" class="btn btn-danger btn-sm" id="clip-clear-unpinned">Xóa chưa ghim</button>' +
          '<span class="tag-pill" style="margin-left:auto;">Ghim ' + pinnedCount + '/' + MAX_PINNED_CLIPS + '</span>' +
        '</div>' +
        (!state.clipboardEnabled ? '<div class="banner banner-warn" style="margin-bottom:6px;">' + ICONS.warn + '<span>Clipboard Monitor đang tắt trong Cài đặt.</span></div>' : '') +
        (state.clipboardError ? '<div class="banner banner-error" style="margin-bottom:6px;">' + ICONS.warn + '<span>' + escapeHtml(state.clipboardError) + '</span></div>' : '') +
        (state.clipboardNotice ? '<div class="banner banner-ok" style="margin-bottom:6px;">' + ICONS.check + '<span>' + escapeHtml(state.clipboardNotice) + '</span></div>' : '');

      const sorted = state.clipboardEntries.slice().sort(function(a, b) {
        return (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0);
      });
      const items = sorted.map(function(c) {
        return '<div class="clip-item' + (c.pinned ? ' pinned' : '') + '">' +
          '<div class="clip-text">' + escapeHtml(c.text) + '</div>' +
          '<div class="clip-meta">' +
            '<span>' + escapeHtml(c.time) + '</span>' +
            '<div class="row-gap">' +
              '<button type="button" class="btn btn-tonal btn-sm" data-clip-paste="' + escapeHtml(c.id) + '">Dán</button>' +
              '<button type="button" class="btn btn-outline btn-sm" data-clip-pin="' + escapeHtml(c.id) + '">' + (c.pinned ? 'Bỏ ghim' : 'Ghim') + '</button>' +
              '<button type="button" class="btn btn-danger btn-sm" data-clip-del="' + escapeHtml(c.id) + '">' + ICONS.trash + '</button>' +
            '</div>' +
          '</div>' +
        '</div>';
      }).join("");
      bodyHtml = controls + (items || '<div class="empty-box">Lịch sử Clipboard trống.</div>');
    } else {
      bodyHtml = state.quickPhrases.length === 0
        ? '<div class="empty-box">Chưa có mẫu câu. Thêm trong Cài đặt > Mẫu câu nhanh.</div>'
        : state.quickPhrases.map(function(qp) {
            return '<div class="clip-item">' +
              '<div class="row-between"><strong style="font-size:11px;color:var(--imeTextPrimary);">' + escapeHtml(qp.label) + '</strong>' +
              '<button type="button" class="btn btn-primary btn-sm" data-insert-text="' + escapeHtml(qp.content) + '">Chèn</button></div>' +
              '<div class="clip-text" style="color:var(--imeTextSecondary);">' + escapeHtml(qp.content) + '</div>' +
            '</div>';
          }).join("");
    }

    const quickSendModal = state.showQuickSendSheet
      ? '<div class="sheet-backdrop" id="qs-backdrop"><div class="sheet-box">' +
          '<div class="row-between"><span class="card-title">Gửi nhanh (Tầng 4 ACTION_SEND)</span>' +
          '<button type="button" class="icon-btn" id="qs-close">' + ICONS.close + '</button></div>' +
          '<div class="card-sub">Đã chuyển tiếp sticker "' + escapeHtml(state.fallbackStickerLabel) + '" sang Zalo qua Share Intent.</div>' +
          '<button type="button" class="btn btn-primary btn-block" id="qs-confirm">Xác nhận gửi vào Zalo</button>' +
        '</div></div>'
      : '';

    root.innerHTML =
      '<div class="chat-app-bar">' +
        '<div class="row-between">' +
          '<strong style="font-size:13px;">' + escapeHtml(appMeta[state.chatApp].label) + '</strong>' +
          '<span class="tag-pill">IME ' + state.imeHeightDp + 'dp | Lề ' + state.hyperOsMarginDp + 'dp</span>' +
        '</div>' +
        '<div class="seg-row" style="grid-template-columns:1fr 1fr 1fr;">' +
          '<button type="button" class="btn btn-sm ' + (state.chatApp === 'telegram' ? 'btn-primary' : 'btn-outline') + '" data-chat-app="telegram">Telegram</button>' +
          '<button type="button" class="btn btn-sm ' + (state.chatApp === 'messenger' ? 'btn-primary' : 'btn-outline') + '" data-chat-app="messenger">Messenger</button>' +
          '<button type="button" class="btn btn-sm ' + (state.chatApp === 'zalo' ? 'btn-primary' : 'btn-outline') + '" data-chat-app="zalo">Zalo</button>' +
        '</div>' +
      '</div>' +
      '<div class="chat-messages" id="chat-messages">' + msgsHtml + '</div>' +
      '<div class="chat-draft-bar">' +
        '<input type="text" class="field-input flex-1" style="padding:7px 10px;" id="chat-draft-input" placeholder="Nhập tin nhắn hoặc chèn từ Kmoji..." value="' + escapeHtml(state.chatDraft) + '">' +
        '<button type="button" class="btn btn-primary btn-sm" id="chat-send-btn">' + ICONS.send + '</button>' +
      '</div>' +
      '<div class="ime-drawer-outer" style="padding-left:' + state.hyperOsMarginDp + 'px;padding-right:' + state.hyperOsMarginDp + 'px;">' +
        '<div class="ime-drawer" style="height:' + state.imeHeightDp + 'px;">' +
          topBarHtml +
          '<div class="ime-tabs">' +
            '<button type="button" class="ime-tab' + (state.imeTab === 'sticker' ? ' active' : '') + '" data-ime-tab="sticker">Sticker</button>' +
            '<button type="button" class="ime-tab' + (state.imeTab === 'kaomoji' ? ' active' : '') + '" data-ime-tab="kaomoji">Kaomoji / Emoji</button>' +
            '<button type="button" class="ime-tab' + (state.imeTab === 'clipboard' ? ' active' : '') + '" data-ime-tab="clipboard">Clipboard</button>' +
            '<button type="button" class="ime-tab' + (state.imeTab === 'phrases' ? ' active' : '') + '" data-ime-tab="phrases">Mẫu câu</button>' +
          '</div>' +
          '<div class="ime-body">' + bodyHtml + '</div>' +
          packBarHtml +
        '</div>' +
      '</div>' +
      quickSendModal;

    const chatBox = document.getElementById("chat-messages");
    if (chatBox) chatBox.scrollTop = chatBox.scrollHeight;
    bindImeEvents(root);
  }

  function bindImeEvents(root) {
    root.querySelectorAll("[data-chat-app]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.chatApp = btn.getAttribute("data-chat-app");
        renderCurrentSurface();
      });
    });

    const draft = root.querySelector("#chat-draft-input");
    if (draft) draft.addEventListener("input", function() { state.chatDraft = draft.value; });
    const sendBtn = root.querySelector("#chat-send-btn");
    if (sendBtn) sendBtn.addEventListener("click", function() {
      const text = state.chatDraft.trim();
      if (!text) return;
      state.chatMessages.push({ id: state.nextMsgId++, from: "out", kind: "text", text: text });
      state.chatDraft = "";
      renderCurrentSurface();
    });

    const backGboard = root.querySelector("#ime-back-gboard");
    if (backGboard) backGboard.addEventListener("click", function() {
      showToast("Đã gọi switchToPreviousInputMethod() -> Quay lại Gboard.");
    });
    const openStudio = root.querySelector("#ime-open-studio");
    if (openStudio) openStudio.addEventListener("click", function() { setSurface("studio"); });

    const imeSearch = root.querySelector("#ime-search-input");
    if (imeSearch) imeSearch.addEventListener("input", function() {
      const pos = imeSearch.selectionStart;
      state.imeSearch = imeSearch.value;
      state.imeTab = "sticker";
      renderCurrentSurface();
      const next = document.getElementById("ime-search-input");
      if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch (e) {} }
    });

    const quickSend = root.querySelector("#ime-quick-send");
    if (quickSend) quickSend.addEventListener("click", function() {
      state.showQuickSendSheet = true;
      renderCurrentSurface();
    });
    const qsClose = root.querySelector("#qs-close");
    if (qsClose) qsClose.addEventListener("click", function() { state.showQuickSendSheet = false; renderCurrentSurface(); });
    const qsConfirm = root.querySelector("#qs-confirm");
    if (qsConfirm) qsConfirm.addEventListener("click", function() {
      state.showQuickSendSheet = false;
      state.fallbackActive = false;
      clearInterval(fallbackTimer);
      showToast("Đã gửi nhanh sticker vào Zalo qua ACTION_SEND.");
      renderCurrentSurface();
    });

    root.querySelectorAll("[data-ime-tab]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.imeTab = btn.getAttribute("data-ime-tab");
        state.clipboardError = "";
        state.clipboardNotice = "";
        renderCurrentSurface();
      });
    });

    root.querySelectorAll("[data-ime-pack]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.imeSelectedPackId = btn.getAttribute("data-ime-pack");
        state.imeSearch = "";
        renderCurrentSurface();
      });
    });

    root.querySelectorAll("[data-ime-fav]").forEach(function(btn) {
      btn.addEventListener("click", function(e) {
        e.stopPropagation();
        const sid = btn.getAttribute("data-ime-fav");
        const s = findStickerById(sid);
        if (s) {
          s.isFavorite = !s.isFavorite;
          renderCurrentSurface();
        }
      });
    });

    root.querySelectorAll("[data-ime-send]").forEach(function(el) {
      el.addEventListener("click", function() {
        const sid = el.getAttribute("data-ime-send");
        const s = findStickerById(sid);
        if (s) sendStickerFromIme(s);
      });
    });

    // Kaomoji / Emoji
    root.querySelectorAll("[data-kao-group]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        state.imeKaomojiGroup = btn.getAttribute("data-kao-group");
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-insert-kao]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const val = btn.getAttribute("data-insert-kao");
        state.chatDraft = (state.chatDraft ? state.chatDraft + " " : "") + val;
        state.imeRecentKaomoji = [val].concat(state.imeRecentKaomoji.filter(function(x) { return x !== val; })).slice(0, 12);
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-insert-text]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const val = btn.getAttribute("data-insert-text");
        state.chatDraft = (state.chatDraft ? state.chatDraft + " " : "") + val;
        showToast("Đã chèn vào ô chat.");
        renderCurrentSurface();
      });
    });

    // Clipboard
    const simText = root.querySelector("#clip-sim-text");
    if (simText) simText.addEventListener("click", function() {
      state.clipboardError = "";
      if (!state.clipboardEnabled) {
        state.clipboardNotice = "";
        showToast("Bỏ qua vì Clipboard Monitor đang tắt.");
        renderCurrentSurface();
        return;
      }
      const samples = [
        "Gửi báo cáo tiến độ trước 17h chiều nay",
        "Đặt trà sữa ít đường 50% đá",
        "Mã đơn hàng #KM-" + (1000 + state.nextClipId)
      ];
      const text = samples[state.nextClipId % samples.length];
      state.clipboardEntries.unshift({ id: "c_" + (state.nextClipId++), text: text, pinned: false, time: "Vừa sao chép" });
      state.clipboardNotice = "Đã lưu văn bản thường vào lịch sử.";
      renderCurrentSurface();
    });
    const simOtp = root.querySelector("#clip-sim-otp");
    if (simOtp) simOtp.addEventListener("click", function() {
      state.clipboardError = "";
      state.clipboardNotice = "Phát hiện EXTRA_IS_SENSITIVE: Đã bỏ qua mã OTP/mật khẩu.";
      showToast("Đã bỏ qua dữ liệu nhạy cảm (EXTRA_IS_SENSITIVE).");
      renderCurrentSurface();
    });
    const clearUnpinned = root.querySelector("#clip-clear-unpinned");
    if (clearUnpinned) clearUnpinned.addEventListener("click", function() {
      state.clipboardEntries = state.clipboardEntries.filter(function(c) { return c.pinned; });
      state.clipboardError = "";
      state.clipboardNotice = "Đã xóa toàn bộ mục chưa ghim.";
      renderCurrentSurface();
    });
    root.querySelectorAll("[data-clip-paste]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const c = state.clipboardEntries.find(function(x) { return x.id === btn.getAttribute("data-clip-paste"); });
        if (c) {
          state.chatDraft = (state.chatDraft ? state.chatDraft + " " : "") + c.text;
          showToast("Đã dán mục Clipboard vào ô chat.");
          renderCurrentSurface();
        }
      });
    });
    root.querySelectorAll("[data-clip-pin]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const c = state.clipboardEntries.find(function(x) { return x.id === btn.getAttribute("data-clip-pin"); });
        if (!c) return;
        state.clipboardNotice = "";
        if (!c.pinned) {
          const pinnedCount = state.clipboardEntries.filter(function(x) { return x.pinned; }).length;
          if (pinnedCount >= MAX_PINNED_CLIPS) {
            state.clipboardError = "Đã đạt giới hạn 20 mục ghim. Bỏ ghim bớt để ghim thêm.";
            renderCurrentSurface();
            return;
          }
          c.pinned = true; c.time = "Đã ghim";
        } else {
          c.pinned = false; c.time = "Vừa bỏ ghim";
        }
        state.clipboardError = "";
        renderCurrentSurface();
      });
    });
    root.querySelectorAll("[data-clip-del]").forEach(function(btn) {
      btn.addEventListener("click", function() {
        const cid = btn.getAttribute("data-clip-del");
        state.clipboardEntries = state.clipboardEntries.filter(function(x) { return x.id !== cid; });
        renderCurrentSurface();
      });
    });
  }

  function renderCurrentSurface() {
    const body = document.getElementById("phone-body");
    if (state.surface === "companion") renderCompanion(body);
    else if (state.surface === "studio") renderStudio(body);
    else renderIme(body);
  }

  function setSurface(name) {
    state.surface = name;
    updateSidebarChrome();
    renderCurrentSurface();
  }

  // Sidebar global listeners
  document.querySelectorAll("[data-surface]").forEach(function(btn) {
    btn.addEventListener("click", function() { setSurface(btn.getAttribute("data-surface")); });
  });
  document.querySelectorAll("[data-theme-toggle]").forEach(function(btn) {
    btn.addEventListener("click", function() {
      state.theme = btn.getAttribute("data-theme-toggle");
      updateSidebarChrome();
      if (state.surface === "companion" && state.compTab === "settings") renderCurrentSurface();
    });
  });
  document.querySelectorAll("[data-nav-toggle]").forEach(function(btn) {
    btn.addEventListener("click", function() {
      state.navMode = btn.getAttribute("data-nav-toggle");
      updateSidebarChrome();
    });
  });

  // Boot
  updateSidebarChrome();
  renderCurrentSurface();
})();
</script>
</body>
</html>
"""


def build_theme_css(light: dict[str, str], dark: dict[str, str]) -> str:
    display_uri = encode_font_data_uri(DISPLAY_FONT_TTF)
    body_uri = encode_font_data_uri(BODY_FONT_TTF)
    font_css = (
        "@font-face {\n"
        "  font-family: 'KmojiDisplay';\n"
        f"  src: url('{display_uri}') format('truetype');\n"
        "  font-weight: 800;\n"
        "  font-style: normal;\n"
        "  font-display: swap;\n"
        "}\n"
        "@font-face {\n"
        "  font-family: 'KmojiSans';\n"
        f"  src: url('{body_uri}') format('truetype');\n"
        "  font-weight: 700;\n"
        "  font-style: normal;\n"
        "  font-display: swap;\n"
        "}\n"
    )

    def vars_block(tokens: dict[str, str], shell_bg: str, phone_shadow: str) -> str:
        lines = [f"  --{k}: {v};" for k, v in tokens.items()]
        lines.append(f"  --shell-bg: {shell_bg};")
        lines.append(f"  --phone-shadow: {phone_shadow};")
        return "\n".join(lines)

    return (
        font_css
        + ':root, html[data-theme="light"] {\n'
        + vars_block(light, "#EDE6DA", "0 24px 64px rgba(61, 36, 28, 0.16), 0 0 0 2px rgba(61, 36, 28, 0.08)")
        + '\n}\nhtml[data-theme="dark"] {\n'
        + vars_block(dark, "#0B0908", "0 24px 72px rgba(0, 0, 0, 0.65), 0 0 0 1px rgba(245, 188, 112, 0.12)")
        + "\n}"
    )


def main() -> None:
    payload = build_payload()
    theme_css = build_theme_css(payload["themes"]["light"], payload["themes"]["dark"])
    # Escape </script> defensively in JSON payload
    payload_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).replace(
        "</", "<\\/"
    )

    html = HTML_TEMPLATE.replace("__THEME_CSS__", theme_css).replace(
        "__KMOJI_PAYLOAD_JSON__", payload_json
    )
    OUTPUT_HTML.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_HTML.write_text(html, encoding="utf-8")

    size_kb = OUTPUT_HTML.stat().st_size / 1024
    print(f"Generated {OUTPUT_HTML}")
    print(
        f"Fonts embedded: 2 (Baloo 2 + Be Vietnam Pro) | "
        f"Bundled stickers: {payload['meta']['bundledStickerCount']} | "
        f"Catalog packs: {payload['meta']['catalogPackCount']} | "
        f"Catalog previews: {payload['meta']['catalogPreviewCount']} | "
        f"Size: {size_kb:.1f} KB"
    )


if __name__ == "__main__":
    main()
