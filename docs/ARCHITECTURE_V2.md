# CC Buddy v1.3.0 Architecture & UX Specification

## 1. Design Philosophy
- **Offline-First Core**: All upgrade countdowns (Home Builders, Laboratory, Pet House, Builder Base, Helpers, Potions/Snacks) continue to run 100% locally from in-game JSON exports with exact piecewise speed integration (`TimerEngine`, `BoostWaste`). Online features are strictly additive — offline users and CN-server players retain every timer and widget capability seamlessly.
- **Clarity in One Glance ("Priority First")**: Whether opening the app or glancing at the home screen widget, urgent actions surface **first without scrolling**:
  1. War / CWL attacks remaining & countdown (`CRITICAL` / `WARNING`)
  2. Capital Raid Weekend attacks remaining (`attackLimit + bonusAttackLimit`, e.g., `5` base + `0~1` bonus)
  3. Boost waste alert (potion idling after completion)
  4. Idle Home Builders / Lab / Pet House
  5. Cooled-down Helpers ready to assign

---

## 2. Information Architecture (5-Tab CoC Command Center)

| Tab | Name (ZH / EN) | Core Content | Scroll-Free Top Priority |
| :--- | :--- | :--- | :--- |
| 1 | **村庄 / Village** | Active village command banner (Nickname, Clan badge, League trophy), **Priority Radar**, Quick Filter (`全部 \| 家乡 \| 夜世界 \| 帮手`), Quick Boosts, Upgrade queues, 4-Helper 2×2 grid | Priority Radar + Quick Filter bar |
| 2 | **战事 / War** | Multi-account duty matrix (all villages War + Raid status at a glance), live Regular War or CWL round scoreboard + unattacked roster, Raid Weekend progress (`attackLimit + bonusAttackLimit`) & estimated medals, Clan overview | Multi-account War/Raid duty matrix |
| 3 | **战力 / Army** | Chief profile card (Real nickname, EXP, League, Legend stats, 4-stat grid), Maxing Progress overview + category tiles, Heroes & Equipped Gear (2 slots per hero), Filterable Progress Roster (Equipment / Troops / Spells / Siege & Pets / BB) | Overall Maxing Progress + Category filter tiles |
| 4 | **小部件 / Widgets** | Interactive visual widget preview (`经典木纹` / `深空玄石` / `一页看板`), placed widget instances, configure & exact-alarm controls | Live Widget Preview synced to active account |
| 5 | **设置 / Settings** | Profile/Language/Time style, Online Sync & Worker endpoint config + Connection test, Notifications (`1m+` advance leads, War/CWL hours lead, Raid hours lead, Boost waste), Advanced tuning, Quick-sync guide, Unknown items, Crash report & About | Clean grouped settings + collapsible tools |

- **Bottom Dock (`54dp` compact bar + horizontal swipe `HorizontalPager`)**:
  - Multi-account quick switch bar appears automatically above the dock on `Village`, `War`, `Army`, and `Widgets` when `accounts.byTag.size > 1`.
  - Each account pill carries a live **urgency dot** (`Red` = urgent war/raid/waste, `Gold` = idle/ready, `None` = smooth sailing).

---

## 3. Desktop Home-Screen Widget (1-Page Priority Design)
- **Header Row**: Player real nickname (`TH` badge), Subheader (`#TAG · Clan Name · Updated HH:mm`), `[设置]` (deep-links to Settings), `[同步]`.
- **Pinned 1-Page Priority Strip** (`priority_strip`, always visible directly below Header without scrolling):
  - Up to **3 bevel chips** from `PriorityAlerts.evaluate(...)`:
    - War/CWL remaining attacks (`部落战 2/2 刀 · 1h20m`, tap -> opens `War` tab)
    - Capital Raid remaining attacks (`突袭 3/5 · 4h` or `3/6` with bonus, tap -> opens `War` tab)
    - Boost waste / Idle builders / Lab idle / Ready helpers (tap -> opens `Village` tab)
- **Widget List Modes**:
  - **一页看板 (`COMPACT_TOP3` / One-Page Brief)**: Shows optional 1-row urgent War/Raid banner + Soonest Top 3 running upgrades + 1 compact alert row if Lab or Pet House is idle — everything fits cleanly on **one page without scrolling**.
  - **经典木纹 / 深空玄石**: Scrollable full dual-village queues + top urgent War/Raid banner row.
- **Bottom Multi-Account Tabs**: Direct 1-tap switching (up to 4 visible tabs, `‹`/`›` paging when >4), with urgency dot indicator (`● `) when another account needs action.

---

## 4. Cloudflare Worker Backend (`ccbuddy-api`)
- **Chain**: `Android App → ccbuddy-api Worker (*.workers.dev or custom domain) → cocproxy.royaleapi.dev (45.79.218.79) → api.clashofclans.com/v1`
- **Supercell Developer Whitelist IP**: `45.79.218.79`
- **Secrets (stored via Cloudflare Worker secrets, NEVER in APK or config)**:
  - `SUPERCELL_API_KEY`: Supercell Clash of Clans API bearer token
  - `APP_CLIENT_TOKEN` (optional): Verified via Web Crypto SHA-256 + `crypto.subtle.timingSafeEqual`
- **Edge Caching (`caches.default` via `ctx.waitUntil`)**:
  - Bundle response: `180s` TTL (`?refresh=1` bypasses cooldown once per `60s`)
  - Upstream sub-fetches: Player `600s`, Clan `1800s`, War/CWL `180s`, Raid `300s`
- **Endpoints**:
  - `GET /health`
  - `GET /v1/bundle/:playerTag`
  - `GET /v1/player/:playerTag`
  - `GET /v1/clan/:clanTag/war`
  - `GET /v1/clan/:clanTag/raid`
