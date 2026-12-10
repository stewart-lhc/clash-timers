# Contributing / 参与贡献

This repository is maintained as an indie fan project, so pull requests are generally not accepted without prior discussion in Issues—but **feature ideas, roadmap votes, game-data updates, and bug reports in Issues are super welcome!**

## How to Shape CC Buddy

- **Vote & Propose Features:** Browse [ROADMAP.md](ROADMAP.md) ([中文路线图](ROADMAP.zh-CN.md)), react with 👍 on existing [enhancement issues](https://github.com/stewart-lhc/clash-timers/issues?q=is%3Aissue+label%3Aenhancement), or open a [Feature Request](https://github.com/stewart-lhc/clash-timers/issues/new?template=feature_request.yml).
- **Report Bugs:** Use the [Bug Report form](https://github.com/stewart-lhc/clash-timers/issues/new?template=bug_report.yml) and include the report from **Settings → Last crash** if available.
- **Report New Game Items:** If CC Buddy shows `New building`, `New squad`, etc. after a Supercell update, grab the numeric ID from **Settings → Unknown items** and submit it via the [Unknown Game Item form](https://github.com/stewart-lhc/clash-timers/issues/new?template=unknown_item.yml).

## Local Development Rules

If you build or fork the app yourself, a few guardrails keep everything working reliably:

- **Never commit a real village export.** It contains your player tag. Anonymized test data lives in `app/src/test/resources/fixtures` with tags replaced by fake placeholders such as `#TEST000`.
- **Never commit secrets.** Supercell API keys belong exclusively in Cloudflare Worker secrets (`worker/`), never in APK configs or source files.
- **Run the unit test suite:** `./gradlew :app:testDebugUnitTest` (or `.\gradlew.bat :app:testDebugUnitTest` on Windows).
- **Keep R8 disabled (`optimization.enable = false`).** Code shrinking previously caused an Android 10 start-up crash that release checks did not catch.
- **Widget layouts** (`RemoteViews`) can only use Android views officially supported by `RemoteViews`. Unsupported views prevent the widget from inflating.
- **Offline-first guarantee:** All timer math, local storage, and desktop widgets must continue working with zero internet access and zero Supercell login.
