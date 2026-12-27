## v1.1.8 (Pre-release)
🎆 **Anime HUD Widget — v1.1.8**


# Anime HUD Widget — Changelog & Fix Log

## v1.1.7 (Pre-release, versionCode 13)
- OTA Channel Separation: Stable channel only detects stable tags (`v1.1`), Pre-release channel only detects pre-release tags (`v1.1.x`). Both recommend using Stable Release.
- Custom Background Wallpaper: fixed crash in BackgroundActivity (safe View casts + null-safe preview); free pan & zoom (40%–450%), rendered full-bleed with rounded corners across all widgets.
- Full HUD & Avatar Only: removed `fitCenter` auto-shrink; free cover crop, zoom & pan.
- 2 Independent Avatar Settings: Full HUD Avatar and Avatar Only profiles with separate image/zoom/pan.
- Responsive Avatar Only: re-renders dynamically on resize (2×1 / 1×2 / 2×2).
- Version bump: `versionName = 1.1.7`, `versionCode = 13`.

## v1.1.6 (Pre-release, versionCode 12)
- Avatar + Clock & Avatar Only: rounded corners 96px + `bg_avatar` 20dp radius.
- Avatar Only (2×1 / 1×2): fitCenter scaleType prevents head cropping.
- Avatar Crop zoom expanded to 60%–300%.
- HUD + Media Box: wider weather panel & wind pill so `km/h` never clips; single-line text & tighter padding.
- Custom Background Wallpaper applied to all widgets (`root_wall_bg` + `root_dim`).
- Fixed XML parse error in `widget_hud_media_box.xml`.
- OTA Stable Channel fix: detects stable tag properly and suggests switching to stable when on pre-release.

## v1.1.5 (Pre-release)
- Weather & TWS standalone 1×1 compact + thicker TWS bars.
- Avatar crop pan/pinch zoom + rounded square corners.
- Full HUD wind single-line (no wrap).
- Live media time updates per second in Media Box / HUD Media Box.
- New adaptive app icon + repo icon assets.

## v1.1.4 (Pre-release)
- Waveform always visible in Media Player.
- Anime Media Box (2×2) redesigned to match HyperOS QS style.
- Clean Prev / Play-Pause / Next controls.
