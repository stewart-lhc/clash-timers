"""
Validates and compiles modular 22-language UI & Core dictionaries from `tools/i18n_ui/*.json`
into:
  - `app/src/main/res/values*/strings.xml` (22 Android resource files)
  - `app/src/main/assets/i18n/core_strings.json` (runtime CoreStrings for all 22 locales)

Usage:
    python tools/build_i18n.py
    python tools/build_i18n.py --check
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UI_DIR = ROOT / "tools" / "i18n_ui"
RES_DIR = ROOT / "app" / "src" / "main" / "res"
ASSETS_I18N = ROOT / "app" / "src" / "main" / "assets" / "i18n"

LOCALES_META = [
    ("EN", "", "en"),
    ("CN", "zh-rCN", "cn"),
    ("CNT", "zh-rTW", "cnt"),
    ("JP", "ja", "jp"),
    ("KR", "ko", "kr"),
    ("FR", "fr", "fr"),
    ("DE", "de", "de"),
    ("ES", "es", "es"),
    ("IT", "it", "it"),
    ("PT", "pt", "pt"),
    ("RU", "ru", "ru"),
    ("TR", "tr", "tr"),
    ("NL", "nl", "nl"),
    ("NO", "nb", "no"),
    ("FI", "fi", "fi"),
    ("PL", "pl", "pl"),
    ("AR", "ar", "ar"),
    ("FA", "fa", "fa"),
    ("ID", "in", "id"),
    ("MS", "ms", "ms"),
    ("VI", "vi", "vi"),
    ("TH", "th", "th"),
]

# Proper nouns, brand/product names, or pure format patterns that are legitimately identical to EN.
ALLOW_SAME_AS_EN = {
    "app_name",
    "widget_name",
    "ext_clash_of_stats",
    "ext_clashspot",
    "platform_youtube",
    "platform_bilibili",
    "war_vs",
    "setting_lead_min",
    "setting_lead_hour",
    "setting_online_refresh_min",
    "value_hours_multiplier",
    "value_hours_short",
    "zap_hp_fmt",
    "war_wlt_fmt",
    "cwl_wins_fmt",
    "raid_history_row_fmt",
    "insights_hits_fmt",
    "insights_cwl_row_fmt",
    # International game/unit/loanword terms legitimately identical in some languages:
    "nav_dashboard",
    "nav_widgets",
    "player_lv_fmt",
    "recur_tag",
    "widget_item_title",
    "theme_compact_top3",
    "army_max_tag",
    "ore_max_badge",
    "ore_days_badge",
    "raid_bonus_attacks",
    "war_res_win",
    "war_res_tie",
    "lib_filter",
    "lib_filter_count",
    "lib_region_cn",
    "lib_region_global",
    "lib_pro_badge",
    "lib_pro_short",
    "lib_has_video",
    "lib_video_pill",
    "lib_video_short",
    "lib_purpose_hybrid",
    "lib_style_hybrid",
    "lib_style_spam",
    "lib_style_smash",
    "unknown_item_label_name",
}

ALLOW_SAME_CORE_AS_EN = {
    "goblinPlus",
    "goblinTag",
    "potionAddPill",
    "actionUnknown",
    "actionBoostAdd",
    "warAlertChipRem",
    "warAlertChipRemTime",
    "raidAlertChip",
    "helperWorkingFmt",
    "helperCooldownFmt",
    "syncSummaryGoblinLab",
    "dayUnit",
    "hourUnit",
    "minUnit",
    "secUnit",
    "thShortFmt",
    "bhShortFmt",
    "villageNumberedFmt",
    "datePattern",
    "finishPattern",
}

PRINTF_RE = re.compile(r"%(\d+\$)?[-+# 0,(]*\d*(\.\d+)?[sdxfc%]")
CURLY_RE = re.compile(r"\{([a-zA-Z0-9_]+)\}")


def printf_specs(s: str) -> list[str]:
    return sorted(m.group(0) for m in PRINTF_RE.finditer(s) if m.group(0) != "%%")


def curly_specs(s: str) -> list[str]:
    return sorted(CURLY_RE.findall(s))


def android_escape(text: str) -> str:
    return (
        text.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"', '\\"')
        .replace("'", "\\'")
        .replace("\n", "\\n")
    )


def load_locale(file_code: str) -> dict:
    path = UI_DIR / f"{file_code}.json"
    if not path.is_file():
        raise FileNotFoundError(f"Missing locale file: {path}")
    return json.loads(path.read_text(encoding="utf-8"))


def validate_and_compile(write_files: bool) -> list[str]:
    errors: list[str] = []
    terms = json.loads((ASSETS_I18N / "game_terms.json").read_text(encoding="utf-8"))
    en_data = load_locale("en")
    en_ui: dict[str, str] = en_data["ui"]
    en_core: dict[str, str] = en_data["core"]

    core_bundle_out: dict[str, dict[str, str]] = {}

    for coc_code, android_qual, file_code in LOCALES_META:
        data = load_locale(file_code)
        ui: dict[str, str] = data.get("ui", {})
        core: dict[str, str] = data.get("core", {})
        t = terms.get(coc_code, {})

        # 1. Check UI keys
        missing_ui = [k for k in en_ui if k not in ui]
        extra_ui = [k for k in ui if k not in en_ui]
        if missing_ui:
            errors.append(f"[{coc_code}] Missing {len(missing_ui)} UI keys: {missing_ui[:10]}")
        if extra_ui:
            errors.append(f"[{coc_code}] Extra {len(extra_ui)} UI keys: {extra_ui[:10]}")

        rendered_ui: dict[str, str] = {}
        for k, en_raw in en_ui.items():
            if k not in ui:
                continue
            val = ui[k]
            if not isinstance(val, str) or not val.strip():
                errors.append(f"[{coc_code}] Empty UI key '{k}'")
                continue
            try:
                rendered = val.format(**t)
                en_rendered = en_raw.format(**terms["EN"])
            except KeyError as exc:
                errors.append(f"[{coc_code}] Unknown term placeholder {exc} in UI key '{k}'")
                continue
            if printf_specs(rendered) != printf_specs(en_rendered):
                errors.append(
                    f"[{coc_code}] Printf mismatch in UI key '{k}': "
                    f"{printf_specs(rendered)} vs EN {printf_specs(en_rendered)}"
                )
            if coc_code != "EN" and k not in ALLOW_SAME_AS_EN and rendered == en_rendered:
                errors.append(f"[{coc_code}] Untranslated UI key '{k}' == EN: {rendered!r}")
            rendered_ui[k] = rendered

        # 2. Check Core keys
        missing_core = [k for k in en_core if k not in core]
        extra_core = [k for k in core if k not in en_core]
        if missing_core:
            errors.append(f"[{coc_code}] Missing {len(missing_core)} core keys: {missing_core[:10]}")
        if extra_core:
            errors.append(f"[{coc_code}] Extra {len(extra_core)} core keys: {extra_core[:10]}")

        rendered_core: dict[str, str] = {}
        for k, en_raw in en_core.items():
            if k not in core:
                continue
            val = core[k]
            if not isinstance(val, str) or not val.strip():
                errors.append(f"[{coc_code}] Empty core key '{k}'")
                continue
            # Core strings may contain runtime placeholders like {n}, {job}, {clock}, {ago}, etc.
            # Expand known {term:...} or direct official game term keys if present in terms["EN"]
            expanded = val
            en_expanded = en_raw
            for term_k, term_v in t.items():
                expanded = expanded.replace("{" + term_k + "}", term_v)
            for term_k, term_v in terms["EN"].items():
                en_expanded = en_expanded.replace("{" + term_k + "}", term_v)

            if curly_specs(expanded) != curly_specs(en_expanded):
                errors.append(
                    f"[{coc_code}] Placeholder mismatch in core key '{k}': "
                    f"{curly_specs(expanded)} vs EN {curly_specs(en_expanded)}"
                )
            if coc_code != "EN" and k not in ALLOW_SAME_CORE_AS_EN and expanded == en_expanded:
                errors.append(f"[{coc_code}] Untranslated core key '{k}' == EN: {expanded!r}")
            rendered_core[k] = expanded

        core_bundle_out[coc_code] = rendered_core

        if write_files and not errors:
            folder = RES_DIR / ("values" if not android_qual else f"values-{android_qual}")
            folder.mkdir(parents=True, exist_ok=True)
            lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
            for k in en_ui:
                lines.append(f'    <string name="{k}">{android_escape(rendered_ui[k])}</string>')
            lines.append("</resources>")
            xml_text = "\n".join(lines) + "\n"
            ET.fromstring(xml_text)
            (folder / "strings.xml").write_text(xml_text, encoding="utf-8")

    if write_files and not errors:
        (ASSETS_I18N / "core_strings.json").write_text(
            json.dumps(core_bundle_out, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )

    return errors


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="Validate only without writing files")
    args = parser.parse_args()

    errors = validate_and_compile(write_files=not args.check)
    if errors:
        for e in errors:
            print("ERROR:", e, file=sys.stderr)
        print(f"Validation failed with {len(errors)} error(s).", file=sys.stderr)
        return 1

    action = "Checked" if args.check else "Compiled"
    en_data = load_locale("en")
    print(
        f"{action} {len(LOCALES_META)}/22 locales cleanly: "
        f"{len(en_data['ui'])} UI keys + {len(en_data['core'])} core keys each, 0 errors."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
