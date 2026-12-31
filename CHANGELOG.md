## v1.4 « Lucid Stillness » (Stable Release)
> "Clear frames, quiet background checks, and crisp release notes—every v1.3.x polish unified into one stable release."

### Highlights & Improvements
- **Widget Framing & Portrait Lock**: Locked portrait widget dimensions and switched background scaling to `centerCrop` for cleaner framing (`v1.3.1`).
- **Channel-Aware OTA Notifications**: Separate localized alerts (`EN / ID / JA / ZH`) for Auto vs Manual checks and all 4 `Stable` / `Pre-release` channel vs installed build combinations, including *Waiting for Stable Release*.
- **Silent Auto-Check & Selection Consistency**: Restored `OtaUpdater.checkChannelAndNotifyAsync(this)` in `MainActivity.onResume()` to notify only on newer builds for the active channel, with unified `pickTargetUpdate()`, `isNewer()` guard, 5-minute fetch throttling, and 15-minute per-tag cooldown.
- **Quoted Release Notes UI & Error Handling**: Replaced raw Markdown in the `Release Notes` dialog with styled cards (channel pill badge, inline formatting, left accent quote bar), and ensured manual checks show failure alerts even when both GitHub and Drive manifest are unreachable.

---

## v1.3.3 (Pre-release)
> "Clearer channel alerts and cleaner quoted release notes."

### Bug Fixes & Improvements
- **Channel-Aware Notifications (`OtaStrings.kt`, `OtaNotifier.kt`)**: Fixed up-to-date notifications ignoring the selected release channel; all 4 combinations (`Stable`/`Pre-release` channel vs installed build) now have distinct localized messages (`EN / ID / JA / ZH`).
- **Quoted Release Notes Renderer (`OtaActivity.kt`)**: Replaced raw Markdown text in the `Release Notes` dialog with styled cards featuring a channel pill badge, inline bold/italic/code styling, and a left accent quote bar per detail.
- **OTA Check Fixes (`OtaUpdater.kt`)**: Unified `check()` with `pickTargetUpdate()`, fixed wrong *stable* copy on pre-release to pre-release updates, and added an `isNewer()` guard on the Stable-to-Pre-release hint.

---

## v1.3.2 (Pre-release)
### Bug Fixes & Improvements
- **OTA Notifications (`OtaStrings.kt`, `OtaNotifier.kt`)**: Added separate localized messages (`EN / ID / JA / ZH`) for Auto vs Manual checks and Stable Release vs Pre-release updates, plus up-to-date and check-failed notifications for manual checks.
- **Silent Auto-Check (`OtaUpdater.kt`, `MainActivity.kt`)**: Restored `OtaUpdater.checkChannelAndNotifyAsync(this)` in `MainActivity.onResume()` so auto-check only notifies when a newer version is available for the active channel (silent when up to date or error), with shared `pickTargetUpdate()` logic, 5-minute fetch throttling, and 15-minute per-tag cooldown.
- **Manual Error Notification (`OtaActivity.kt`)**: Manual check now shows the failure notification even when both GitHub and Google Drive manifest are unreachable.

---

## v1.3 (Stable Release)
### Highlights & Improvements
- **Media Box Cleanup**: Removed the duplicate vertical `Anime Media Box (1x2)` widget (`MediaBoxVerticalWidgetProvider`, `widget_media_box_1x2`, `widget_media_box_1x2_info`) so only one `Anime Media Box` (`2x1`) remains, locked to `resizeMode="none"`.
- **HUD + Media Box (`widget_hud_media_box`)**: Set default layout size to `4x1` (`minHeight`/`minResizeHeight` `40dp`, `targetCellHeight="1"`) with free `horizontal|vertical` resizing, removed the `110dp` cap on `qs_media_box`, switched to proportional `layout_weight` (`1.55 / 1.05 / 1.30 / 0.95`), lowered clock min size to `18sp`, switched custom wallpaper to `centerCrop`, and added `play_wave_ring` + partial updates.
- **Media Controls**: Enlarged `btn_prev` and `btn_next` touch targets and icons across HUD Media Box, Media Box `2x1`, and Media Only widgets, and fixed `btn_prev`/`btn_next` overflow inside HUD + Media Box.
- **Full HUD (`widget_anime`) & Weather `1x2`**: Enlarged avatar scale (`leftColW * 0.54`, `estTopH * 0.96`, max `108dp`), aligned left inset to `6dp`, balanced clock/panel proportions, made Full HUD permanent, and tightened `widget_weather_only_1x2` safe insets/spacing with compact wind format (`k/h`) clear of `24dp` corners.
- **Responsive Scaling, Avatar & OTA**: Added auto-responsive dp scaling for default/high DPI, remove custom avatar button with confirmation, HyperOS-style Media Box `2x1` with `24dp` corners, stable/pre-release channel separation with Drive+GitHub auto-mirror, manual OTA notify, progress notification, and i18n/stability fixes.

---

## v1.2.11 (Pre-release)
### Bug Fixes & UI Improvements
- **Media Box (`widget_media_box`)**: Removed the duplicate vertical `Anime Media Box (1x2)` widget (`MediaBoxVerticalWidgetProvider`, `widget_media_box_1x2`, `widget_media_box_1x2_info`) so only one `Anime Media Box` (`2x1`) remains, and locked it back to `resizeMode="none"`.

---

## v1.2.10 (Pre-release)
### Bug Fixes & UI Improvements
- **HUD + Media Box (`widget_hud_media_box`)**: Changed default layout size to `4x1` (`minHeight`/`minResizeHeight` `40dp`, `targetCellHeight="1"`) while keeping free `horizontal|vertical` resizing for larger home screen grids (e.g., `5x6`, `6x6`).
- **HUD + Media Box Scaling & Controls**: Removed the `110dp` runtime width cap on `qs_media_box` in `WidgetUpdater.kt`, switched column widths to proportional `layout_weight` (`1.55 / 1.05 / 1.30 / 0.95`), lowered clock min size to `18sp` to prevent truncation, switched custom wallpaper to `centerCrop`, and fixed `btn_prev`/`btn_next` overflow (`0dp` + `layout_weight="1"`, `30dp` height, `2dp` padding) for larger icons.
- **Media Box (`2x1` & `1x2`)**: Unlocked `resizeMode="horizontal|vertical"` while keeping default picker dimensions unchanged.

---

## v1.2.9 (Pre-release)
### Bug Fixes & UI Improvements
- **Media Controls**: Enlarged `btn_prev` and `btn_next` touch targets and icon size (`38dp`, `6dp` padding) across HUD Media Box, Media Box 2x1, and Media Only widgets to prevent accidental taps opening the music app.

---

## v1.2.8 (Pre-release)
### Bug Fixes & UI Improvements
- **Weather Only 1x2 (`widget_weather_only_1x2`)**: Tightened vertical spacing and padding (`6dp` top / `8dp` bottom, `1dp` pill padding, `2dp` side inset on pills) so the wind pill (`k/h`) never gets clipped while staying clear of the `24dp` bottom corners.

---

## v1.2.7 (Pre-release)
### Bug Fixes & UI Improvements
- **Weather Only 1x2 (`widget_weather_only_1x2`)**: Added safe insets (`8dp` sides/top, `12dp` bottom), vertically centered content so humidity/wind pills sit clear of the `24dp` bottom corners, and enabled compact wind format (`k/h`) for tall 1x2 mode.

---

## v1.2.6 (Pre-release)
### Bug Fixes & UI Improvements
- **Full HUD (`widget_anime`)**: Enlarged avatar scale (`leftColW * 0.54`, `estTopH * 0.96`, max `108dp`), aligned left inset to `6dp` (matching right edge of TWS card), and balanced clock column spacing/font scale.

---

## v1.2.5 (Pre-release)
### Bug Fixes & UI Improvements
- **Full HUD (`widget_anime`)**: Enlarged avatar (`74dp` XML default, scaled `50–84dp`) with `6dp` left inset and tighter `4dp` gap to the clock column.
- **Weather & TWS Background**: Removed double-layered `bg_subpanel_glass` from `top_panel` and aligned `bg_subpanel_glass.xml` (`#2410151C`, `1dp #22FFFFFF`, `18dp` radius) to match `media_card` concentric corners.
- **Media Controls**: Enlarged `btn_prev` and `btn_next` (`26dp/5dp` -> `30dp/3dp` padding) and widened `play_btn` horizontal spacing (`8dp` -> `10dp`).
- **Permanent Full HUD**: Locked Full HUD as the default permanent layout, removed the **Widget Display** menu (`rowDisplay`), `DisplayActivity`, `activity_display.xml`, `ic_set_display.xml`, legacy `compact_*` views, and 28 unused localization keys.

---

## v1.2.4 (Pre-release)
### Bug Fixes & UI Improvements
- **Full HUD (`widget_anime`)**: Balanced top panel vs media player height (`0.95` / `1.05` weights, removed hardcoded `124dp` height), aligned inner padding (`6dp`) with HUD Media Box, tightened media card vertical spacing so song title and artist always fit, and scaled avatar height proportionally.
- **Media Box (2x1)**: Reorganized layout in HyperOS style with full-width track title + output icon and artist on top, and centered controls flanked by playback timestamps below.
- **Corners (`24dp`)**: Fixed mismatched `16dp`/`22dp` corners on Weather Only, TWS Only, and standalone Media Box widgets using dedicated `24dp` rounded drawables matching custom wallpaper and glass frame radius.
- **App Update Notifications**: Removed automatic update notification check on app resume (`MainActivity.onResume()`) and restricted OTA status notifications in `OtaActivity` strictly to manual **Check for Updates** taps.
- **Avatar**: Confirmed custom avatar clear/remove button (`btnClearAvatar`) and responsive avatar sizing (included in changelog).

---

## [v1.1.6] — «Polish Avatar, HUD & Custom BG» (Pre-release) (2026-12-27)
- Rounded avatar, Avatar Only fitCenter, zoom 60-300%, HUD wind fix, custom bg on all widgets
---

# 📜 Changelog — Anime HUD Widget

## [v1.1.4] — «QS Media Box & 2-Button OTA» (Pre-release) (2026-12-26)

### Fixed / Added
- Waveform always visible in Media Player
- Redesigned Anime Media Box with QS HyperOS layout + track time
- Enlarged Media Box inside Anime HUD + Media Box
- Split OTA buttons: Check Only vs Download Update
- Removed seek/scrub popup & wave-zone tap scrubbing

📄 Full notes: [`release-notes/v1.1.4.md`](release-notes/v1.1.4.md)

---

## [v1.1.3] — «Compact, Big Avatar & Media Box» (Pre-release) (2026-12-26)

### Added / Fixed
- Compact widget sizes (1x1 Avatar, 2x1 TWS, 3x1 Weather, 3x1 Avatar+Clock, 4x1 Media, 4x2 Full HUD)
- Big full-height avatar in Avatar & Clock widget
- Adaptive media player anti-overlap for compact heights
- New Anime Media Box (2x2 QS HyperOS style) & Anime HUD + Media Box (5x2)

📄 Full notes: [`release-notes/v1.1.3.md`](release-notes/v1.1.3.md)

---

## [v1.1.2] — «MultiWidget & Dual Channel» (Pre-release) (2026-12-26)

### Added
- 4 OTA Modes: Manual Stable, Manual Pre-release, Auto Stable, Auto Pre-release
- 6 Widget Providers: Full HUD, Avatar & Clock, Avatar Only, Weather, TWS, Media Player

📄 Full notes: [`release-notes/v1.1.2.md`](release-notes/v1.1.2.md)

---
