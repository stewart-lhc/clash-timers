# Changelog

All notable changes to this project are listed here. The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

1.0.2 is the first version published on GitHub. Earlier versions were shared privately.

## [1.7.0-custom] - 2026-12-25

`versionCode = 15` · Signed release APK (`CCBuddy-1.7.0-custom.apk` / `CCBuddy-latest.apk`)

### Added

- **Official Oct 2026 Clash UI Overhaul:** Complete visual redesign featuring the Alabaster Stone light palette and Warm Walnut Timber dark palette, 3D bevelled Clash cards/buttons/pills, refined typography, and 40+ redesigned vector icons (including crisp navigation, add/remove, clock, check, and brand crest icons).
- **Complete Town Hall 19 (TH19) Artwork & Catalog:** Added official isometric `th_19.webp` (116×128), updated `1000001.webp` (Town Hall 19) and `1000010.webp` (Wall Lv20), bundled `1000105.webp` (Guardian Shrine), `26000153.webp` (Heroic Spell), and all 12 TH19 Squad icons (`4000195.webp`–`4000206.webp`).
- **Weekly Ranked Tournament & 37 League Tiers:** Added UTC Weekly Ranked Tournament cycle tracking (Tue 05:00 – Mon 05:00 UTC) to `GameCalendar`, 37 official Ranked League Tiers to `game_catalog.json` / `GameCatalog`, expanded Ranked History stats (`maxBattles`, attack/defense wins & stars), and localized league badges on Share Resume posters.
- **Bilingual Official News & Seasonal Limited-Time Events:** Added Worker D1 migration `0003_seasonal_events.sql` and bilingual EN/ZH official Supercell news & seasonal event syncing (`news-sync.ts`), surfaced inside the redesigned `EventsCalendarSheet` with seasonal vs. recurring cycle sections and season skins/scenery toggle.

### Changed

- **TH19 Icon & Dictionary Mapping Fixes:** Extended `ArmyCatalog.townHallIcon()` from `1..18` to `1..19`, fixed the mis-mapped `giant wizard squad` (`4000195` → `4000196`) and `heroic` spell fallback (`rage spell` → `26000153`), added squad name aliases, updated `names_overrides.json`, and regenerated all 22 official language dictionaries (`names_*.json`, `extra_names_*.json`, `names_zh.json`).
- **Tactical Library Sync & Ranking Improvements:** Repaired Blueprint sync with scheduled GitHub Actions batch runs, batched aicoc R2/D1 writes with Clashly tier rotation and `prefetchedHtml` fallback, fixed `sort=newest` to sort strictly chronologically, and blended recency weighting into `sort=recommended`.
- **Landing Page & Release Documentation:** Updated `cc-buddy.pages.dev` with official `th_19.webp` icons, refreshed all 16 ZH/EN app screenshots to match the new Oct 2026 UI, and backfilled complete release history in `CHANGELOG.md` and `changelog.json`.

## [1.6.1-custom] - 2026-12-10

`versionCode = 14`

### Fixed

- **High-Reliability Poster QR Code:** Upgraded the GitHub referral QR code on all 5 share posters to Version 3-L (29×29 modules), rendered 1:1 at 259×259 px (7 px/module) with pure black-on-white contrast and full quiet zone for reliable scanning after chat-app compression.

## [1.6.0-custom] - 2026-12-10

`versionCode = 13`

### Added

- **5 Native Clash Share Posters + GitHub QR:** Export 1080px posters for Village Resume, War Reminder, CWL Summary & Bonus Board, Legend Day Report, and Base/Army Tactics, with one-tap player tag masking (`#••••••`) and QR referral footer.
- **Village Chronicle (`VillageChronicle`):** Daily sync streak tracking, average builder utilization, and maxing progress curves.
- **Personal Tactical Vault (`PersonalVault`):** Save personal base links, CN short codes, and army comps with win/loss records and poster export.
- **Local Backup & Restore (`BackupBundle`):** Portable JSON backup/restore for multi-account configs, vault items, and settings with zero cloud accounts.
- **Verified Chief Badges:** Supercell API player-token ownership verification displaying a verified seal on profile cards and Resume posters.
- **Bilingual README & Roadmap:** Added bilingual landing README, SVG architecture diagrams, and community issue templates.

## [1.5.0-custom] - 2026-12-08

`versionCode = 12`

### Added

- **Static Game Catalog (`game_catalog.json`):** Bundled 183 buildings/defenses/traps/troops/spells/pets/sieges, 43 hero equipment datasets, 18 ZapQuake targets, and 58 achievements.
- **9-Category Village Maxing & Remaining Time:** Computes completion %, remaining days, and resource gaps across Defenses, Traps, Buildings, Walls, Heroes, Equipment, Lab, Pets & Builder Base, with Gold Pass tiers (0%/10%/15%/20%), Magic Book/Hammer ROI advisor, and builder collision alerts.
- **Ore Planner & ZapQuake Calculator:** Offline Shiny/Glowy/Starry ore gap planning and Earthquake + Lightning spell combos for 18 defense types.
- **3-Tab War/CWL/Raid Hub:** Live war star-gap board & opponent scouting, 8-clan CWL standings & bonus medal candidates, Capital district progress, 6-week raid income, and Clan Games delta tracking.
- **Events Calendar & ClashKing Insights:** Gold Pass, CWL, Clan Games, Raid Weekend & Trader countdowns with 24h season-end and 6h Trader reminders, plus Legend Day insights, D1 growth curves, and cloud unknown-item ID lookup.

## [1.4.2-custom] - 2026-12-08

`versionCode = 11`

### Added

- **Tactical Base & Army Library:** Live Cloudflare Worker + D1/R2-backed library covering Home TH4–19 and Builder Base BH4–10 (Global & CN servers), with strict top-down base image filtering.
- **Blueprint Pro Video Pairing:** Matched pro showcase layouts and YouTube walkthrough videos with fullscreen playback.
- **980+ Army Comps & Readiness Check:** In-game 1-tap copy links & CN short codes (`army_link_catalog.json`), synced troop/hero/equipment readiness grading, structured filtering, OkHttp HTTP/2 concurrency, and R2 media failover.

## [1.4.1-custom] - 2026-12-07

`versionCode = 10`

### Fixed

- **Capital Raid Weekend Empty State:** Added explicit handling and message (`No raid attacks available this weekend`) when no raid attacks are active, updated `OnlineRaidSnapshot`, and refined `CapitalRaidCard` / `ClanInfoCard` stat layouts in `WarSection`.

## [1.4.0-custom] - 2026-12-02

`versionCode = 9`

### Added

- **Official Online Army Asset Catalog (`ArmyCatalog`):** Bundled `online_catalog.json` plus 120 additional official WebP icons (Super Troops, Hero Equipment, Event Spells, TH1–18 level sprites, and UI stat icons).
- **Tabbed Army Roster (`ArmySectionTab`):** Reorganized hero/troop/spell/equipment/pet roster into clean tabbed views powered by official icons and localized names.

## [1.3.0-custom] - 2026-12-02

`versionCode = 8`

### Added

- **Online Sync v1 (Cloudflare Worker Proxy):** Introduced `OnlineApiClient`, `OnlineSyncManager`, `OnlineModels`, and `RemoteImageCache` for optional live player, clan, war, and raid syncing without Supercell ID login.
- **Live War & Army Profile Tabs:** Added `WarSection` (live war & Capital Raid cards), `ArmyProfileSection` (online hero/equipment/maxing summary), and Dashboard `PriorityAlerts` radar pills.

## [1.2.2-custom] - 2026-12-02

`versionCode = 7`

### Added

- **CC Buddy Rebrand & Villager Buddy Adaptive Icon:** Unified brand rename across app, widgets, system share target, and Quick Settings tile, featuring a custom adaptive launcher icon (72dp safe zone + Android 13+ monochrome themed icon).
- **22 Official Supercell CoC Languages:** Generated complete official item/term dictionaries and UI translations (`assets/i18n/*`, `res/values*/strings.xml`) via `tools/gen_official_i18n.py`.
- **Top Multi-Account Switcher & Scrollable Dual-Village Widget:** Added `WidgetAccountPickerActivity`, dashboard account dropdown switcher, unified scrollable widget mode, and official TH/BH facility unlock gating (`facility_unlocks.json`).

### Fixed

- Prevented recycled widget ListView rows from leaking Goblin badges, and omitted redundant weekdays on same-day finish times.

## [1.2.1-custom] - 2026-11-30

`versionCode = 6`

### Added

- **All 49 Builder Base Icons + 5 Utility Icons:** Expanded `assets/icons/` to 200 crisp 64×64 WebP icons including every Builder Base item, Prospector, Alchemist, Study Soup, Clock Tower Potion, and Home Wall (`1000010`).
- **Widget Open App Button & Command Center UI:** Added a bronze Open App button alongside the golden Sync button on the widget header, plus a refreshed Village Hero banner, real icon upgrade queue, 2×2 Helper avatar grid, and interactive widget preview cards.

## [1.2.0-custom] - 2026-11-30

`versionCode = 5` · Forked from `Kuswaa/clash-timers` (`3564fed`)

### Added

- **System Share Sync & Idempotent Deduplication:** Share village export text directly into the app (`ACTION_SEND`) with `tag + timestamp` deduplication.
- **Simplified Chinese Localization:** Built-in 255-item Chinese dictionary and real-time language switcher (`System` / `简体中文` / `English`).
- **All 4 Helpers & Boost Waste Alerts:** Added tracking for Apprentice, Lab Assistant, Prospector, and Alchemist (`helper_recurrent` badges), piecewise boost overflow warnings, 3 notification channels, and CN/Global Clash package support.
- **Builder Base Support:** Parses `buildings2`/`traps2`/`heroes2`/`units2` with Home/BB/Dual view scopes and 10× Clock Tower estimation.
- **Per-Widget Multi-Account Binding & Themes:** Classic Wood, Obsidian, and Compact Top-3 widget skins with per-widget account binding and optional accessibility auto-sync (`canRetrieveWindowContent="false"`).

## [1.1.0] - 2026-11-17

### Added

- **Goblin Researcher:** during the event the lab can run two researches at once. The widget now shows both, with a `GOBLIN` row for the Goblin's research that disappears when it's done (#2, #4).
- **Study Soup:** a new button on the LAB line, next to the research potion. One Soup speeds up the lab, the Goblin Researcher and the pet house (4× for an hour), and it stacks and undoes like the Builder Bite.
- **Finish times:** a setting to show when an upgrade finishes (`Thu 18:36`) instead of, or next to, the time left (`1d 4h · Thu 18:36`).
- **Quick Settings tile "Clash Sync":** copy the data in the game, pull down the notification shade and tap the tile to sync without leaving Clash.
- **Unknown items:** a section in the app that lists items from a game update that the app doesn't know yet. You can give them a name and pick an image for them; both stay on your phone.
- **Town Hall 19:** names and icons for the Squad Barracks, Spiky Tower, Firecracker Tower and Barch Squad.
- **Several villages:** each village tag gets its own saved data. Syncing a second account no longer overwrites the first one's timers, helper links or potions. The widget shows the village synced last.
- Notification when the Builder's Apprentice or the Lab Assistant is ready again.

### Changed

- The helper line now says what each helper is doing: working (`Apprentice: King · next 20:49`), on cooldown (`Apprentice: 14h`) or ready (`Apprentice ready ✓`). It counts forward by itself between syncs. "Idle" was misleading.
- Potion and snack rules are fixed instead of a setting: the Builder Potion and Builder Bite also speed up the Goblin Builder, the Research Potion the Goblin Researcher, and helpers are never multiplied by potions. The "Goblin potion" switch is gone.
- Unknown items show as `New building`, `New squad`, `New spell` and so on with a matching icon, instead of `Unknown (1000123)` and initials.
- Smaller widgets: rows shrink when the widget is resized below its normal size, and a very small widget shows one line per section with the next finish (#1).
- Potion, Bite and Soup buttons have bigger, fixed tap areas.
- App data is no longer included in Android backups or device-to-device transfers. It stays on your phone.

### Fixed

- Research and pet potions running in the game were ignored. The app now reads them from the export, like the builder potion.
- Fixed a crash, "Broadcast already finished", on some phones (seen on vivo, Android 12) when the widget took too long to refresh (#7).
- Widget taps, especially on the Bite button, were sometimes ignored.
- A helper export without `helper_cooldown` (the Prospector) no longer breaks the helper timing.

## [1.0.2] - 2026-11-03

### Fixed

- Fixed a crash at start-up on Android 10 that affected 1.0 and 1.0.1. It came from code optimization in the release build.

### Changed

- Release builds no longer use code shrinking or optimization, so the app runs reliably across phones and Android versions. The APK is larger as a result, about 9 MB instead of about 2 MB.

## 1.0.1 - 2026-11-03

### Added

- Crash reporting that stays on the phone: a crash screen, and a **Last crash** section in the app with Copy, Show and Clear.
- A notification that opens the crash screen when the app crashes in the background.

## 1.0 - 2026-11-03

First release.

### Added

- Home screen widget with builder, laboratory and pet house timers, live countdowns and progress bars.
- Sync from the game's village data export through the clipboard.
- Finish times that include Builder's Apprentice and Lab Assistant sessions, potions and Builder Bites.
- Support for the event Goblin Builder.
- Notifications when a builder, the lab or the pet house is free.
- Settings for boost strength, helper savings, helper interval and builder count.

[1.7.0-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.7.0-custom
[1.6.1-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.6.1-custom
[1.6.0-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.6.0-custom
[1.5.0-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.5.0-custom
[1.4.2-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.4.2-custom
[1.4.1-custom]: https://github.com/stewart-lhc/clash-timers/releases
[1.4.0-custom]: https://github.com/stewart-lhc/clash-timers/releases
[1.3.0-custom]: https://github.com/stewart-lhc/clash-timers/releases
[1.2.2-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.2.2-custom
[1.2.1-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.2.1-custom
[1.2.0-custom]: https://github.com/stewart-lhc/clash-timers/releases/tag/v1.2.0-custom
[1.1.0]: https://github.com/Kuswaa/clash-timers/releases/tag/v1.1.0
[1.0.2]: https://github.com/Kuswaa/clash-timers/releases/tag/v1.0.2
