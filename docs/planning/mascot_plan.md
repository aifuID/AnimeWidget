# Planning Notes: Mascot Feature (Separate Module) — Anime HUB Widget
**Languages:** [English](#-english) | [Bahasa Indonesia](#-bahasa-indonesia) | [日本語](#-日本語) | [中文](#-中文)

**Date:** December 28, 2026  
**Status:** Initial Plan (Post-`v1.2 « Clean Frame »`)

---

## 🇬🇧 English

### 1. Goals & Core Principles
- Build **Mascot** as a **completely separate module** from **Avatar**.
- Keep **Avatar** and all stable `v1.2` features/layouts **untouched** until new inspiration arrives.
- Maintain Anime HUB Widget as a clean, lightweight, FOSS-compliant, and **100% non-root** project.
- Prevent `RemoteViews` crashes (`TransactionTooLargeException`) and preserve battery efficiency.

### 2. Independent `RemoteViews` Implementation
- **Separate Component:** Use a dedicated `ImageView` (`iv_mascot`) with its own resources, preferences, and no shared crop logic with Avatar.
- **Placement:** Inside `FrameLayout` / `RelativeLayout` (e.g., corner or panel edge) without shifting Avatar, clock, weather, TWS, or media player elements.
- **Default Off:** Controlled by a standalone toggle in Settings (`mascot_enabled`, default `false`) so the `v1.2 « Clean Frame »` look remains untouched when disabled.
- **Asset Sizing:** Use `setImageViewResource` or small resized `Bitmap`s (`128–256px`) to stay safe within the `RemoteViews` binder limit.
- **Interactivity:** Optional dedicated `setOnClickPendingIntent` (e.g., cycle pose on tap or open mascot settings).

### 3. Planned Mascot Options
1. **Corner Mascot Toggle:** Turn the mascot on/off independently without affecting other widget layers.
2. **State-based Pose:**
   - Idle: Relaxed / default pose.
   - Music Playing: Headphones pose.
   - Charging / Night: Charging or sleep/dim pose.

### 4. Limitations & References
- **Avatar** stays static as in `v1.2` (no GIF/video playback inside standard `RemoteViews`).
- `Emoji Battery: Status Bar DIY` is skipped (closed-source / non-root system status bar limits).
- Optional open-source reference: `hushino/akimeji-shimeji-and-padorus` for sprite/mascot concepts.

---

## 🇮🇩 Bahasa Indonesia

### 1. Tujuan & Prinsip Utama
- Maskot dibuat sebagai fitur **terpisah sepenuhnya** dari Avatar.
- Avatar dan seluruh fitur/layout yang sudah stabil di `v1.2` **tidak diganggu gugat** sampai ada inspirasi baru.
- Menjaga Anime HUB Widget tetap bersih, ringan, FOSS-compliant, dan **100% non-root**.
- Menghindari crash `RemoteViews` (`TransactionTooLargeException`) dan menjaga efisiensi baterai.

### 2. Konsep Implementasi Maskot di `RemoteViews` (Independen)
- **Komponen terpisah:** Menggunakan `ImageView` khusus (`iv_mascot`) yang tidak berbagi resource, preference, maupun alur crop dengan Avatar.
- **Penempatan:** Di dalam `FrameLayout` / `RelativeLayout` (misalnya di pojok kanan/kiri atau tepi panel) tanpa mengubah ukuran/posisi Avatar, jam, cuaca, TWS, atau media player.
- **Default Off:** Menggunakan toggle terpisah di Settings (`mascot_enabled`, default `false`) agar tampilan **Clean Frame** `v1.2` tetap utuh saat fitur tidak dipakai.
- **Manajemen ukuran:** Memakai `setImageViewResource` atau `Bitmap` kecil (`128–256px`) khusus aset maskot agar aman di binder `RemoteViews`.
- **Interaktivitas:** Bisa diberi `setOnClickPendingIntent` tersendiri (misalnya ganti pose saat di-tap atau buka menu maskot).

### 3. Opsi Fitur Maskot
1. **Corner Mascot Toggle:** Menyalakan/mematikan maskot secara independen tanpa memengaruhi tampilan lain.
2. **State-based Pose (Khusus Maskot):**
   - Idle: Pose santai / normal.
   - Musik Playing: Pose memakai headphones.
   - Charging / Malam: Pose charging atau sleep/dim.

### 4. Batasan & Referensi
- Avatar tetap statis seperti di `v1.2` (tidak diubah ke GIF/video di dalam `RemoteViews` standar).
- `Emoji Battery: Status Bar DIY` dilewati karena closed-source dan terbatas di non-root.
- Referensi open-source opsional: `hushino/akimeji-shimeji-and-padorus` untuk referensi sprite/maskot.

---

## 🇯🇵 日本語

### 1. 目的と基本方針
- マスコット機能は**アバターから完全に独立したモジュール**として作成する。
- アバターおよび `v1.2` で安定した既存機能・レイアウトは、新しいアイデアが出るまで**一切変更しない**。
- 軽量・クリーン・FOSS準拠・**100% 非Root** を維持する。
- `RemoteViews` のクラッシュ（`TransactionTooLargeException`）を防ぎ、バッテリー効率を守る。

### 2. `RemoteViews` での独立実装コンセプト
- **専用コンポーネント:** アバターとリソース・設定・トリミング処理を共有しない専用の `ImageView`（`iv_mascot`）を使用する。
- **配置:** `FrameLayout` / `RelativeLayout` 内の隅や端に配置し、アバター・時計・天気・TWS・メディアプレーヤーのサイズや位置に影響を与えない。
- **デフォルトOFF:** 設定画面に独立したトグル（`mascot_enabled`、初期値 `false`）を設け、無効時は `v1.2 « Clean Frame »` の表示をそのまま維持する。
- **画像サイズ管理:** `setImageViewResource` または小さくリサイズした `Bitmap`（`128–256px`）を使用し、Binder 制限内に収める。
- **インタラクション:** 専用の `setOnClickPendingIntent` を設定可能（タップでポーズ変更やマスコット設定を開くなど）。

### 3. 予定している機能オプション
1. **コーナーマスコット切り替え:** 他の要素に影響せず単独でオン/オフ。
2. **ステート別ポーズ:**
   - 待機時: 通常・リラックスポーズ。
   - 音楽再生中: ヘッドホン装着ポーズ。
   - 充電中 / 夜間: 充電・睡眠（暗め）ポーズ。

### 4. 制限事項・参考リポジトリ
- アバターは `v1.2` と同様に静止画のまま維持（標準 `RemoteViews` では GIF/動画の直接再生は不可）。
- `Emoji Battery: Status Bar DIY` はクローズドソースかつ非Root制限のため見送り。
- 参考オープンソース（任意）: `hushino/akimeji-shimeji-and-padorus`

---

## 🇨🇳 中文

### 1. 目标与核心原则
- 将**吉祥物（Mascot）**打造为与**头像（Avatar）完全独立**的模块。
- 在有新灵感之前，**不动**头像及 `v1.2` 中已稳定的所有功能与布局。
- 保持 Anime HUB Widget 简洁、轻量、遵循 FOSS 规范且 **100% 免 Root**。
- 避免 `RemoteViews` 崩溃（`TransactionTooLargeException`）并保持良好的电池续航。

### 2. `RemoteViews` 独立实现思路
- **独立组件:** 使用专用的 `ImageView`（`iv_mascot`），不与头像共享资源、偏好设置或裁剪逻辑。
- **布局位置:** 放置在 `FrameLayout` / `RelativeLayout` 的角落或边缘，不改变头像、时钟、天气、TWS 或媒体播放器的大小与位置。
- **默认关闭:** 在设置中添加独立开关（`mascot_enabled`，默认 `false`），关闭时保持 `v1.2 « Clean Frame »` 的纯净外观。
- **资源大小:** 使用 `setImageViewResource` 或缩小后的 `Bitmap`（`128–256px`），确保在 `RemoteViews` Binder 限制内安全运行。
- **交互性:** 可单独绑定 `setOnClickPendingIntent`（例如点击切换姿势或打开吉祥物设置）。

### 3. 计划中的功能选项
1. **角落吉祥物开关:** 独立开启或关闭吉祥物，不影响其他图层。
2. **状态姿势切换:**
   - 待机: 放松 / 默认姿势。
   - 播放音乐: 戴耳机姿势。
   - 充电 / 夜间: 充电或睡眠/暗色姿势。

### 4. 限制与参考
- 头像保持 `v1.2` 的静态显示（标准 `RemoteViews` 不支持直接播放 GIF/视频）。
- 因闭源及免 Root 系统状态栏限制，跳过 `Emoji Battery: Status Bar DIY`。
- 可选开源参考: `hushino/akimeji-shimeji-and-padorus`
