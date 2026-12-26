# CC Buddy Release & Repository Guidelines

## Release Publishing Rules (Mandatory for Every Release)

1. **Always target the fork repo `-R stewart-lhc/clash-timers`** for all `gh release` commands (`gh` defaults to upstream `Kuswaa/clash-timers`, which you must NEVER target for releases).
2. **Build & Archive Dual APKs**:
   - Bump `versionCode` and `versionName` in `app/build.gradle.kts` (`<version>-custom`).
   - Run `./gradlew archiveRelease` (or `.\gradlew.bat archiveRelease` on Windows).
   - This outputs BOTH:
     - `CCBuddy-<version>.apk` (versioned archive)
     - `CCBuddy-latest.apk` (canonical latest APK, overwritten every release)
   - Keep R8 disabled (`optimization.enable = false`) for Android 10 compatibility, and keep signing credentials outside the repo in `~/.android-signing/clashtimers/keystore.properties`.
3. **Upload BOTH APKs to GitHub Release**:
   - Use `tools/publish_release.ps1` (or pass both `CCBuddy-<version>.apk` and `CCBuddy-latest.apk` to `gh release create` / `gh release upload ... --clobber` with `-R stewart-lhc/clash-timers`).
   - Uploading `CCBuddy-latest.apk` with the exact same filename on every latest release guarantees the landing page's permanent direct download URL:
     `https://github.com/stewart-lhc/clash-timers/releases/latest/download/CCBuddy-latest.apk`
     always points to the newest signed APK without modifying the URL.
4. **Update & Redeploy the Landing Page (`https://cc-buddy.pages.dev`)**:
   - Append the new version entry (version, title, date, versionCode, APK filename, byte size, SHA-256, ZH/EN changelog highlights) to `site/public/data/changelog.json`.
   - **Plain, Player-Friendly Changelog Copy (Mandatory):** Every user-facing changelog entry in `site/public/data/changelog.json` (and GitHub Release descriptions) MUST describe features and bug fixes purely from a player's perspective — NEVER include source code names, class/method/API names, layout/resource/file names, internal OS cache names, database migration terms, or implementation jargon.
   - Update the fallback version/size metadata in `site/public/index.html` and `site/public/app.js` if applicable.
   - Redeploy to Cloudflare Pages using `cf` CLI (never Wrangler):
     ```powershell
     cd site
     npm run deploy
     ```
   - Verify `https://cc-buddy.pages.dev` and `https://github.com/stewart-lhc/clash-timers/releases/latest/download/CCBuddy-latest.apk` after deployment.
