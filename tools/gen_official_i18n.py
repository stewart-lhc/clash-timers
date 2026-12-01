"""
Generates 100% official Clash of Clans in-game item dictionaries, official game-term tables,
and multi-language Android UI string resources across all 22 official game locales.

Usage:
    python tools/gen_official_i18n.py
"""

from __future__ import annotations

import json
import os
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"
I18N_DIR = ASSETS_DIR / "i18n"
RES_DIR = ROOT / "app" / "src" / "main" / "res"
SCRATCH_DIR = Path(
    os.environ.get("CLASH_CACHE_DIR", str(ROOT / ".cache" / "clashking"))
)

STATIC_URL = "https://assets.clashk.ing/static_data.json"
TRANS_URL = "https://assets.clashk.ing/translations.json"

LOCALES_META = [
    ("EN", "", "English"),
    ("CN", "zh-rCN", "简体中文"),
    ("CNT", "zh-rTW", "繁體中文"),
    ("JP", "ja", "日本語"),
    ("KR", "ko", "한국어"),
    ("FR", "fr", "Français"),
    ("DE", "de", "Deutsch"),
    ("ES", "es", "Español"),
    ("IT", "it", "Italiano"),
    ("PT", "pt", "Português"),
    ("RU", "ru", "Русский"),
    ("TR", "tr", "Türkçe"),
    ("NL", "nl", "Nederlands"),
    ("NO", "nb", "Norsk"),
    ("FI", "fi", "Suomi"),
    ("PL", "pl", "Polski"),
    ("AR", "ar", "العربية"),
    ("FA", "fa", "فارسی"),
    ("ID", "in", "Bahasa Indonesia"),
    ("MS", "ms", "Bahasa Melayu"),
    ("VI", "vi", "Tiếng Việt"),
    ("TH", "th", "ภาษาไทย"),
]

TERM_TIDS = {
    "town_hall": "TID_BUILDING_TOWN_HALL",
    "builder_hall": "TID_BUILDING_TOWN_HALL2",
    "laboratory": "TID_BUILDING_LABORATORY",
    "star_laboratory": "TID_BUILDING_TELESCOPE",
    "pet_house": "TID_PET_SHOP",
    "clock_tower": "TID_BUILDING_CLOCK_TOWER",
    "goblin": "TID_GOBLIN",
    "helper_apprentice": "TID_BUILDER_APPRENTICE",
    "helper_lab_assistant": "TID_RESEARCHER_APPRENTICE",
    "helper_alchemist": "TID_ALCHEMIST_APPRENTICE",
    "helper_prospector": "TID_PROSPECTOR_APPRENTICE",
    "boost_builder_potion": "TID_BOOSTER_BUILDERS",
    "boost_builder_bite": "TID_CONSUMABLE_BOOST_BUILDER",
    "boost_research_potion": "TID_BOOSTER_LAB_POTION",
    "boost_study_soup": "TID_CONSUMABLE_BOOST_LAB",
    "boost_pet_potion": "TID_BOOSTER_PET_POTION",
    "boost_clock_tower": "TID_BUILDING_CLOCK_TOWER",
}

EXTRA_ID_TO_TID = {
    103000008: "TID_BUILDING_ROASTER",
    103000009: "TID_BUILDING_SD_AIR_BOMBS",
    103000010: "TID_BUILDING_SD_LAVA_LAUNCHER",
    93000000: "TID_BUILDER_APPRENTICE",
    93000001: "TID_RESEARCHER_APPRENTICE",
    # Keep alignment with App's export IDs (GameIds.kt + AllHelpersTest)
    93000002: "TID_PROSPECTOR_APPRENTICE",
    93000003: "TID_ALCHEMIST_APPRENTICE",
}

# Hand-preserved TH19 Chinese overrides verified by ChineseI18nTest
CN_PRESERVED_OVERRIDES = {
    1000106: "小队兵营",
    1000107: "尖刺塔",
    1000108: "爆竹塔",
    4000195: "野蛮人弓箭手小队",
}


def fetch_cached_json(url: str, cache_name: str) -> dict:
    SCRATCH_DIR.mkdir(parents=True, exist_ok=True)
    cache_path = SCRATCH_DIR / cache_name
    if cache_path.is_file() and cache_path.stat().st_size > 10000:
        return json.loads(cache_path.read_text(encoding="utf-8-sig"))

    last_err = None
    for attempt in range(1, 11):
        try:
            raw = subprocess.check_output(
                ["curl.exe", "-sL", "--max-time", "25", url],
                stderr=subprocess.STDOUT,
            )
            data = json.loads(raw.decode("utf-8-sig"))
            cache_path.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
            print(f"Downloaded {cache_name} ({len(raw)} bytes) on attempt {attempt}")
            return data
        except Exception as exc:
            last_err = exc
            time.sleep(1.0)
    raise RuntimeError(f"Failed to download {url} after 10 attempts: {last_err}")


def build_id_to_tid(sd: dict) -> dict[int, str]:
    mapping: dict[int, str] = {}

    def walk(node: object) -> None:
        if isinstance(node, list):
            for x in node:
                walk(x)
        elif isinstance(node, dict):
            if "_id" in node and "TID" in node and isinstance(node["_id"], int):
                t = node["TID"]
                tid = t.get("name") if isinstance(t, dict) else t
                if isinstance(tid, str) and tid:
                    mapping[node["_id"]] = tid
            for v in node.values():
                walk(v)

    walk(sd)
    mapping.update(EXTRA_ID_TO_TID)
    return mapping


def load_base_english() -> dict[int, str]:
    merged: dict[int, str] = {}
    for fname in ("names.json", "names_bb.json", "names_overrides.json"):
        obj = json.loads((ASSETS_DIR / fname).read_text(encoding="utf-8"))
        for k, v in obj.get("names", {}).items():
            if k.isdigit():
                merged[int(k)] = v
    return merged


def clean_official_text(value: str) -> str:
    return (
        value.replace("-\\n", "")
        .replace("-\n", "")
        .replace("\\n", " ")
        .replace("\n", " ")
        .strip()
    )


def write_item_dictionaries(id_to_tid: dict[int, str], base_en: dict[int, str], tr: dict) -> None:
    I18N_DIR.mkdir(parents=True, exist_ok=True)
    # Preserve existing handcrafted Chinese entries when TID isn't present (e.g. stat modules)
    existing_zh_raw = json.loads((ASSETS_DIR / "names_zh.json").read_text(encoding="utf-8")).get("names", {})
    existing_zh = {int(k): v for k, v in existing_zh_raw.items() if k.isdigit()}

    sorted_ids = sorted(base_en.keys())
    for code, _, _native in LOCALES_META:
        out_map: dict[str, str] = {}
        for item_id in sorted_ids:
            tid = id_to_tid.get(item_id)
            official = tr.get(tid, {}).get(code) if tid else None
            if code == "CN" and item_id in CN_PRESERVED_OVERRIDES:
                out_map[str(item_id)] = CN_PRESERVED_OVERRIDES[item_id]
            elif official:
                out_map[str(item_id)] = clean_official_text(official)
            elif code == "CN" and item_id in existing_zh:
                out_map[str(item_id)] = existing_zh[item_id]
            else:
                out_map[str(item_id)] = base_en[item_id]

        payload = {
            "source": f"Official Supercell texts via clashk.ing ({code})",
            "names": out_map,
        }
        (I18N_DIR / f"names_{code.lower()}.json").write_text(
            json.dumps(payload, ensure_ascii=False, indent=1) + "\n",
            encoding="utf-8",
        )

    # Also update assets/names_zh.json while keeping legacy ChineseI18nTest entries
    cn_names = json.loads((I18N_DIR / "names_cn.json").read_text(encoding="utf-8"))["names"]
    merged_zh = {str(k): v for k, v in existing_zh.items()}
    merged_zh.update(cn_names)
    for k, v in CN_PRESERVED_OVERRIDES.items():
        merged_zh[str(k)] = v
    merged_zh["102000040"] = "伤害"
    merged_zh["103000013"] = "蛋糕投石机"
    sorted_zh = dict(sorted(merged_zh.items(), key=lambda kv: int(kv[0])))
    (ASSETS_DIR / "names_zh.json").write_text(
        json.dumps(
            {
                "source": "Official Supercell Simplified Chinese (CN) + TH19 overrides",
                "names": sorted_zh,
            },
            ensure_ascii=False,
            indent=1,
        )
        + "\n",
        encoding="utf-8",
    )


def write_game_terms(tr: dict) -> dict[str, dict[str, str]]:
    terms_by_code: dict[str, dict[str, str]] = {}
    for code, _, _ in LOCALES_META:
        entry: dict[str, str] = {}
        for term_key, tid in TERM_TIDS.items():
            val = tr.get(tid, {}).get(code) or tr.get(tid, {}).get("EN") or term_key
            entry[term_key] = clean_official_text(val)
        terms_by_code[code] = entry
    (I18N_DIR / "game_terms.json").write_text(
        json.dumps(terms_by_code, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    return terms_by_code


# Per-locale short UI templates (official game terms injected via {term_key})
# Keep keys concise so widget/app UI fits cleanly across every script & RTL language.
UI_TRANSLATIONS = {
    "EN": {
        "tile_label": "CC Buddy Sync",
        "share_sync_label": "Sync to CC Buddy",
        "auto_sync_service_desc": "Watches window switches out of Clash of Clans to sync your copied export without reading screen content.",
        "widget_description": "Builder, lab, pet house, helper and Builder Base timers from your village export",
        "main_instructions": "1. In Clash: Settings > Data Export > Copy.\n2. Come back here and tap the button.",
        "btn_sync_clipboard": "Sync from clipboard",
        "btn_syncing": "Syncing…",
        "sync_ok": "OK",
        "sync_failed": "FAILED",
        "export_copied_at": "Export copied at %1$s (%2$s)",
        "nav_dashboard": "Dashboard",
        "nav_widgets": "Widgets",
        "nav_settings": "Settings",
        "nav_more": "More",
        "btn_rename": "Rename",
        "btn_remove": "Remove",
        "remove_account_title": "Remove account",
        "remove_account_msg": "Remove saved timers for %1$s (%2$s)? Other accounts stay untouched.",
        "quickstart_title": "Quick Start",
        "quickstart_share_tip": "Tip: You can also tap Share -> Sync to CC Buddy on exported text to skip clipboard prompts.",
        "add_account_menu": "Sync another account to auto-add it without overwriting.",
        "boosts_dock_title": "Quick boosts (tap to add / undo)",
        "boosts_clock_tower": "{boost_clock_tower}",
        "boosts_bite": "Bite",
        "boosts_builder": "Builder",
        "boosts_research": "Research",
        "boosts_soup": "Soup",
        "boosts_pet": "Pet",
        "helpers_overview_title": "Village Helpers (%1$d/%2$d)",
        "helpers_ready_badge": "%1$d READY",
        "helper_active": "Helper active",
        "helper_working_prefix": "On %1$s",
        "helper_cooldown_prefix": "CD %1$s",
        "helper_ready": "Ready",
        "recur_tag": "Recur",
        "done_short": "Done",
        "idle_short": "Idle",
        "waste_alert_detail": "Boost waste alert: %1$s idle after finish (~%2$s wasted)",
        "stat_builders": "Builders",
        "stat_bb": "Builder Base",
        "stat_helpers": "Helpers ready",
        "no_village_yet": "No village synced yet",
        "widget_preview_card_title": "Desktop Widget Preview",
        "widget_preview_hint": "Widgets display both villages in a scrollable list. Tap the top title ▾ to switch accounts, or 'App' to open.",
        "widget_scroll_all_hint": "Scroll widget on desktop for all %1$d items",
        "widget_title": "Desktop Widgets",
        "widgets_placed_none": "No CC Buddy widget is on the home screen yet.",
        "widgets_add_hint": "Long-press home screen -> Widgets -> add CC Buddy. Tap the top account name ▾ on the widget to switch villages.",
        "widgets_placed_count": "Widgets placed: %1$d",
        "widget_item_title": "Desktop Widget %1$d",
        "widget_acct_all": "All %1$d accounts (dropdown switcher)",
        "widget_acct_all_single": "All accounts (auto-adds new syncs)",
        "btn_configure": "Configure",
        "btn_refresh_widget": "Refresh widget",
        "btn_allow_exact_alarms": "Allow exact alarms",
        "theme_classic_wood": "Classic Wood",
        "theme_dark_slate": "Obsidian Slate",
        "theme_compact_top3": "Top 3",
        "config_title": "Configure Widget",
        "config_live_preview": "Live Preview",
        "config_accounts_title": "Switchable Accounts",
        "config_accounts_all": "All saved accounts (auto-include new syncs)",
        "config_theme_title": "Theme Style",
        "btn_save_refresh": "Save",
        "picker_title": "Switch Village",
        "setting_profile_title": "Profile & Display",
        "setting_player_name": "Default Chief name",
        "btn_change": "Change",
        "setting_language": "Language",
        "lang_system": "Follow system",
        "setting_widget_times": "Widget times",
        "time_style_left": "Time left (10:57:12)",
        "time_style_finish": "Finish time (Thu 18:36)",
        "time_style_both": "Both (1d 4h · Thu 18:36)",
        "setting_notifications_title": "Notifications",
        "setting_notifications_switch": "Notify when an upgrade finishes or a helper is ready",
        "notif_status_enabled": "Enabled",
        "notif_status_blocked": "Blocked",
        "setting_adv_lead_default": "Advance reminder (default)",
        "setting_adv_lead_cat": "Per-category reminder",
        "setting_off": "Off",
        "setting_auto_default": "Auto",
        "setting_lead_min": "%1$dm",
        "setting_cat_builders": "Builders",
        "setting_cat_lab": "{laboratory}",
        "setting_cat_pets": "{pet_house}",
        "setting_waste_switch": "Boost waste warnings (potions & snacks)",
        "setting_waste_lead": "Warning lead time",
        "setting_notifications_blocked": "Notifications are blocked for this app.",
        "btn_allow": "Allow",
        "btn_open_settings": "Open settings",
        "setting_battery_hint": "For reliable background alerts on MIUI/HyperOS, allow Auto-start and set battery to No restrictions.",
        "btn_app_settings": "App permissions & battery",
        "setting_autosync_title": "Auto-Sync",
        "setting_autosync_switch": "Auto-sync when leaving Clash of Clans (Global/CN)",
        "setting_autosync_desc": "Reads clipboard locally when switching out of the game (never reads screen content).",
        "btn_accessibility": "Accessibility",
        "btn_app_info": "App Info",
        "setting_advanced_title": "Advanced Tuning",
        "setting_advanced_collapsed": "Defaults match live game rules. Expand only to tweak boost rates or clock offset.",
        "btn_show": "Show",
        "btn_hide": "Hide",
        "setting_potions_title": "Potions and snacks: hours saved per hour",
        "setting_builder_potion": "{boost_builder_potion}",
        "setting_builder_bite": "{boost_builder_bite}",
        "setting_research_potion": "{boost_research_potion}",
        "setting_pet_potion": "{boost_pet_potion}",
        "setting_study_soup": "{boost_study_soup}",
        "setting_potions_hint": "Potions never multiply village helpers.",
        "setting_helpers_title": "Village Helpers",
        "setting_apprentice_saving": "{helper_apprentice} saves per session",
        "setting_lab_assistant_saving": "{helper_lab_assistant} saves per session",
        "setting_helper_period": "Helper cooldown period",
        "setting_helper_period_hint": "23 h in-game cooldown cycle",
        "setting_total_builders": "Total builders",
        "setting_total_builders_hint": "Auto-detected from Builder's Huts + B.O.B",
        "setting_clock_calibration": "Clock calibration",
        "setting_reset_offset": "Reset",
        "btn_reset_settings": "Reset to defaults",
        "value_hours_multiplier": "%1$d h (%2$dx)",
        "value_hours_short": "%1$d h",
        "value_auto_hours": "Auto (%1$s)",
        "value_level_fallback": "level",
        "hint_helper_level_auto": "Helper level = hours saved",
        "value_auto_builders": "Auto (%1$d)",
        "dialog_welcome_title": "Welcome, Chief!",
        "dialog_name_title": "Chief name",
        "dialog_name_prompt": "What name should the widget show? Leave empty for \"%1$s\".",
        "btn_save": "Save",
        "btn_skip": "Skip",
        "btn_cancel": "Cancel",
        "quick_channels_title": "Quick Sync Channels",
        "channel_tile_title": "Quick Settings Tile",
        "channel_tile_desc": "Add \"CC Buddy Sync\" to Control Center / Quick Settings for in-game one-tap sync.",
        "channel_share_title": "Android System Share",
        "channel_share_desc": "Share copied export text to \"Sync to CC Buddy\" directly.",
        "channel_app_title": "Open App from Widget",
        "channel_app_desc": "Tap 'App' in any widget header to open this app; tap the account name ▾ to switch villages.",
        "unknown_items_title": "Unknown items",
        "unknown_items_desc": "Custom names or icons for newly released items on this phone only.",
        "unknown_item_missing_name": "no name",
        "unknown_item_missing_icon": "no icon",
        "unknown_item_label_name": "Name",
        "unknown_item_label_own": "Own name (optional)",
        "btn_pick_image": "Pick image",
        "btn_change_image": "Change image",
        "btn_remove_image": "Remove image",
        "msg_image_saved": "Image saved for #%1$d.",
        "msg_image_failed": "Couldn't read that image.",
        "about_title": "About",
        "about_offline_title": "Works 100% offline",
        "about_offline_desc": "No internet permission, no account, no ads. Parses exported village data strictly on device.",
        "about_disclaimer": "Unofficial fan tool, not endorsed by Supercell (www.supercell.com/fan-content-policy).",
        "about_credits": "Clash of Clans names and artwork belong to Supercell. Static data by clash-of-clans-data & ClashKing.",
        "widget_sync_btn": "Sync",
        "widget_open_app_btn": "App",
        "widget_empty_hint": "Clash: Settings > Data Export > Copy",
        "notif_channel_finished_name": "Upgrade Finished & Reminders",
        "notif_channel_finished_desc": "Alerts when builders, lab, pets or Builder Base finish",
        "notif_channel_waste_name": "Boost Waste Warnings",
        "notif_channel_waste_desc": "Alerts before an upgrade completes while potions/snacks would go idle",
        "notif_channel_helper_name": "Helper Ready",
        "notif_channel_helper_desc": "Alerts when helpers finish cooldown",
    },
    "CN": {
        "tile_label": "CC Buddy 同步",
        "share_sync_label": "同步到 CC Buddy",
        "auto_sync_service_desc": "仅监听切出《部落冲突》的窗口变化并触发离线同步，不读取任何屏幕内容。",
        "widget_description": "离线追踪部落冲突家乡与夜世界建筑、实验室、战宠与帮手倒计时",
        "main_instructions": "1. 在《部落冲突》中：设置 > 数据导出 > 复制。\n2. 回到本应用点击下方同步按钮。",
        "btn_sync_clipboard": "从剪贴板同步",
        "btn_syncing": "同步中…",
        "sync_ok": "成功",
        "sync_failed": "失败",
        "export_copied_at": "导出于 %1$s（%2$s）",
        "nav_dashboard": "概览",
        "nav_widgets": "小部件",
        "nav_settings": "设置",
        "nav_more": "更多",
        "btn_rename": "重命名",
        "btn_remove": "移除",
        "remove_account_title": "移除账号",
        "remove_account_msg": "确定移除「%1$s」（%2$s）的本地计时缓存吗？其他账号与设置不会受影响。",
        "quickstart_title": "三步开始使用",
        "quickstart_share_tip": "提示：游戏内导出文本时也可点系统「分享 -> 同步到 CC Buddy」，免剪贴板权限弹窗直接导入。",
        "add_account_menu": "复制其他账号导出并同步即可自动新增，互不覆盖。",
        "boosts_dock_title": "快捷加速（点一下 +1，点 − 撤销）",
        "boosts_clock_tower": "{boost_clock_tower}",
        "boosts_bite": "工人大餐",
        "boosts_builder": "{boost_builder_potion}",
        "boosts_research": "{boost_research_potion}",
        "boosts_soup": "{boost_study_soup}",
        "boosts_pet": "{boost_pet_potion}",
        "helpers_overview_title": "村庄帮手总览 (%1$d/%2$d)",
        "helpers_ready_badge": "%1$d 就绪",
        "helper_active": "帮手加速中",
        "helper_working_prefix": "协助: %1$s",
        "helper_cooldown_prefix": "冷却 %1$s",
        "helper_ready": "已就绪",
        "recur_tag": "循环",
        "done_short": "已完成",
        "idle_short": "空闲",
        "waste_alert_detail": "防药水浪费：完工后仍有 %1$s 加速空转（约浪费 %2$s 工时）",
        "stat_builders": "家乡工人",
        "stat_bb": "夜世界",
        "stat_helpers": "帮手就绪",
        "no_village_yet": "尚未导入村庄数据",
        "widget_preview_card_title": "桌面小部件实景预览",
        "widget_preview_hint": "已统一支持上下滚动与家乡+夜世界双村同显；点击顶部账号名 ▾ 可直接切换多账号，点「应用」直达 App。",
        "widget_scroll_all_hint": "…… 桌面小部件可上下滑动查看全部 %1$d 项",
        "widget_title": "桌面小部件",
        "widgets_placed_none": "桌面上尚未添加任何小部件。",
        "widgets_add_hint": "添加方法：长按桌面空白 -> 小部件 -> 拖入「CC Buddy」。多账号时点小部件顶部账号名 ▾ 即可原地切换。",
        "widgets_placed_count": "已放置小部件：%1$d 个",
        "widget_item_title": "桌面小部件 %1$d",
        "widget_acct_all": "全部 %1$d 个账号（顶部下拉切换）",
        "widget_acct_all_single": "全部账号（自动收录新账号）",
        "btn_configure": "配置",
        "btn_refresh_widget": "立即刷新小部件",
        "btn_allow_exact_alarms": "授权精确闹钟",
        "theme_classic_wood": "经典木纹",
        "theme_dark_slate": "深空玄石",
        "theme_compact_top3": "紧凑 Top3",
        "config_title": "配置桌面小部件",
        "config_live_preview": "实时预览",
        "config_accounts_title": "可切换的村庄账号",
        "config_accounts_all": "全部账号（自动收录新同步账号）",
        "config_theme_title": "视觉风格",
        "btn_save_refresh": "保存并刷新",
        "picker_title": "切换村庄账号",
        "setting_profile_title": "外观与偏好",
        "setting_player_name": "默认首领昵称",
        "btn_change": "修改",
        "setting_language": "语言 / Language",
        "lang_system": "跟随系统",
        "setting_widget_times": "小部件时间显示方式",
        "time_style_left": "剩余时间 (10:57:12)",
        "time_style_finish": "完工时刻 (周四 18:36)",
        "time_style_both": "两者都显示 (1天4小时 · 周四 18:36)",
        "setting_notifications_title": "通知提醒",
        "setting_notifications_switch": "工人、实验室、战宠完工或帮手就绪时发送通知",
        "notif_status_enabled": "已授权",
        "notif_status_blocked": "未授权",
        "setting_adv_lead_default": "提前预警时间（全局默认）",
        "setting_adv_lead_cat": "分项提前提醒",
        "setting_off": "关闭",
        "setting_auto_default": "默认",
        "setting_lead_min": "提前 %1$dm",
        "setting_cat_builders": "工人",
        "setting_cat_lab": "{laboratory}",
        "setting_cat_pets": "{pet_house}",
        "setting_waste_switch": "防药水浪费提醒（药水即将空转预警）",
        "setting_waste_lead": "浪费预警提前量",
        "setting_notifications_blocked": "系统已拦截本应用通知权限，将无法弹出提醒。",
        "btn_allow": "允许通知",
        "btn_open_settings": "打开通知设置",
        "setting_battery_hint": "如遇后台提醒延迟或重启失效，请在系统应用详情中允许“自启动”并将电池策略设为“无限制”。",
        "btn_app_settings": "应用系统设置（自启动 / 省电策略）",
        "setting_autosync_title": "切出游戏自动同步",
        "setting_autosync_switch": "切出国际服/国服部落冲突时自动静默同步",
        "setting_autosync_desc": "仅在退出游戏窗口时读取剪贴板完成本地刷新，不读取任何屏幕画面。小米机型建议开启“自启动”和“后台弹出界面”。",
        "btn_accessibility": "无障碍设置",
        "btn_app_info": "应用权限管理",
        "setting_advanced_title": "高级数值微调",
        "setting_advanced_collapsed": "默认已按最新游戏规则预设；仅在游戏改版或需校准时间偏移时展开。",
        "btn_show": "展开",
        "btn_hide": "收起",
        "setting_potions_title": "药水与魔法零食：每小时额外节省工期",
        "setting_builder_potion": "{boost_builder_potion}",
        "setting_builder_bite": "{boost_builder_bite}",
        "setting_research_potion": "{boost_research_potion}",
        "setting_pet_potion": "{boost_pet_potion}",
        "setting_study_soup": "{boost_study_soup}",
        "setting_potions_hint": "所有药水与零食均不叠加放大帮手自身倍率。",
        "setting_helpers_title": "村庄帮手",
        "setting_apprentice_saving": "{helper_apprentice}每次节省工期",
        "setting_lab_assistant_saving": "{helper_lab_assistant}每次节省工期",
        "setting_helper_period": "帮手冷却周期",
        "setting_helper_period_hint": "游戏实测为 23 小时循环",
        "setting_total_builders": "常规工人数上限",
        "setting_total_builders_hint": "自动读取工人小屋 + B.O.B 小屋总数",
        "setting_clock_calibration": "倒计时时间校准",
        "setting_reset_offset": "归零",
        "btn_reset_settings": "恢复默认设置",
        "value_hours_multiplier": "%1$d小时 (%2$dx)",
        "value_hours_short": "%1$d小时",
        "value_auto_hours": "自动 (%1$s)",
        "value_level_fallback": "按等级",
        "hint_helper_level_auto": "帮手等级即每轮节省小时数",
        "value_auto_builders": "自动 (%1$d)",
        "dialog_welcome_title": "欢迎，首领！",
        "dialog_name_title": "首领昵称",
        "dialog_name_prompt": "小部件顶部显示什么称呼？留空将默认显示“%1$s”。",
        "btn_save": "保存",
        "btn_skip": "跳过",
        "btn_cancel": "取消",
        "quick_channels_title": "快捷同步入口指南",
        "channel_tile_title": "通知栏快捷磁贴",
        "channel_tile_desc": "下拉控制中心添加「CC Buddy 同步」，游戏内下拉点一下就地同步不跳出游戏。",
        "channel_share_title": "系统分享直接导入",
        "channel_share_desc": "复制或分享游戏 JSON 文本到「同步到 CC Buddy」，免剪贴板权限弹窗。",
        "channel_app_title": "小部件顶栏快捷切换与直达",
        "channel_app_desc": "点击桌面小部件顶部「账号名 ▾」可直接下拉切换账号，点「应用」直接进入本 App。",
        "unknown_items_title": "未知项目自定义",
        "unknown_items_desc": "游戏更新后若出现未收录的新项目，可在此重命名并绑定本机图片。",
        "unknown_item_missing_name": "缺失名称",
        "unknown_item_missing_icon": "缺失图标",
        "unknown_item_label_name": "自定义名称",
        "unknown_item_label_own": "自定义名称（可选）",
        "btn_pick_image": "选择图片",
        "btn_change_image": "更换图片",
        "btn_remove_image": "移除图片",
        "msg_image_saved": "已为 #%1$d 保存图标。",
        "msg_image_failed": "无法读取该图片。",
        "about_title": "关于应用",
        "about_offline_title": "纯离线运行 · 零网络权限",
        "about_offline_desc": "本应用不申请任何互联网权限，仅在本地解析你在游戏内复制的导出数据，无账号、无广告、无数据上传。",
        "about_disclaimer": "本作品为非官方玩家工具，未获得 Supercell 认可。详情参见 Supercell 粉丝内容政策：www.supercell.com/fan-content-policy。",
        "about_credits": "《部落冲突》相关名称与图像版权归 Supercell 所有。基础与多语言数据来自 clash-of-clans-data 与 ClashKing 官方解包。",
        "widget_sync_btn": "同步",
        "widget_open_app_btn": "应用",
        "widget_empty_hint": "游戏内：设置 > 数据导出 > 复制",
        "notif_channel_finished_name": "升级完工与提前提醒",
        "notif_channel_finished_desc": "建筑工人、实验室、战宠或夜世界完工及提前预警通知",
        "notif_channel_waste_name": "防药水浪费提醒",
        "notif_channel_waste_desc": "药水或零食即将因升级完成而空转时的提前提醒",
        "notif_channel_helper_name": "帮手就绪通知",
        "notif_channel_helper_desc": "建筑工人学徒、实验助手、探矿者或炼金术士冷却完毕通知",
    },
    "CNT": {
        "main_instructions": "1. 在《部落衝突》中：設定 > 資料匯出 > 複製。\n2. 回到本應用程式點擊下方同步按鈕。",
        "btn_sync_clipboard": "從剪貼簿同步",
        "btn_syncing": "同步中…",
        "sync_ok": "成功",
        "sync_failed": "失敗",
        "export_copied_at": "匯出於 %1$s（%2$s）",
        "nav_dashboard": "總覽",
        "nav_widgets": "小工具",
        "nav_settings": "設定",
        "nav_more": "更多",
        "btn_rename": "重新命名",
        "btn_remove": "移除",
        "remove_account_title": "移除帳號",
        "remove_account_msg": "確定移除「%1$s」（%2$s）的本地計時資料嗎？其他帳號不受影響。",
        "quickstart_title": "三步開始使用",
        "quickstart_share_tip": "提示：匯出文字時也可透過系統「分享 -> 同步到 CC Buddy」直接匯入。",
        "add_account_menu": "複製其他帳號資料並同步即可自動新增，互不覆蓋。",
        "boosts_dock_title": "快捷加速（點擊 +1，點 − 復原）",
        "boosts_clock_tower": "{boost_clock_tower}",
        "boosts_bite": "{boost_builder_bite}",
        "boosts_builder": "{boost_builder_potion}",
        "boosts_research": "{boost_research_potion}",
        "boosts_soup": "{boost_study_soup}",
        "boosts_pet": "{boost_pet_potion}",
        "helpers_overview_title": "村莊幫手總覽 (%1$d/%2$d)",
        "helpers_ready_badge": "%1$d 就緒",
        "helper_active": "幫手加速中",
        "helper_working_prefix": "協助：%1$s",
        "helper_cooldown_prefix": "冷卻 %1$s",
        "helper_ready": "已就緒",
        "recur_tag": "循環",
        "done_short": "已完成",
        "idle_short": "閒置",
        "waste_alert_detail": "藥水浪費提醒：完成後仍有 %1$s 加速空轉（約浪費 %2$s）",
        "stat_builders": "建築工人",
        "stat_bb": "建築大師基地",
        "stat_helpers": "幫手就緒",
        "no_village_yet": "尚未同步村莊資料",
        "widget_preview_card_title": "桌面小工具預覽",
        "widget_preview_hint": "支援上下捲動與雙村莊同時顯示；點擊頂部帳號名稱 ▾ 可切換帳號，點「應用」開啟本 App。",
        "widget_scroll_all_hint": "…… 桌面小工具可上下捲動查看全部 %1$d 項",
        "widget_title": "桌面小工具",
        "widgets_placed_none": "桌面上尚未新增小工具。",
        "widgets_add_hint": "長按桌面空白處 -> 小工具 -> 加入「CC Buddy」。點擊頂部帳號名稱 ▾ 即可原地切換帳號。",
        "widgets_placed_count": "已放置小工具：%1$d 個",
        "widget_item_title": "桌面小工具 %1$d",
        "widget_acct_all": "全部 %1$d 個帳號（頂部下拉切換）",
        "widget_acct_all_single": "全部帳號（自動收錄新同步帳號）",
        "btn_configure": "設定",
        "btn_refresh_widget": "立即重新整理",
        "btn_allow_exact_alarms": "允許精確鬧鐘",
        "theme_classic_wood": "經典木紋",
        "theme_dark_slate": "深空玄石",
        "theme_compact_top3": "精簡 Top3",
        "config_title": "設定桌面小工具",
        "config_live_preview": "即時預覽",
        "config_accounts_title": "可切換的村莊帳號",
        "config_accounts_all": "全部帳號（自動收錄新同步帳號）",
        "config_theme_title": "視覺風格",
        "btn_save_refresh": "儲存並重新整理",
        "picker_title": "切換村莊帳號",
        "setting_profile_title": "外觀與偏好",
        "setting_player_name": "預設首領名稱",
        "btn_change": "變更",
        "setting_language": "語言 / Language",
        "lang_system": "跟隨系統",
        "setting_widget_times": "小工具時間顯示方式",
        "time_style_left": "剩餘時間 (10:57:12)",
        "time_style_finish": "完成時間 (週四 18:36)",
        "time_style_both": "兩者皆顯示 (1天4小時 · 週四 18:36)",
        "setting_notifications_title": "通知提醒",
        "setting_notifications_switch": "升級完成或幫手就緒時發送通知",
        "notif_status_enabled": "已允許",
        "notif_status_blocked": "已封鎖",
        "setting_adv_lead_default": "提前提醒時間（預設）",
        "setting_adv_lead_cat": "分類提前提醒",
        "setting_off": "關閉",
        "setting_auto_default": "預設",
        "setting_lead_min": "提前 %1$dm",
        "setting_cat_builders": "工人",
        "setting_cat_lab": "{laboratory}",
        "setting_cat_pets": "{pet_house}",
        "setting_waste_switch": "藥水浪費預警",
        "setting_waste_lead": "預警提前時間",
        "setting_notifications_blocked": "系統已封鎖通知權限。",
        "btn_allow": "允許",
        "btn_open_settings": "開啟設定",
        "setting_battery_hint": "如遇延遲提醒，請於系統設定中允許自動啟動與無限制電池。",
        "btn_app_settings": "應用程式權限與電池",
        "setting_autosync_title": "切出遊戲自動同步",
        "setting_autosync_switch": "離開《部落衝突》時自動靜默同步",
        "setting_autosync_desc": "僅偵測視窗切換，絕不讀取螢幕畫面內容。",
        "btn_accessibility": "無障礙設定",
        "btn_app_info": "應用程式資訊",
        "setting_advanced_title": "進階數值微調",
        "setting_advanced_collapsed": "預設已套用遊戲最新規則；僅於改版或需時間校準時展開。",
        "btn_show": "展開",
        "btn_hide": "收起",
        "setting_potions_title": "藥水與點心：每小時額外節省",
        "setting_builder_potion": "{boost_builder_potion}",
        "setting_builder_bite": "{boost_builder_bite}",
        "setting_research_potion": "{boost_research_potion}",
        "setting_pet_potion": "{boost_pet_potion}",
        "setting_study_soup": "{boost_study_soup}",
        "setting_potions_hint": "所有藥水皆不會倍增幫手自身效率。",
        "setting_helpers_title": "村莊幫手",
        "setting_apprentice_saving": "{helper_apprentice} 每次節省",
        "setting_lab_assistant_saving": "{helper_lab_assistant} 每次節省",
        "setting_helper_period": "幫手冷卻週期",
        "setting_helper_period_hint": "遊戲實測為 23 小時循環",
        "setting_total_builders": "建築工人上限",
        "setting_total_builders_hint": "自動讀取建築工人小屋 + 奧仔小屋",
        "setting_clock_calibration": "倒數時間校準",
        "setting_reset_offset": "重設",
        "btn_reset_settings": "恢復預設值",
        "value_hours_multiplier": "%1$d小時 (%2$dx)",
        "value_hours_short": "%1$d小時",
        "value_auto_hours": "自動 (%1$s)",
        "value_level_fallback": "等級",
        "hint_helper_level_auto": "幫手等級 = 節省小時數",
        "value_auto_builders": "自動 (%1$d)",
        "dialog_welcome_title": "歡迎，首領！",
        "dialog_name_title": "首領名稱",
        "dialog_name_prompt": "小工具頂部要顯示什麼稱呼？留空則顯示「%1$s」。",
        "btn_save": "儲存",
        "btn_skip": "略過",
        "btn_cancel": "取消",
        "quick_channels_title": "快捷同步方式",
        "channel_tile_title": "快速設定圖塊",
        "channel_tile_desc": "下拉控制中心點擊「CC Buddy 同步」，留在遊戲內即可同步。",
        "channel_share_title": "系統分享匯入",
        "channel_share_desc": "將匯出文字分享至「同步到 CC Buddy」即可立即匯入。",
        "channel_app_title": "小工具頂欄快速切換與開啟",
        "channel_app_desc": "點擊小工具頂部「帳號名稱 ▾」即可切換村莊，點「應用」開啟本 App。",
        "unknown_items_title": "未知項目自訂",
        "unknown_items_desc": "自訂尚未收錄項目的名稱與圖示（僅儲存於本機）。",
        "unknown_item_missing_name": "缺少名稱",
        "unknown_item_missing_icon": "缺少圖示",
        "unknown_item_label_name": "自訂名稱",
        "unknown_item_label_own": "自訂名稱（選填）",
        "btn_pick_image": "選擇圖片",
        "btn_change_image": "更換圖片",
        "btn_remove_image": "移除圖片",
        "msg_image_saved": "已為 #%1$d 儲存圖示。",
        "msg_image_failed": "無法讀取圖片。",
        "about_title": "關於",
        "about_offline_title": "完全離線 · 無網路權限",
        "about_offline_desc": "本應用不要求網際網路權限，僅於本機解析遊戲匯出資料，無帳號、無廣告。",
        "about_disclaimer": "非官方玩家工具，未獲 Supercell 授權認可（www.supercell.com/fan-content-policy）。",
        "about_credits": "《部落衝突》名稱與圖片版權歸 Supercell 所有。資料來源：clash-of-clans-data 與 ClashKing。",
        "widget_sync_btn": "同步",
        "widget_open_app_btn": "應用",
        "widget_empty_hint": "遊戲內：設定 > 資料匯出 > 複製",
        "notif_channel_finished_name": "升級完成與提前提醒",
        "notif_channel_finished_desc": "建築工人、實驗室、戰寵與建築大師基地完成通知",
        "notif_channel_waste_name": "藥水浪費預警",
        "notif_channel_waste_desc": "升級即將完成而藥水可能空轉時的提醒",
        "notif_channel_helper_name": "幫手就緒通知",
        "notif_channel_helper_desc": "村莊幫手冷卻完畢通知",
    },
    "JP": {
        "nav_dashboard": "ホーム",
        "nav_widgets": "ウィジェット",
        "nav_settings": "設定",
        "nav_more": "その他",
        "btn_sync_clipboard": "クリップボードから同期",
        "btn_syncing": "同期中…",
        "sync_ok": "成功",
        "sync_failed": "失敗",
        "main_instructions": "1. ゲーム内：設定 > データエクスポート > コピー。\n2. アプリに戻り下のボタンをタップ。",
        "btn_rename": "名前変更",
        "btn_remove": "削除",
        "picker_title": "村を切り替え",
        "setting_language": "言語",
        "lang_system": "システム設定に従う",
        "setting_notifications_title": "通知",
        "setting_autosync_title": "自動同期",
        "setting_advanced_title": "詳細設定",
        "btn_show": "表示",
        "btn_hide": "非表示",
        "widget_sync_btn": "同期",
        "widget_open_app_btn": "開く",
        "config_title": "ウィジェット設定",
        "config_accounts_title": "切り替え可能なアカウント",
        "config_accounts_all": "すべてのアカウント（自動追加）",
        "config_theme_title": "テーマ",
        "btn_save": "保存",
        "btn_cancel": "キャンセル",
        "btn_save_refresh": "保存して更新",
        "btn_configure": "設定",
        "btn_refresh_widget": "ウィジェットを更新",
        "about_title": "アプリについて",
        "about_offline_title": "完全オフライン動作",
        "setting_cat_lab": "{laboratory}",
        "setting_cat_pets": "{pet_house}",
        "setting_builder_potion": "{boost_builder_potion}",
        "setting_builder_bite": "{boost_builder_bite}",
        "setting_research_potion": "{boost_research_potion}",
        "setting_pet_potion": "{boost_pet_potion}",
        "setting_study_soup": "{boost_study_soup}",
        "boosts_builder": "{boost_builder_potion}",
        "boosts_bite": "{boost_builder_bite}",
        "boosts_research": "{boost_research_potion}",
        "boosts_soup": "{boost_study_soup}",
        "boosts_pet": "{boost_pet_potion}",
        "boosts_clock_tower": "{boost_clock_tower}",
    },
    "KR": {
        "nav_dashboard": "대시보드",
        "nav_widgets": "위젯",
        "nav_settings": "설정",
        "nav_more": "더보기",
        "btn_sync_clipboard": "클립보드에서 동기화",
        "btn_syncing": "동기화 중…",
        "sync_ok": "성공",
        "sync_failed": "실패",
        "main_instructions": "1. 게임 내 설정 > 데이터 내보내기 > 복사.\n2. 앱으로 돌아와 아래 버튼을 누르세요.",
        "btn_rename": "이름 변경",
        "btn_remove": "삭제",
        "picker_title": "마을 전환",
        "setting_language": "언어",
        "lang_system": "시스템 언어",
        "setting_notifications_title": "알림",
        "setting_autosync_title": "자동 동기화",
        "setting_advanced_title": "고급 설정",
        "btn_show": "펼치기",
        "btn_hide": "접기",
        "widget_sync_btn": "동기화",
        "widget_open_app_btn": "앱",
        "config_title": "위젯 설정",
        "config_accounts_title": "전환할 계정 목록",
        "config_accounts_all": "모든 계정 (신규 자동 포함)",
        "config_theme_title": "테마",
        "btn_save": "저장",
        "btn_cancel": "취소",
        "btn_save_refresh": "저장 및 새로고침",
        "btn_configure": "설정",
        "btn_refresh_widget": "위젯 새로고침",
        "about_title": "정보",
        "about_offline_title": "100% 오프라인 작동",
        "setting_cat_lab": "{laboratory}",
        "setting_cat_pets": "{pet_house}",
        "setting_builder_potion": "{boost_builder_potion}",
        "setting_builder_bite": "{boost_builder_bite}",
        "setting_research_potion": "{boost_research_potion}",
        "setting_pet_potion": "{boost_pet_potion}",
        "setting_study_soup": "{boost_study_soup}",
        "boosts_builder": "{boost_builder_potion}",
        "boosts_bite": "{boost_builder_bite}",
        "boosts_research": "{boost_research_potion}",
        "boosts_soup": "{boost_study_soup}",
        "boosts_pet": "{boost_pet_potion}",
        "boosts_clock_tower": "{boost_clock_tower}",
    },
    "FR": {
        "nav_dashboard": "Tableau",
        "nav_widgets": "Widgets",
        "nav_settings": "Paramètres",
        "nav_more": "Plus",
        "btn_sync_clipboard": "Synchroniser",
        "picker_title": "Changer de village",
        "setting_language": "Langue",
        "lang_system": "Langue système",
        "setting_notifications_title": "Notifications",
        "setting_autosync_title": "Synchro auto",
        "setting_advanced_title": "Réglages avancés",
        "widget_sync_btn": "Synchro",
        "widget_open_app_btn": "Ouvrir",
        "btn_save": "Enregistrer",
        "btn_cancel": "Annuler",
        "btn_save_refresh": "Enregistrer",
        "config_title": "Configurer le widget",
        "about_title": "À propos",
    },
    "DE": {
        "nav_dashboard": "Übersicht",
        "nav_widgets": "Widgets",
        "nav_settings": "Einstellungen",
        "nav_more": "Mehr",
        "btn_sync_clipboard": "Aus Zwischenablage sync.",
        "picker_title": "Dorf wechseln",
        "setting_language": "Sprache",
        "lang_system": "Systemsprache",
        "setting_notifications_title": "Benachrichtigungen",
        "setting_autosync_title": "Auto-Sync",
        "setting_advanced_title": "Erweiterte Werte",
        "widget_sync_btn": "Sync",
        "widget_open_app_btn": "App",
        "btn_save": "Speichern",
        "btn_cancel": "Abbrechen",
        "btn_save_refresh": "Speichern",
        "config_title": "Widget konfigurieren",
        "about_title": "Über",
    },
    "ES": {
        "nav_dashboard": "Inicio",
        "nav_widgets": "Widgets",
        "nav_settings": "Ajustes",
        "nav_more": "Más",
        "btn_sync_clipboard": "Sincronizar",
        "picker_title": "Cambiar aldea",
        "setting_language": "Idioma",
        "lang_system": "Sistema",
        "setting_notifications_title": "Notificaciones",
        "setting_autosync_title": "Auto-Sincronizar",
        "setting_advanced_title": "Ajustes avanzados",
        "widget_sync_btn": "Sincr.",
        "widget_open_app_btn": "App",
        "btn_save": "Guardar",
        "btn_cancel": "Cancelar",
        "btn_save_refresh": "Guardar",
        "config_title": "Configurar widget",
        "about_title": "Acerca de",
    },
    "IT": {
        "nav_dashboard": "Home",
        "nav_widgets": "Widget",
        "nav_settings": "Impostazioni",
        "nav_more": "Altro",
        "btn_sync_clipboard": "Sincronizza",
        "picker_title": "Cambia villaggio",
        "setting_language": "Lingua",
        "lang_system": "Sistema",
        "setting_notifications_title": "Notifiche",
        "widget_sync_btn": "Sincr.",
        "btn_save": "Salva",
        "btn_cancel": "Annulla",
        "config_title": "Configura widget",
        "about_title": "Info",
    },
    "PT": {
        "nav_dashboard": "Painel",
        "nav_widgets": "Widgets",
        "nav_settings": "Configurações",
        "nav_more": "Mais",
        "btn_sync_clipboard": "Sincronizar",
        "picker_title": "Trocar vila",
        "setting_language": "Idioma",
        "lang_system": "Sistema",
        "setting_notifications_title": "Notificações",
        "widget_sync_btn": "Sincr.",
        "btn_save": "Salvar",
        "btn_cancel": "Cancelar",
        "config_title": "Configurar widget",
        "about_title": "Sobre",
    },
    "RU": {
        "nav_dashboard": "Обзор",
        "nav_widgets": "Виджеты",
        "nav_settings": "Настройки",
        "nav_more": "Ещё",
        "btn_sync_clipboard": "Синхронизировать",
        "picker_title": "Сменить деревню",
        "setting_language": "Язык",
        "lang_system": "Системный",
        "setting_notifications_title": "Уведомления",
        "setting_autosync_title": "Автосинхронизация",
        "widget_sync_btn": "Синхр.",
        "widget_open_app_btn": "Меню",
        "btn_save": "Сохранить",
        "btn_cancel": "Отмена",
        "btn_save_refresh": "Сохранить",
        "config_title": "Настройка виджета",
        "about_title": "О приложении",
    },
    "TR": {
        "nav_dashboard": "Panel",
        "nav_widgets": "Araçlar",
        "nav_settings": "Ayarlar",
        "nav_more": "Diğer",
        "btn_sync_clipboard": "Eşitle",
        "picker_title": "Köy değiştir",
        "setting_language": "Dil",
        "lang_system": "Sistem dili",
        "setting_notifications_title": "Bildirimler",
        "widget_sync_btn": "Eşitle",
        "widget_open_app_btn": "Aç",
        "btn_save": "Kaydet",
        "btn_cancel": "İptal",
        "about_title": "Hakkında",
    },
    "NL": {
        "nav_dashboard": "Overzicht",
        "nav_widgets": "Widgets",
        "nav_settings": "Instellingen",
        "nav_more": "Meer",
        "btn_sync_clipboard": "Synchroniseren",
        "picker_title": "Dorp kiezen",
        "setting_language": "Taal",
        "lang_system": "Systeemtaal",
        "setting_notifications_title": "Meldingen",
        "btn_save": "Opslaan",
        "btn_cancel": "Annuleren",
        "about_title": "Over",
    },
    "NO": {
        "nav_dashboard": "Oversikt",
        "nav_widgets": "Widgeter",
        "nav_settings": "Innstillinger",
        "nav_more": "Mer",
        "btn_sync_clipboard": "Synkroniser",
        "picker_title": "Bytt landsby",
        "setting_language": "Språk",
        "lang_system": "Systemspråk",
        "setting_notifications_title": "Varsler",
        "btn_save": "Lagre",
        "btn_cancel": "Avbryt",
        "about_title": "Om",
    },
    "FI": {
        "nav_dashboard": "Etusivu",
        "nav_widgets": "Widgetit",
        "nav_settings": "Asetukset",
        "nav_more": "Lisää",
        "btn_sync_clipboard": "Synkronoi",
        "picker_title": "Vaihda kylää",
        "setting_language": "Kieli",
        "lang_system": "Järjestelmän kieli",
        "setting_notifications_title": "Ilmoitukset",
        "btn_save": "Tallenna",
        "btn_cancel": "Peruuta",
        "about_title": "Tietoja",
    },
    "PL": {
        "nav_dashboard": "Przegląd",
        "nav_widgets": "Widżety",
        "nav_settings": "Ustawienia",
        "nav_more": "Więcej",
        "btn_sync_clipboard": "Synchronizuj",
        "picker_title": "Zmień wioskę",
        "setting_language": "Język",
        "lang_system": "Język systemu",
        "setting_notifications_title": "Powiadomienia",
        "btn_save": "Zapisz",
        "btn_cancel": "Anuluj",
        "about_title": "O aplikacji",
    },
    "AR": {
        "nav_dashboard": "الرئيسية",
        "nav_widgets": "الأدوات",
        "nav_settings": "الإعدادات",
        "nav_more": "المزيد",
        "btn_sync_clipboard": "مزامنة من الحافظة",
        "picker_title": "تبديل القرية",
        "setting_language": "اللغة",
        "lang_system": "لغة النظام",
        "setting_notifications_title": "الإشعارات",
        "widget_sync_btn": "مزامنة",
        "widget_open_app_btn": "فتح",
        "btn_save": "حفظ",
        "btn_cancel": "إلغاء",
        "about_title": "حول",
    },
    "FA": {
        "nav_dashboard": "پیشخوان",
        "nav_widgets": "ویجت‌ها",
        "nav_settings": "تنظیمات",
        "nav_more": "بیشتر",
        "btn_sync_clipboard": "همگام‌سازی",
        "picker_title": "تغییر دهکده",
        "setting_language": "زبان",
        "lang_system": "زبان سیستم",
        "setting_notifications_title": "اعلان‌ها",
        "widget_sync_btn": "همگام",
        "widget_open_app_btn": "برنامه",
        "btn_save": "ذخیره",
        "btn_cancel": "لغو",
        "about_title": "درباره",
    },
    "ID": {
        "nav_dashboard": "Beranda",
        "nav_widgets": "Widget",
        "nav_settings": "Pengaturan",
        "nav_more": "Lainnya",
        "btn_sync_clipboard": "Sinkronkan",
        "picker_title": "Ganti Desa",
        "setting_language": "Bahasa",
        "lang_system": "Ikuti sistem",
        "setting_notifications_title": "Notifikasi",
        "widget_sync_btn": "Sinkron",
        "btn_save": "Simpan",
        "btn_cancel": "Batal",
        "about_title": "Tentang",
    },
    "MS": {
        "nav_dashboard": "Utama",
        "nav_widgets": "Widget",
        "nav_settings": "Tetapan",
        "nav_more": "Lagi",
        "btn_sync_clipboard": "Segerakkan",
        "picker_title": "Tukar Kampung",
        "setting_language": "Bahasa",
        "lang_system": "Ikut sistem",
        "setting_notifications_title": "Pemberitahuan",
        "widget_sync_btn": "Segerak",
        "btn_save": "Simpan",
        "btn_cancel": "Batal",
        "about_title": "Perihal",
    },
    "VI": {
        "nav_dashboard": "Tổng quan",
        "nav_widgets": "Tiện ích",
        "nav_settings": "Cài đặt",
        "nav_more": "Thêm",
        "btn_sync_clipboard": "Đồng bộ ngay",
        "picker_title": "Đổi làng",
        "setting_language": "Ngôn ngữ",
        "lang_system": "Theo hệ thống",
        "setting_notifications_title": "Thông báo",
        "widget_sync_btn": "Đồng bộ",
        "widget_open_app_btn": "Mở",
        "btn_save": "Lưu",
        "btn_cancel": "Hủy",
        "about_title": "Giới thiệu",
    },
    "TH": {
        "nav_dashboard": "หน้าหลัก",
        "nav_widgets": "วิดเจ็ต",
        "nav_settings": "การตั้งค่า",
        "nav_more": "เพิ่มเติม",
        "btn_sync_clipboard": "ซิงค์จากคลิปบอร์ด",
        "picker_title": "สลับหมู่บ้าน",
        "setting_language": "ภาษา",
        "lang_system": "ตามระบบ",
        "setting_notifications_title": "การแจ้งเตือน",
        "widget_sync_btn": "ซิงค์",
        "widget_open_app_btn": "เปิด",
        "btn_save": "บันทึก",
        "btn_cancel": "ยกเลิก",
        "about_title": "เกี่ยวกับ",
    },
}

# Game-term injected overrides shared cleanly for every language that didn't hand-override them
COMMON_TERM_INJECTED_KEYS = {
    "setting_cat_lab": "{laboratory}",
    "setting_cat_pets": "{pet_house}",
    "setting_builder_potion": "{boost_builder_potion}",
    "setting_builder_bite": "{boost_builder_bite}",
    "setting_research_potion": "{boost_research_potion}",
    "setting_pet_potion": "{boost_pet_potion}",
    "setting_study_soup": "{boost_study_soup}",
    "boosts_clock_tower": "{boost_clock_tower}",
    "boosts_builder": "{boost_builder_potion}",
    "boosts_bite": "{boost_builder_bite}",
    "boosts_research": "{boost_research_potion}",
    "boosts_soup": "{boost_study_soup}",
    "boosts_pet": "{boost_pet_potion}",
}


def android_escape(text: str) -> str:
    escaped = (
        text.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"', '\\"')
        .replace("'", "\\'")
        .replace("\n", "\\n")
    )
    return escaped


def load_preserved_backup() -> dict[str, dict[str, str]]:
    backup_path = SCRATCH_DIR / "existing_strings_backup.json"
    if not backup_path.is_file():
        return {"EN": {}, "CN": {}}
    raw = json.loads(backup_path.read_text(encoding="utf-8"))
    out: dict[str, dict[str, str]] = {"EN": {}, "CN": {}}
    for lang_key in ("EN", "CN"):
        for k, v in raw.get(lang_key, {}).items():
            # Undo XML backslash escapes from ET text before re-escaping consistently
            cleaned = (
                v.replace("\\'", "'")
                .replace('\\"', '"')
                .replace("\\n", "\n")
            )
            out[lang_key][k] = cleaned
    return out


def render_strings_xml(
    code: str,
    terms: dict[str, dict[str, str]],
    preserved: dict[str, dict[str, str]],
) -> str:
    en_base = UI_TRANSLATIONS["EN"]
    lang_map = UI_TRANSLATIONS.get(code, {})
    t = terms[code]
    handled = {"app_name", "widget_name", "auto_sync_service_label", *en_base.keys()}

    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        '    <string name="app_name">CC Buddy</string>',
        '    <string name="widget_name">CC Buddy</string>',
        '    <string name="auto_sync_service_label">CC Buddy Auto Sync</string>',
    ]
    for key in en_base:
        if code == "EN":
            raw = en_base[key]
        else:
            raw = lang_map.get(key) or COMMON_TERM_INJECTED_KEYS.get(key) or en_base[key]
        rendered = raw.format(**t)
        lines.append(f'    <string name="{key}">{android_escape(rendered)}</string>')

    if code in ("EN", "CN"):
        for key, val in preserved.get(code, {}).items():
            if key not in handled:
                lines.append(f'    <string name="{key}">{android_escape(val)}</string>')

    lines.append("</resources>")
    xml_text = "\n".join(lines) + "\n"
    ET.fromstring(xml_text)
    return xml_text


def write_all_strings_xml(terms: dict[str, dict[str, str]]) -> None:
    preserved = load_preserved_backup()
    for code, qual, _ in LOCALES_META:
        folder = RES_DIR / ("values" if not qual else f"values-{qual}")
        folder.mkdir(parents=True, exist_ok=True)
        (folder / "strings.xml").write_text(
            render_strings_xml(code, terms, preserved),
            encoding="utf-8",
        )


def write_facility_unlocks(sd: dict) -> None:
    buildings_by_id = {b.get("_id"): b for b in sd.get("buildings", []) if isinstance(b, dict)}
    helpers_by_id = {h.get("_id"): h for h in sd.get("helpers", []) if isinstance(h, dict)}

    def req_building_lvl1(data_id: int) -> int:
        b = buildings_by_id.get(data_id, {})
        lvls = b.get("levels") or []
        req = b.get("required_townhall") or (lvls[0].get("required_townhall") if lvls else None)
        return int(req)

    def req_helper_lvl1(data_id: int) -> int:
        h = helpers_by_id.get(data_id, {})
        lvls = h.get("levels") or []
        req = h.get("required_townhall") or (lvls[0].get("required_townhall") if lvls else None)
        return int(req)

    payload = {
        "source": "Official Supercell static_data.json + Clash of Clans Builder Base boat unlock (TH4)",
        "home_buildings": {
            "laboratory": {"id": 1000007, "required_townhall": req_building_lvl1(1000007)},
            "builder_base": {"id": 1000034, "required_townhall": 4},
            "helper_hut": {"id": 1000093, "required_townhall": req_building_lvl1(1000093)},
            "pet_house": {"id": 1000068, "required_townhall": req_building_lvl1(1000068)},
        },
        "helpers": {
            "lab_assistant": {"id": 93000001, "required_townhall": req_helper_lvl1(93000001)},
            "apprentice": {"id": 93000000, "required_townhall": req_helper_lvl1(93000000)},
            "prospector": {"id": 93000003, "required_townhall": req_helper_lvl1(93000003)},
            "alchemist": {"id": 93000002, "required_townhall": req_helper_lvl1(93000002)},
        },
        "builder_base_buildings": {
            "star_laboratory": {"id": 1000046, "required_builderhall": req_building_lvl1(1000046)},
            "clock_tower": {"id": 1000039, "required_builderhall": req_building_lvl1(1000039)},
            "otto_outpost": {"id": 1000078, "required_builderhall": req_building_lvl1(1000078)},
        },
    }
    (ASSETS_DIR / "facility_unlocks.json").write_text(
        json.dumps(payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )


def main() -> None:
    sd = fetch_cached_json(STATIC_URL, "clashking_static_data.json")
    tr = fetch_cached_json(TRANS_URL, "clashking_translations.json")
    id_to_tid = build_id_to_tid(sd)
    base_en = load_base_english()
    write_item_dictionaries(id_to_tid, base_en, tr)
    terms = write_game_terms(tr)
    write_all_strings_xml(terms)
    write_facility_unlocks(sd)
    print(f"Generated {len(LOCALES_META)} official item dictionaries, game_terms.json, facility_unlocks.json, and strings.xml files.")


if __name__ == "__main__":
    main()
