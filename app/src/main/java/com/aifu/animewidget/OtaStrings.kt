package com.aifu.animewidget

import android.content.Context

object OtaStrings {
    private fun lang(ctx: Context): String = LangManager.getLang(ctx)

    fun t(ctx: Context, key: String, vararg args: Any): String {
        val table = when (lang(ctx)) {
            "id" -> ID
            "ja" -> JA
            "zh" -> ZH
            else -> EN
        }
        val raw = table[key] ?: EN[key] ?: key
        return if (args.isEmpty()) raw else try {
            String.format(LangManager.locale(ctx), raw, *args)
        } catch (_: Exception) {
            raw
        }
    }

    private val EN = mapOf(
        "ch_status_name" to "App Update Status",
        "ch_dl_name" to "App Update Downloads",
        "pre_title" to "⚠️ Pre-release (%s)",
        "pre_body_update" to "You are on %s (pre-release). Update to Release %s to avoid bugs.",
        "pre_body_wait" to "You are on %s (pre-release). Update to Release when available to avoid bugs.",
        "rel_title" to "✅ Stable Release (%s)",
        "rel_body_pre" to "You are on stable Release %s. Want to try new features? Get Pre-release %s in App Updates.",
        "rel_body_wait" to "You are on stable Release %s. Switch to Pre-release in App Updates for early builds.",
        "btn_keep_dl" to "Download Anyway",
        "btn_update_now" to "Update",
        "btn_retry" to "Retry",
        "btn_get_pre" to "Get Pre-release",
        "btn_install" to "Install",
        "btn_cancel" to "Cancel",
        "probe_testing" to "Testing GitHub vs Google Drive speed...",
        "probe_failed" to "Speed test failed — using fallback order",
        "dl_title" to "Downloading %s (%d%%)",
        "dl_title_wait" to "Preparing %s...",
        "dl_done_title" to "%s ready to install (100%%)",
        "dl_done_body" to "Downloaded via %s (%.2f MB). Tap Install to update.",
        "dl_fail_title" to "Update download failed (%s)",
        "dl_switch" to "%s slow/failed (%s), switching to backup mirror...",
        "dl_mirror_active" to "Mirror: %s",
        "dl_cancelled" to "Update download cancelled.",
        "install_perm" to "Allow 'Install unknown apps' to finish updating.",
        "no_mirror_url" to "No update download URL available (GitHub / Google Drive)."
    )

    private val ID = mapOf(
        "ch_status_name" to "Status Pembaruan",
        "ch_dl_name" to "Unduhan Pembaruan",
        "pre_title" to "⚠️ Versi Pre-release (%s)",
        "pre_body_update" to "Kamu masih di %s (pre-release). Update ke Release %s agar bebas bug.",
        "pre_body_wait" to "Kamu di %s (pre-release). Update ke Release saat tersedia agar bebas bug.",
        "rel_title" to "✅ Versi Release (%s)",
        "rel_body_pre" to "Kamu di Release stabil %s. Mau uji coba fitur baru? Unduh Pre-release %s lewat Pembaruan Aplikasi.",
        "rel_body_wait" to "Kamu di Release stabil %s. Untuk uji coba awal, pindah ke jalur Pre-release di Pembaruan Aplikasi.",
        "btn_keep_dl" to "Tetap Download",
        "btn_update_now" to "Update",
        "btn_retry" to "Coba Lagi",
        "btn_get_pre" to "Unduh Pre-release",
        "btn_install" to "Install",
        "btn_cancel" to "Batal",
        "probe_testing" to "Menguji kecepatan GitHub vs Google Drive...",
        "probe_failed" to "Uji kecepatan gagal — memakai urutan fallback",
        "dl_title" to "Mengunduh %s (%d%%)",
        "dl_title_wait" to "Menyiapkan %s...",
        "dl_done_title" to "%s siap dipasang (100%%)",
        "dl_done_body" to "Selesai lewat %s (%.2f MB). Ketuk Install untuk memperbarui.",
        "dl_fail_title" to "Gagal mengunduh pembaruan (%s)",
        "dl_switch" to "%s lambat/gagal (%s), pindah ke mirror cadangan...",
        "dl_mirror_active" to "Mirror: %s",
        "dl_cancelled" to "Unduhan pembaruan dibatalkan.",
        "install_perm" to "Izinkan 'Instal aplikasi tidak dikenal' untuk melanjutkan update.",
        "no_mirror_url" to "Tidak ada URL download pembaruan yang tersedia (GitHub / Google Drive)."
    )

    private val JA = mapOf(
        "ch_status_name" to "アプリ更新ステータス",
        "ch_dl_name" to "アプリ更新ダウンロード",
        "pre_title" to "⚠️ プレリリース (%s)",
        "pre_body_update" to "現在 %s（プレリリース）です。不具合回避のため安定版 %s に更新してください。",
        "pre_body_wait" to "現在 %s（プレリリース）です。安定版が公開されたらOTAで更新してください。",
        "rel_title" to "✅ 安定版リリース (%s)",
        "rel_body_pre" to "安定版 %s を使用中です。新機能を試すならアプリ更新からプレリリース %s を入手できます。",
        "rel_body_wait" to "安定版 %s を使用中です。先行ビルドはアプリ更新でプレリリースに切り替えてください。",
        "btn_keep_dl" to "続行ダウンロード",
        "btn_update_now" to "更新",
        "btn_retry" to "再試行",
        "btn_get_pre" to "プレリリース入手",
        "btn_install" to "インストール",
        "btn_cancel" to "キャンセル",
        "probe_testing" to "GitHub と Google Drive の速度を測定中...",
        "probe_failed" to "速度測定失敗 — 予備順で接続します",
        "dl_title" to "%s をダウンロード中 (%d%%)",
        "dl_title_wait" to "%s を準備中...",
        "dl_done_title" to "%s インストール準備完了 (100%%)",
        "dl_done_body" to "%s 経由で完了 (%.2f MB)。「インストール」を押してください。",
        "dl_fail_title" to "更新ダウンロード失敗 (%s)",
        "dl_switch" to "%s が低速/失敗 (%s)、予備ミラーへ切替中...",
        "dl_mirror_active" to "ミラー: %s",
        "dl_cancelled" to "更新ダウンロードを中止しました。",
        "install_perm" to "更新を完了するには「不明なアプリのインストール」を許可してください。",
        "no_mirror_url" to "更新ダウンロードURLがありません（GitHub / Google Drive）。"
    )

    private val ZH = mapOf(
        "ch_status_name" to "应用更新状态",
        "ch_dl_name" to "应用更新下载",
        "pre_title" to "⚠️ 预发布版本 (%s)",
        "pre_body_update" to "当前为 %s（预发布）。请更新至稳定版 %s 以避免问题。",
        "pre_body_wait" to "当前为 %s（预发布）。稳定版发布后请通过 OTA 更新。",
        "rel_title" to "✅ 稳定正式版 (%s)",
        "rel_body_pre" to "当前为稳定版 %s。想体验新功能？可在应用更新中下载预发布 %s。",
        "rel_body_wait" to "当前为稳定版 %s。如需抢先体验，请在应用更新中切换到预发布通道。",
        "btn_keep_dl" to "继续下载",
        "btn_update_now" to "更新",
        "btn_retry" to "重试",
        "btn_get_pre" to "下载预发布",
        "btn_install" to "安装",
        "btn_cancel" to "取消",
        "probe_testing" to "正在测速 GitHub 与 Google Drive...",
        "probe_failed" to "测速失败 — 使用备用顺序",
        "dl_title" to "正在下载 %s (%d%%)",
        "dl_title_wait" to "正在准备 %s...",
        "dl_done_title" to "%s 已可安装 (100%%)",
        "dl_done_body" to "已通过 %s 下载完成 (%.2f MB)，点击安装即可更新。",
        "dl_fail_title" to "更新下载失败 (%s)",
        "dl_switch" to "%s 较慢或失败 (%s)，正在切换备用镜像...",
        "dl_mirror_active" to "镜像: %s",
        "dl_cancelled" to "已取消更新下载。",
        "install_perm" to "请允许“安装未知应用”以完成更新。",
        "no_mirror_url" to "没有可用的更新下载地址（GitHub / Google Drive）。"
    )
}
