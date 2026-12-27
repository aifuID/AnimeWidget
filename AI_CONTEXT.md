# AI_CONTEXT — Anime HUD Widget

- Repo: https://github.com/aifuID/AnimeWidget
- Package: com.aifu.animewidget (Kotlin, 100%)
- Current version: v1.1.8 (versionCode 14)
- Stable: v1.1 | Pre-release: v1.1.8
- Signing keystore: GitHub Secrets (DO NOT CHANGE)

## OTA Rules
- Stable (`v1.1`) = only checks Stable, always recommends Stable.
- Pre-release (`v1.1.8`) = only checks Pre-release.
- Never mix channels.

## Key Files
- `WidgetUpdater.kt` -> updates all widgets (`updateAllAsync`)
- `AvatarProfileStore.kt` -> 2 avatar profiles (`hud` & `only`), zoom 40-450%
- `HudBgManager.kt` & `BackgroundActivity.kt` -> custom BG wallpaper (IDs: `hudBgPreview`, `btnBack`, `btnHudBg`, `btnHudBgClear`)
- `OtaUpdater.kt` -> OTA GitHub Releases
- `CropTouchView.kt` -> pan/zoom

## Pitfalls (DO NOT REPEAT)
- Validate all XML before commit.
- `BackgroundActivity`: use `View`, never cast to `Button`.
- `OtaUpdater`: ensure `rel` is in scope before using it.
- `versionName` in `build.gradle.kts` uses `=`.
- Avatar must not use `fitCenter`; use free crop in Kotlin.
- Changelog & release notes must be English, stacked in `log/CHANGELOG.md`.

## New Release
Run: `./scripts/release.sh v1.1.9` (auto bump, log, tag, Pre/Stable, error log).
If Actions fails -> check `log/errors/INDEX.md`.
