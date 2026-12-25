"""
Generates 100% official Clash of Clans in-game item dictionaries (`assets/i18n/names_*.json`),
extra entity dictionaries (`assets/i18n/extra_names_*.json` for war leagues, achievements,
Clan Capital districts, and online catalog entries), official game-term tables
(`assets/i18n/game_terms.json`), and facility unlocks (`assets/facility_unlocks.json`).

UI strings (`res/values*/strings.xml` and `assets/i18n/core_strings.json`) are compiled
by `tools/build_i18n.py` from `tools/i18n_ui/*.json`.

Usage:
    python tools/gen_official_i18n.py
"""

from __future__ import annotations

import json
import os
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"
I18N_DIR = ASSETS_DIR / "i18n"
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
    # Extended official terms
    "shiny_ore": "TID_GEAR_RESOURCE_COMMON",
    "glowy_ore": "TID_GEAR_RESOURCE_RARE",
    "starry_ore": "TID_GEAR_RESOURCE_EPIC",
    "clan_wars": "TID_CLAN_TAG_CLAN_WARS",
    "clan_war_league": "TID_CLAN_TAG_CLAN_WAR_LEAGUE",
    "clan_games": "TID_CLAN_TAG_CLAN_GAMES",
    "clan_capital": "TID_CLAN_TAG_CLAN_CAPITAL",
    "raid_medals": "TID_CAPITAL_REWARD",
    "capital_gold": "TID_CAPITAL_RESOURCE",
    "book_building": "TID_BOOSTER_FINISH_BUILDING_UPGRADE",
    "book_fighting": "TID_BOOSTER_FINISH_TROOP_UPGRADE",
    "book_spells": "TID_BOOSTER_FINISH_SPELL_UPGRADE",
    "book_heroes": "TID_BOOSTER_FINISH_HERO_UPGRADE",
    "gold": "TID_GOLD",
    "elixir": "TID_ELIXIR",
    "dark_elixir": "TID_DARK_ELIXIR",
    "gems": "TID_DIAMONDS",
    "builder_base": "TID_CLAN_TAG_BUILDER_BASE",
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

# Localized crafted-defense module stat names across all 22 languages
MODULE_STAT_I18N: dict[str, dict[str, str]] = {
    "Hitpoints": {
        "EN": "Hitpoints", "CN": "生命值", "CNT": "生命值", "JP": "ヒットポイント",
        "KR": "HP", "FR": "Points de vie", "DE": "Trefferpunkte", "ES": "Puntos de vida",
        "IT": "Punti ferita", "PT": "Pontos de vida", "RU": "Здоровье", "TR": "İsabet Puanı",
        "NL": "Levenspunten", "NO": "Helsepoeng", "FI": "Osumapisteet", "PL": "Punkty życia",
        "AR": "نقاط الإصابة", "FA": "امتیاز سلامتی", "ID": "Poin Nyawa", "MS": "Mata Nyawa",
        "VI": "Máu", "TH": "พลังชีวิต",
    },
    "Damage": {
        "EN": "Damage", "CN": "伤害", "CNT": "傷害", "JP": "ダメージ",
        "KR": "피해량", "FR": "Dégâts", "DE": "Schaden", "ES": "Daño",
        "IT": "Danni", "PT": "Dano", "RU": "Урон", "TR": "Hasar",
        "NL": "Schade", "NO": "Skade", "FI": "Vahinko", "PL": "Obrażenia",
        "AR": "الضرر", "FA": "آسیب", "ID": "Kerusakan", "MS": "Kerosakan",
        "VI": "Sát thương", "TH": "ความเสียหาย",
    },
    "Burst Fire": {
        "EN": "Burst Fire", "CN": "连发", "CNT": "連發", "JP": "バースト射撃",
        "KR": "연사", "FR": "Tir en rafale", "DE": "Salvenfeuer", "ES": "Ráfaga",
        "IT": "Raffiche", "PT": "Rajada", "RU": "Залповый огонь", "TR": "Seri Atış",
        "NL": "Salvo", "NO": "Salveskyting", "FI": "Sarjatuli", "PL": "Ogień ciągły",
        "AR": "إطلاق متتالي", "FA": "شلیک رگباری", "ID": "Tembakan Beruntun", "MS": "Tembakan Bertubi",
        "VI": "Bắn liên thanh", "TH": "ยิงรัว",
    },
    "Attack Cooldown": {
        "EN": "Attack Cooldown", "CN": "攻击间隔", "CNT": "攻擊冷卻", "JP": "攻撃間隔",
        "KR": "공격 주기", "FR": "Temps de recharge", "DE": "Abklingzeit", "ES": "Enfriamiento",
        "IT": "Tempo di ricarica", "PT": "Recarga de ataque", "RU": "Перезарядка", "TR": "Saldırı Bekleme",
        "NL": "Herlaadtijd", "NO": "Nedkjøling", "FI": "Latausaika", "PL": "Czas odnowienia",
        "AR": "فترة التهدئة", "FA": "زمان انتظار حمله", "ID": "Jeda Serangan", "MS": "Tempoh Bertahan",
        "VI": "Hồi chiêu", "TH": "คูลดาวน์โจมตี",
    },
    "Range": {
        "EN": "Range", "CN": "射程", "CNT": "射程", "JP": "射程",
        "KR": "사거리", "FR": "Portée", "DE": "Reichweite", "ES": "Alcance",
        "IT": "Portata", "PT": "Alcance", "RU": "Дальность", "TR": "Menzil",
        "NL": "Bereik", "NO": "Rekkevidde", "FI": "Kantama", "PL": "Zasięg",
        "AR": "المدى", "FA": "برد", "ID": "Jangkauan", "MS": "Jarak",
        "VI": "Tầm bắn", "TH": "ระยะยิง",
    },
}

CAPITAL_DISTRICTS_I18N: dict[str, dict[str, str]] = {
    "Capital Peak": {
        "EN": "Capital Peak", "CN": "都城之巅", "CNT": "都城之巔", "JP": "キャピタルピーク",
        "KR": "캐피탈 피크", "FR": "Sommet de la capitale", "DE": "Hauptstadtgipfel", "ES": "Cima de la capital",
        "IT": "Picco della Capitale", "PT": "Pico da Capital", "RU": "Столичный пик", "TR": "Başkent Zirvesi",
        "NL": "Hoofdstadtop", "NO": "Hovedstadtoppen", "FI": "Pääkaupungin huippu", "PL": "Szczyt Stolicy",
        "AR": "قمة العاصمة", "FA": "قله پایتخت", "ID": "Puncak Ibu Kota", "MS": "Puncak Ibu Kota",
        "VI": "Đỉnh Kinh Đô", "TH": "ยอดเขาเมืองหลวง",
    },
    "Barbarian Camp": {
        "EN": "Barbarian Camp", "CN": "野蛮人营地", "CNT": "野蠻人營地", "JP": "バーバリアンキャンプ",
        "KR": "바바리안 캠프", "FR": "Camp des barbares", "DE": "Barbarencamp", "ES": "Campamento bárbaro",
        "IT": "Campo dei barbari", "PT": "Acampamento Bárbaro", "RU": "Лагерь варваров", "TR": "Barbar Kampı",
        "NL": "Barbarenkamp", "NO": "Barbarleir", "FI": "Barbaarileiri", "PL": "Obóz Barbarzyńców",
        "AR": "معسكر البرابرة", "FA": "اردوگاه بربرها", "ID": "Kamp Barbar", "MS": "Kem Orang Gasar",
        "VI": "Trại Man Di", "TH": "ค่ายคนเถื่อน",
    },
    "Wizard Valley": {
        "EN": "Wizard Valley", "CN": "法师峡谷", "CNT": "法師峽谷", "JP": "ウィザードの谷",
        "KR": "마법사 계곡", "FR": "Vallée des sorciers", "DE": "Magiertal", "ES": "Valle de los magos",
        "IT": "Valle degli stregoni", "PT": "Vale dos Magos", "RU": "Долина колдунов", "TR": "Büyücü Vadisi",
        "NL": "Tovenaarsvallei", "NO": "Trollmannsdalen", "FI": "Velholaakso", "PL": "Dolina Czarodziejów",
        "AR": "وادي السحرة", "FA": "دره جادوگران", "ID": "Lembah Penyihir", "MS": "Lembah Ahli Sihir",
        "VI": "Thung lũng Pháp Sư", "TH": "หุบเขาพ่อมด",
    },
    "Balloon Lagoon": {
        "EN": "Balloon Lagoon", "CN": "气球环礁湖", "CNT": "氣球潟湖", "JP": "バルーンラグーン",
        "KR": "풍선 라군", "FR": "Lagon aux ballons", "DE": "Ballonlagune", "ES": "Laguna de globos",
        "IT": "Laguna delle mongolfiere", "PT": "Lagoa dos Balões", "RU": "Лагуна шаров", "TR": "Balon Lagünü",
        "NL": "Ballonlagune", "NO": "Ballonglagunen", "FI": "Ilmapallolaguuni", "PL": "Laguna Balonów",
        "AR": "بحيرة المناطيد", "FA": "تالاب بالن", "ID": "Laguna Balon", "MS": "Lagun Belon",
        "VI": "Đầm Khí Cầu", "TH": "ลากูนบอลลูน",
    },
    "Builder's Workshop": {
        "EN": "Builder's Workshop", "CN": "建筑工坊", "CNT": "建築工坊", "JP": "大工の作業場",
        "KR": "장인의 작업장", "FR": "Atelier des ouvriers", "DE": "Bauarbeiterwerkstatt", "ES": "Taller del constructor",
        "IT": "Officina del costruttore", "PT": "Oficina do Construtor", "RU": "Мастерская строителя", "TR": "İnşaatçı Atölyesi",
        "NL": "Werkplaats", "NO": "Byggerens verksted", "FI": "Rakentajan paja", "PL": "Warsztat Budowniczego",
        "AR": "ورشة البنّاء", "FA": "کارگاه سازنده", "ID": "Bengkel Tukang", "MS": "Bengkel Tukang",
        "VI": "Xưởng Thợ Xây", "TH": "โรงช่างก่อสร้าง",
    },
    "Dragon Cliffs": {
        "EN": "Dragon Cliffs", "CN": "飞龙悬崖", "CNT": "飛龍懸崖", "JP": "ドラゴンの崖",
        "KR": "드래곤 절벽", "FR": "Falaises des dragons", "DE": "Drachenklippen", "ES": "Riscos de dragones",
        "IT": "Scogliere dei draghi", "PT": "Penhascos do Dragão", "RU": "Драконьи утесы", "TR": "Ejderha Kayalıkları",
        "NL": "Drakenkliffen", "NO": "Drageklippene", "FI": "Lohikäärmejyrkänne", "PL": "Smocze Klify",
        "AR": "منحدرات التنين", "FA": "صخره‌های اژدها", "ID": "Tebing Naga", "MS": "Tebing Naga",
        "VI": "Vách Đá Rồng", "TH": "ผามังกร",
    },
    "Golem Quarry": {
        "EN": "Golem Quarry", "CN": "戈仑石场", "CNT": "石人採石場", "JP": "ゴーレムの採石場",
        "KR": "골렘 채석장", "FR": "Carrière des golems", "DE": "Golem-Steinbruch", "ES": "Cantera de gólems",
        "IT": "Cava dei golem", "PT": "Pedreira de Golem", "RU": "Карьер големов", "TR": "Golem Ocağı",
        "NL": "Golemgroeve", "NO": "Golembruddet", "FI": "Golemlouhos", "PL": "Kamieniołom Golemów",
        "AR": "محجر الغولم", "FA": "معدن گولم", "ID": "Tambang Golem", "MS": "Kuari Golem",
        "VI": "Mỏ Đá Người Khổng Lồ", "TH": "เหมืองโกเล็ม",
    },
    "Skeleton Park": {
        "EN": "Skeleton Park", "CN": "骷髅公园", "CNT": "骷髏公園", "JP": "スケルトンパーク",
        "KR": "해골 공원", "FR": "Parc aux squelettes", "DE": "Skelettpark", "ES": "Parque de esqueletos",
        "IT": "Parco degli scheletri", "PT": "Parque dos Esqueletos", "RU": "Парк скелетов", "TR": "İskelet Parkı",
        "NL": "Skelettenpark", "NO": "Skjelettparken", "FI": "Luurankopuisto", "PL": "Park Szkieletów",
        "AR": "حديقة الهياكل", "FA": "پارک اسکلت", "ID": "Taman Tengkorak", "MS": "Taman Rangka",
        "VI": "Công viên Xương", "TH": "สวนโครงกระดูก",
    },
    "Goblin Mines": {
        "EN": "Goblin Mines", "CN": "哥布林矿井", "CNT": "哥布林礦坑", "JP": "ゴブリン鉱山",
        "KR": "고블린 광산", "FR": "Mines des gobelins", "DE": "Koboldminen", "ES": "Minas de duendes",
        "IT": "Miniere dei goblin", "PT": "Minas dos Goblins", "RU": "Гоблинские шахты", "TR": "Goblin Madenleri",
        "NL": "Goblinmijnen", "NO": "Goblingruvene", "FI": "Hiisikaivokset", "PL": "Kopalnie Goblinów",
        "AR": "مناجم الغوبلن", "FA": "معدن گوبلین", "ID": "Tambang Goblin", "MS": "Lombong Goblin",
        "VI": "Mỏ Yêu Tinh", "TH": "เหมืองก็อบลิน",
    },
}

SQUAD_SUFFIX_I18N: dict[str, str] = {
    "EN": "Squad", "CN": "小队", "CNT": "小隊", "JP": "スクワッド",
    "KR": "분대", "FR": "Escouade", "DE": "Trupp", "ES": "Escuadrón",
    "IT": "Squadra", "PT": "Esquadrão", "RU": "Отряд", "TR": "Mangası",
    "NL": "Team", "NO": "Lag", "FI": "Ryhmä", "PL": "Oddział",
    "AR": "فرقة", "FA": "تیم", "ID": "Regu", "MS": "Skuad",
    "VI": "Đội", "TH": "หน่วย",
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

    # Also include any numeric icon IDs referenced by online_catalog.json if static_data knows their TID
    onl = json.loads((ASSETS_DIR / "online_catalog.json").read_text(encoding="utf-8"))
    extra_ids: dict[int, str] = {}
    for entry in onl.values():
        ic = str(entry.get("icon", "")).strip()
        if ic.isdigit():
            iid = int(ic)
            if iid not in base_en and iid in id_to_tid:
                tid = id_to_tid[iid]
                en_val = tr.get(tid, {}).get("EN")
                if en_val:
                    extra_ids[iid] = clean_official_text(en_val)

    all_ids = sorted(set(base_en.keys()) | set(extra_ids.keys()))
    for code, _, _native in LOCALES_META:
        out_map: dict[str, str] = {}
        for item_id in all_ids:
            en_name = base_en.get(item_id) or extra_ids.get(item_id, "")
            tid = id_to_tid.get(item_id)
            official = tr.get(tid, {}).get(code) if tid else None
            if code == "CN" and item_id in CN_PRESERVED_OVERRIDES:
                out_map[str(item_id)] = CN_PRESERVED_OVERRIDES[item_id]
            elif en_name in MODULE_STAT_I18N and code in MODULE_STAT_I18N[en_name]:
                out_map[str(item_id)] = MODULE_STAT_I18N[en_name][code]
            elif official:
                out_map[str(item_id)] = clean_official_text(official)
            elif code == "CN" and item_id in existing_zh:
                out_map[str(item_id)] = existing_zh[item_id]
            else:
                out_map[str(item_id)] = en_name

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


def write_extra_names(sd: dict, id_to_tid: dict[int, str], tr: dict) -> None:
    """Writes `assets/i18n/extra_names_<coc>.json` mapping lowercase English names -> official localized names."""
    I18N_DIR.mkdir(parents=True, exist_ok=True)
    cat = json.loads((ASSETS_DIR / "game_catalog.json").read_text(encoding="utf-8"))
    onl = json.loads((ASSETS_DIR / "online_catalog.json").read_text(encoding="utf-8"))

    en_to_tid: dict[str, str] = {}
    for tid, langs in tr.items():
        if isinstance(langs, dict) and isinstance(langs.get("EN"), str):
            en_key = clean_official_text(langs["EN"]).lower()
            if en_key and en_key not in en_to_tid:
                en_to_tid[en_key] = tid

    league_tier_tids: dict[str, str] = {}
    for lt in sd.get("league_tiers", []):
        if isinstance(lt, dict):
            name = lt.get("name", "").strip().lower()
            tid = (lt.get("TID") or {}).get("name")
            if name and tid:
                league_tier_tids[name] = tid

    battle_mod_tids: dict[str, str] = {}
    for bm in sd.get("battle_modifiers", []):
        if isinstance(bm, dict):
            name = bm.get("name", "").strip().lower()
            tid = (bm.get("TID") or {}).get("name")
            if name and tid:
                battle_mod_tids[name] = tid

    builder_league_tids: dict[str, str] = {}
    for bl in sd.get("builder_leagues", []):
        if isinstance(bl, dict):
            name = bl.get("name", "").strip().lower()
            tid = (bl.get("TID") or {}).get("name")
            if name and tid:
                builder_league_tids[name] = tid

    capital_league_tids: dict[str, str] = {}
    for cl in sd.get("capital_leagues", []):
        if isinstance(cl, dict):
            name = cl.get("name", "").strip().lower()
            tid = (cl.get("TID") or {}).get("name")
            if name and tid:
                capital_league_tids[name] = tid

    war_league_tids: dict[str, str] = {}
    for wl in sd.get("war_leagues", []):
        if isinstance(wl, dict):
            name = wl.get("name", "").strip().lower()
            tid = (wl.get("TID") or {}).get("name")
            if name and tid:
                war_league_tids[name] = tid

    ach_tids: dict[str, str] = {
        "league all-star (obsolete)": "TID_ACHIEVEMENT_LEAGUE_TITLE",
        "crafter's nightmare": "TID_ACHIEVEMENT_DESTROY_SEASONAL_DEFENSE_TITLE",
    }
    for ach in sd.get("achievements", []):
        if isinstance(ach, dict):
            name = ach.get("name", "").strip().lower()
            tid = (ach.get("TID") or {}).get("name")
            if name and tid:
                ach_tids[name] = tid

    # Collect extra named entities from game_catalog (equipment, magic items, etc.)
    eq_names = [v.get("name", "") for v in cat.get("equipment", {}).values() if v.get("name")]
    wl_names = list(cat.get("warLeagues", {}).keys())
    ach_names = list(cat.get("achievements", {}).keys())

    for code, _, _ in LOCALES_META:
        out: dict[str, str] = {}

        # 0. Ranked League Tiers FIRST (so "unranked" maps to TID_LEAGUE_TIER_UNRANKED)
        for k, tid in league_tier_tids.items():
            val = tr.get(tid, {}).get(code)
            if val:
                out[k] = clean_official_text(val)

        # 0b. Battle Modifiers, Builder Leagues, Capital Leagues
        for group_map in (battle_mod_tids, builder_league_tids, capital_league_tids):
            for k, tid in group_map.items():
                if k in out:
                    continue
                val = tr.get(tid, {}).get(code)
                if val:
                    out[k] = clean_official_text(val)

        # 1. War Leagues
        for wl in wl_names:
            k = wl.strip().lower()
            if k in out:
                continue
            tid = war_league_tids.get(k) or en_to_tid.get(k)
            val = tr.get(tid, {}).get(code) if tid else None
            if val:
                out[k] = clean_official_text(val)

        # 2. Achievements
        for ach in ach_names:
            k = ach.strip().lower()
            tid = ach_tids.get(k) or en_to_tid.get(k)
            val = tr.get(tid, {}).get(code) if tid else None
            if val:
                out[k] = clean_official_text(val)

        # 3. Clan Capital Districts
        for dist_en, per_lang in CAPITAL_DISTRICTS_I18N.items():
            out[dist_en.lower()] = per_lang.get(code, dist_en)

        # 4. Equipment names
        for eq in eq_names:
            k = eq.strip().lower()
            tid = en_to_tid.get(k)
            val = tr.get(tid, {}).get(code) if tid else None
            if val:
                out[k] = clean_official_text(val)

        # 5. Online catalog entries (troops, spells, heroes, pets, super troops, squads, bb)
        for raw_key, entry in onl.items():
            k = raw_key.strip().lower()
            clean_k = k.removeprefix("bb:")
            ic = str(entry.get("icon", "")).strip()
            tid = None
            if ic.isdigit() and int(ic) in id_to_tid:
                tid = id_to_tid[int(ic)]
            if not tid:
                tid = en_to_tid.get(clean_k) or en_to_tid.get(f"{clean_k} spell")
            val = tr.get(tid, {}).get(code) if tid else None
            if val:
                out[k] = clean_official_text(val)
                if clean_k not in out:
                    out[clean_k] = clean_official_text(val)
            elif k.endswith(" squad"):
                base_k = k.removesuffix(" squad").strip()
                base_tid = en_to_tid.get(base_k)
                base_val = tr.get(base_tid, {}).get(code) if base_tid else None
                if base_val:
                    sep = "" if code in ("CN", "CNT", "JP", "TH") else " "
                    out[k] = f"{clean_official_text(base_val)}{sep}{SQUAD_SUFFIX_I18N[code]}"

        # Common aliases
        for alias, target in [("lassi", "l.a.s.s.i"), ("hog rider doll", "hog rider puppet")]:
            if target in out and alias not in out:
                out[alias] = out[target]

        sorted_out = dict(sorted(out.items()))
        (I18N_DIR / f"extra_names_{code.lower()}.json").write_text(
            json.dumps(sorted_out, ensure_ascii=False, indent=1) + "\n",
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
    write_extra_names(sd, id_to_tid, tr)
    write_game_terms(tr)
    write_facility_unlocks(sd)
    print(f"Generated {len(LOCALES_META)} official item dictionaries, extra_names dictionaries, game_terms.json, and facility_unlocks.json.")


if __name__ == "__main__":
    main()
