# Anime HUD Widget — Cumulative Changelog & Fix Log

All versions stacked chronologically (newest on top). Previous versions are kept intact.

## v1.2.3 (Pre-release)
- fix(widget): auto-responsive dp scaling for default and high DPI

---

## v1.2.2 (Pre-release)
### Bug Fixes
- **OTA Updater**:
  - Fixed SemVer pre-release comparison (`comparePre`), tightened pre-release tag detection, and removed cross-channel downgrade prompts.
  - Accepted newer releases from Google Drive manifest fallback and ensured HTTP connections close in `finally`.
  - Consolidated background channel checks inside `MainActivity.onResume()` and skipped empty offline notifications.
  - Guarded active same-tag downloads (`CoroutineStart.LAZY` + `isActive`), separated `CancellationException` from error notifications, switched to `STOP_FOREGROUND_REMOVE`, wrapped `notify()` against `SecurityException`, and guarded `startActivity()` calls during install.
  - Verified APK existence, matching tag, and newer version before showing **Install**; cleaned completed notification actions and added `Update` / `Retry` labels.
- **Widgets & Layouts**:
  - Set `root_dim` default visibility to `gone`, rounded `compact_dim` corners, and aligned `-- km/h` in `widget_anime.xml`.
  - Removed overriding `android:padding="4dp"` on `media_overlay` in `widget_media_only.xml`.
  - Fixed custom background padding (`padPx = 0`) for `widget_media_box` / `widget_media_box_1x2`, prevented vertical stretching on `compact_wall_bg`, and enabled tap-to-toggle on `play_wave_ring`.
- **Avatar, Crop & Localization**:
  - Stopped storing large Base64 PNG backups in SharedPreferences when disk save succeeds (with automatic migration of legacy entries), added image downsampling (`max 1600px`), HTTP timeouts/User-Agent/disconnect, and `Rect` bounds clamping.
  - Restored centered defaults (`0.5f`), rule-of-thirds grid (`/3f`), and clamped `cropRect` in `CropTouchView.kt`.
  - Passed `locale(ctx)` to `String.format`, added missing `ota_stable_suggest` translations (ID/JA/ZH), and updated `about_footer` credit to `Gemini`.

---

## v1.1.15 (Pre-release)
- **Avatar**:
  - Pan now uses 0–100 with center 50 (`(cx-50)/50`), can drag left/right/up/down.
  - `fitCenter` + rounded bitmap 18% (no clipToOutline), zoom min 100%.
- **Custom Background Wallpaper (CBW)**:
  - Orientation detection fixed (`Configuration.ORIENTATION_LANDSCAPE`) → live ratio no longer crazy.
  - Render uses exact widget inner size (minus 8dp) with cover + rounded 16% + dim baked.
  - `root_wall_bg` uses `fitXY` → rounded corners visible on all widgets, no stretch.
  - Pan uses center 50, can drag left/right/up/down.
  - Preview height 240dp, ratio follows live Full HUD ratio.
- **Version Bump**: `versionName = 1.1.15`, `versionCode = 21`.

---

## v1.1.14 (Pre-release)
- **Custom Background Wallpaper (No Stretch)**:
  - Renders using exact live widget dimensions from `AppWidgetManager` (min/max dp) minus 8dp padding — no guessed snap ratios.
  - `root_wall_bg` uses `centerCrop`; preview ratio follows live main widget ratio (`main_ratio`).
- **Avatar Full HUD & Avatar+Clock**:
  - Restored pan/zoom in Avatar screen (single HUD profile, min zoom 100%, clamped pan).
  - Rounded output 18% + `centerCrop` + `bg_avatar` + `clipToOutline` → no dark top/bottom gaps.
- **Widget Spacing**:
  - Root padding 8dp + `root_glass` layer; glass/bg hidden automatically when custom wallpaper is active.
- **Auto-refresh after OTA Update**:
  - Added `PackageReplacedReceiver` for `ACTION_MY_PACKAGE_REPLACED` & `BOOT_COMPLETED` that automatically refreshes all widgets after install/update.
  - Old Avatar Box widget (provider removed in v1.1.13) is automatically removed by Android launcher.
- **Repo Cleanup**:
  - Removed accidental Termux dump files from repository.
- **Version Bump**: `versionName = 1.1.14`, `versionCode = 20`.

---

## v1.1.13 (Pre-release)
- **Avatar Box Fully Removed**:
  - `AvatarOnlyWidgetProvider` removed from AndroidManifest; existing widget on home screen must be removed manually once.
- **Avatar Full HUD & Avatar+Clock Fixed**:
  - Avatar `ImageView` uses `centerCrop` + `bg_avatar` rounded + `clipToOutline`.
  - Rendered avatar bitmap uses 18% corner radius (baked), so no top/bottom dark gap or clipping.
- **Custom Background Wallpaper Per-Ratio (No Stretch)**:
  - Background rendered per snapped widget ratio (0.5 / 0.75 / 1 / 1.5 / 2 / 3 / 4) with cover crop, rounded 16% corners, dim baked.
  - Preview screen no longer locked to 2.5:1 — free pan/zoom for any ratio.
- **Widget Spacing**:
  - Root `widget_root` padding set to 4dp on all widgets for cleaner separation between widgets on home screen.
- **Version Bump**: `versionName = 1.1.13`, `versionCode = 19`.

---

## v1.1.12 (Pre-release)
- **Avatar Simplified**:
  - Removed Avatar Box (Only) menu & separate profile from Settings; single Avatar menu now controls all avatar widgets.
  - Avatar render is automatic cover + center with rounded corners (512×512), no manual pan/zoom that caused clipping/black gaps.
  - Avatar ImageView uses `fitCenter` so the rounded square fits cleanly with no side/top/bottom black bars.
- **Custom Background Wallpaper Fixed**:
  - Restored 1200×480 cover crop (2.5:1) + rounded 12% corners baked into bitmap — no more stretching on 1×1 / 2×1 / 1×2 / 2×2 widgets.
  - `root_wall_bg` uses `fitXY` full-bleed; dim overlay stays rounded.
- **Version Bump**: `versionName = 1.1.12`, `versionCode = 18`.

---

## v1.1.11 (Pre-release)
- **Avatar Fix (Full HUD + Avatar Box)**:
  - All avatar `ImageView`s use `fitCenter` with rounded 512×512 output.
  - `AvatarProfileStore.renderAvatar` now reads transform (`cx/cy/z`) with clamped pan & min zoom 100% (resets broken legacy zoom values).
  - Avatar Box remains locked to 2×1 / 1×2 target cells + resizable.
- **Custom Background Wallpaper Rounded on ALL Widgets**:
  - `HudBgManager.getRoundedBitmapForSize(ctx, w, h)` renders wallpaper per actual widget size (no more stretching on 1×1 / 2×1 / 1×2 / 2×2).
  - Rounded corners baked into bitmap (radius 12% of min side) + dim overlay baked (replaces unreliable `clipToOutline` / `root_dim`).
  - Root padding moved off root container so wallpaper is full-bleed edge-to-edge.
- **2 Independent Avatar Settings**: Avatar (Full HUD) & Avatar Box (Only) remain separate profiles.
- **Version Bump**: `versionName = 1.1.11`, `versionCode = 17`.

---

## v1.1.10 (Pre-release)
- **Avatar Fill Fix (Full HUD & Avatar Box)**:
  - All widget avatar `ImageView`s now use `centerCrop` so images fill the widget slot (no side/top/bottom gaps on 2×1 & 1×2, no stretching).
  - `AvatarProfileStore` enforces minimum zoom 100% and clamps pan inside cover bounds, preventing transparent/black margins after zooming or dragging.
- **Separate Avatar Profiles**:
  - Full HUD / Avatar+Clock use `hud` profile.
  - Avatar Box (Only) uses `only` profile (falls back to `hud` if empty).
- **Version Bump**: `versionName = 1.1.10`, `versionCode = 16`.

---

## v1.1.9 (Pre-release)
- **2 Separate Avatar Menus in Settings**:
  1. **Avatar Full HUD** → controls Full HUD & Avatar+Clock (Avatar + Clock + Weather + TWS).
  2. **Avatar Box (Only)** → controls Avatar Only widget (2×1 / 1×2 / 2×2).
- **Independent Preview & Free Crop per Menu**:
  - Each menu opens `AvatarActivity` for its own profile (`hud` vs `only`).
  - Separate image, zoom (40%–450%), pan, gallery/URL upload.
  - Changing one profile does not affect the other.
- **Widget Wiring**:
  - Full HUD / Media Box / Avatar+Clock use profile `hud`.
  - Avatar Only uses profile `only` (falls back to `hud` if empty).
- **Legacy Avatar Fallback**: existing avatar saved by older versions still loads under `hud` profile.
- **Version Bump**: `versionName = 1.1.9`, `versionCode = 15`.

---

## v1.1.8 (Pre-release)
🎆 **Anime HUD Widget — v1.1.8 «Full Stacked Log & Stability Polish» (Pre-release)**

- **Includes all v1.1.7 fixes & features**:
  - **OTA Channel Separation**: Stable Release (`v1.1`) vs Pre-release (`v1.1.x`), strictly separated with recommendation to use Stable Release.
  - **Custom Background Wallpaper Crash Fix**: Safe `View` casts in `BackgroundActivity` + null-safe bitmap preview.
  - **Custom Background Wallpaper**: Free pan (1 finger) & zoom (2 fingers), 40%–450%, full-bleed & rounded square across all widgets.
  - **Full HUD & Avatar Only**: Removed `fitCenter` auto-shrink; free cover crop, zoom & pan.
  - **2 Independent Avatar Settings**: `Full HUD Avatar` and `Avatar Only` with separate image, zoom, and pan.
  - **Responsive Avatar Only**: Dynamically re-renders bitmap when resized (2×1 / 1×2 / 2×2).
- **Version Bump**: `versionName = 1.1.8`, `versionCode = 14`.
- **Cumulative Stacked Logs**: Complete changelog & per-version logs from early releases stacked in `log/`.

---

## v1.1.7 (Pre-release)
🎆 **Anime HUD Widget — v1.1.7 «Dual Avatar Settings, Free Crop, Rounded Custom BG, OTA Channel Fix & Crash Fix» (Pre-release)**

- **OTA Channel Separation (Stable vs Pre-release)**:
  - Stable Release channel strictly checks & downloads stable releases only (e.g. `v1.1`); never picks pre-release tags.
  - Pre-release channel strictly checks & downloads pre-release builds only (e.g. `v1.1.6`, `v1.1.7`).
  - No cross-channel fallback; both channels always recommend the Stable Release variant.
- **Custom Background Wallpaper**:
  - Fixed crash in Background screen (safe `View` casts + null-safe bitmap preview).
  - Free pan (1 finger) & zoom (2 fingers), 40%–450%.
  - Full-bleed & rounded square across all widgets.
- **Full HUD & Avatar Only**:
  - `fitCenter` removed; free cover crop, zoom & pan.
- **2 Independent Avatar Settings**:
  1. **Full HUD Avatar**
  2. **Avatar Only**
- **Responsive Avatar Only**: Bitmap dynamically re-renders when resized (2×1 / 1×2 / 2×2).
- **Version bump**: `versionName = 1.1.7`, `versionCode = 13`.

---

## v1.1.6 (Pre-release)
🎆 **Anime HUD Widget — v1.1.6 «Polish Avatar, HUD & Custom BG» (Pre-release)**

- **Avatar + Clock & Avatar Only**: Rounded corners 96px + `bg_avatar` 20dp radius
- **Avatar Only (2×1 / 1×2)**: `fitCenter` scaleType prevents head cropping
- **Avatar Crop**: Zoom range expanded to 60%–300% with adjusted crop bounds
- **HUD + Media Box**: Wider weather panel & wind pill so `km/h` never clips, single-line text & tighter padding
- **Custom Background Wallpaper**: Applied to ALL widgets (`root_wall_bg` + `root_dim` layers)
- **OTA Stable Channel Fix**: Properly detects stable tag (`v1.1`) and suggests switching to stable release when a pre-release is installed; manual pre-release check still tracks the latest pre-release tag

---

## v1.1.5 (Pre-release)
- Weather & TWS standalone 1×1 compact + thicker TWS bars
- Avatar crop with pan/pinch zoom + rounded square corners
- Full HUD wind single-line (no wrap)
- Live media time updates per second in Media Box / HUD Media Box
- New app icon (Adaptive) + repo icon assets/icon-HUB/icon.jpg

---

## v1.1.4 (Pre-release)
> **Waveform Always Visible + HyperOS QS Media Box + Bigger HUD Box + Split OTA Buttons + No Seek Gestures**

---

## ✨ What's Fixed & Added in v1.1.4

### 🎵 Media Player & Media Box
- Waveform now **always visible** in Media Player (compact mode only hides artist name)
- **Anime Media Box (`2×2`)** redesigned to match HyperOS QS style:
  - Full-bleed album art background + dark scrim
  - Song title & artist top-left, output/TWS icon top-right
  - Clean Prev / Play-Pause / Next controls
  - Track duration (`00:00` / `00:00`) at bottom corners
- **Anime HUD + Media Box (`5×2`)** square Media Box enlarged to fill top panel height (`114dp` / `match_parent`)
- **Removed seek/scrub popup & wave-zone tap scrubbing** — tapping media area no longer opens `SeekActivity` or jumps track position

### 🔄 OTA Update — 2 Buttons & Fixed Manual Behavior
- **Left Button (`Check OTA Update`)** — checks GitHub release only, never downloads
- **Right Button (`Download Update`)** — checks & downloads APK when newer version exists
- Auto modes still auto-download when newer build found

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.1.3 (Pre-release)
> **Compact Widgets + Big Avatar Full-Height + QS-Style Media Box + HUD Media Box**

---

## ✨ What's New in v1.1.3
- 📐 **Compact Widget Sizes**:
  - Anime Avatar Only `1×1`, Anime TWS `2×1`, Anime Weather `3×1`, Anime Avatar & Clock `3×1`, Anime Media Player `4×1`, Anime HUD Widget `4×2`
- 🖼️ **Big Full-Height Avatar** in **Anime Avatar & Clock** (matches Avatar Only size)
- 🌦️🎧 **Compact Weather & TWS** with tighter padding & smaller typography
- 🎵 **Adaptive Media Player** — hides waveform & artist when height <= 95dp to prevent text overlap; shows full waveform when resized taller
- 📦 **New: Anime Media Box (`2×2`)** — HyperOS QS-style square media player widget (album art background, title, artist, output icon, Prev/Play/Next)
- 🧩 **New: Anime HUD + Media Box (`5×2`)** — Full HUD variant with Avatar replaced by QS Media Box + Clock + Weather + TWS (no on/off toggle needed)
- 🔄 Instant layout update via `onAppWidgetOptionsChanged`

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.1.2 (Pre-release)
> **4-Mode OTA Selector + 6 Separate Widget Providers (Weather & TWS Separated)**

---

## ✨ What's New in v1.1.2

### 🔄 OTA Update Modes (4 Options)
- **Manual Update — Stable Release**
- **Manual Update — Pre-release**
- **Auto Update — Stable Release**
- **Auto Update — Pre-release**

### 🧩 6 Separate Widgets in Launcher Picker
1. **Anime HUD Widget** — Full HUD (Avatar + Clock + Weather + TWS + Media Player)
2. **Anime Avatar & Clock** — Avatar combined with large clock, date & sync dot
3. **Anime Avatar Only** — Standalone avatar widget
4. **Anime Weather** — Weather card only (temp, range, humidity, wind, location)
5. **Anime TWS** — TWS battery widget only (L/R bars + connection status)
6. **Anime Media Player** — Standalone media player widget with waveform & controls

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.1.1 (Pre-release)
> **OTA Fix Build — Do Not Re-download APK When Already on Latest Version**

---

## 🐛 Fixes
- 🚫 **No more re-download when already up-to-date** — OTA only downloads when a newer version exists
- 🧹 Removed misleading "tap again to re-download" hint
- ✅ Strict guard: `hasUpdate && apkUrl != null`
- 🔒 Stable vs Pre-release channel comparison fixed

---

## 🧪 Pre-release Test Flow
1. Install `v1.1.0` (or older `v1.1`).
2. Open **Settings → Update OTA** → choose **Auto Update — Pre-release**.
3. App detects `v1.1.1` and downloads it.
4. Install `v1.1.1`, check OTA again → shows latest version, **no download triggered**.

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.1 (Stable)
> **4-Language Support (English / Bahasa Indonesia / 日本語 / 中文) + Localized Widget & Weather**

---

## ✨ What's New in v1.1
- 🌐 **4 International Languages** — Switch instantly in **Settings → Language** (`EN`, `ID`, `JA`, `ZH`)
- ⚙️ **Localized Settings Hub** — Menu titles, subtitles, dialogs & buttons follow selected language
- 🕒 **Localized Widget Status** — Sync dot, playing track, media idle text & TWS status translated
- 🌦️ **Localized Weather Descriptions** — Clear, Drizzle, Rain, Snow, Thunderstorm & more in 4 languages
- 🔄 **Instant Widget Refresh** — Widget updates immediately after changing language

---

## 🛠️ Commit Changelog
- **feat: add 4-language switcher (EN/ID/JA/ZH) + localize widget & weather**  
  Added `LangManager`, language picker dialog, vector language icon, localized widget & weather strings.  
  🔗 Commit: [`e2da90c`](https://github.com/aifuID/AnimeWidget/commit/e2da90c)
- **fix: restore valid XML layout & add 4-language section to README**  
  Restored valid `activity_main.xml`, fixed release build, and added 4-language section to README.  
  🔗 Commit: [`6f198a8`](https://github.com/aifuID/AnimeWidget/commit/6f198a8)

---

## 📦 Upgrade Notes
- Already on official signed `v1.0`? Install `v1.1` directly or use **Settings → Update OTA → Check OTA Update**.
- Coming from an older debug build? Uninstall first, then install `v1.1`.

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.1.0 (Pre-release)
> **Pre-release Test Build — Manual & Auto OTA Update Modes + Release / Pre-release Channel**

---

## ✨ What's New in v1.1.0 (Pre-release)
- ⚙️ **OTA Update Modes** in **Settings → Update OTA**:
  - **Manual Update (Stable Release)** — checks & downloads only when button is pressed
  - **Auto Update — Stable Release** — automatically checks & downloads stable releases on app open
  - **Auto Update — Pre-release** — automatically checks & downloads pre-release builds from GitHub
- 🏷️ **Smart Version Comparison** — compares semver (`v1.1`, `v1.1.0`, pre-release tags) accurately
- 📥 **Auto Download** — auto modes trigger DownloadManager directly when new version is found
- 🌐 **Localized OTA Strings** — all new OTA mode texts available in EN / ID / JA / ZH

---

## 🧪 Pre-release Notes
This build is published under the **Pre-release** channel to test:
- Detection of pre-release updates via `Auto Update — Pre-release`
- Stable channel ignoring pre-release builds (`Manual` / `Auto Release` stays on stable release)
- Seamless download via DownloadManager

---

## 👑 Credits
- **Founder / Lead Developer:** aifu-ID
- **Developer / Maintainer:** aifu-ID
- **AI Assistant / Co-developer:** DeepSeek
- **GitHub:** [aifuID/AnimeWidget](https://github.com/aifuID/AnimeWidget)
- **Telegram:** [t.me/FunArAi](https://t.me/FunArAi)

---

## v1.0 (Stable)
- ci: build signed release APK using keystore secrets
- chore: ignore keystore and base64 secrets
- ci: force update release body with RELEASE_NOTES.md
- docs: display full 14-image screenshot gallery in README
- docs: grand concise English changelog + rename APK to Anime-HUB-Widget.apk
- docs: full detailed changelog in release + English README + workflow auto changelog
- docs: translate README to English
- release: v1.0 + adaptive icon, wallpaper text rename, screenshots, README, OTA release
- fix: compact root transparent, circular play button, crisp about icons & HD github avatar
- fix: compact bg height 124dp + dynamic sync dot + about icons (github/deepseek/telegram)
- fix: compact bg follows top panel + vector icons for settings & weather
- fix: enlarge & center clock, keep custom background in compact mode
- rebuild: full clean project with morph settings hub + compact widget mode

---

