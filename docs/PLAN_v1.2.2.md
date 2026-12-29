# Plan Log — Anime HUB Widget v1.2.2 (code 24)

Base saat ini: `v1.2.1` (`code 23`, commit `69bc3d6` di branch `feat/plan-bugfix-ui`).
Target rilis: `v1.2.2` (`code 24`).

## Daftar Fix Bug & Pembaruan (#1–#8)
1. **Avatar — Tombol/Menu Hapus Avatar**: Tambahkan aksi reset/hapus gambar avatar (bersihkan file/URL/cache/prefs, kembalikan ke default, perbarui preview & widget).
2. **OTA — Matikan Auto-Notif Saat Buka App**: Hapus pemicu notifikasi otomatis saat membuka aplikasi; notifikasi hanya muncul saat ada update baru sesuai jalur rilis (Stabil / Pra-rilis) atau saat dicek manual sesuai aturan.
3. **Jam & Tanggal/Status — Anti-Potong & Marquee**: Kunci ukuran teks jam agar tidak loncat/terpotong (`04:...`), rapikan format tanggal/sinkron, dan siapkan marquee untuk baris bawah.
4. **Cuaca & TWS — Radius & Lapisan Sudut**: Samakan corner radius dan lapisan background/overlay antar kartu agar tidak ada sudut/lapisan yang meleset.
5. **Proporsi Baris Media vs Avatar/Jam**: Seimbangkan `layout_weight`/lebar kolom pada baris gabungan agar tidak timpang.
6. **Surface Gelap Media Player**: Samakan gelap/scrim latar belakang Media Player dengan kartu lain (hindari alpha/tint pucat yang menembus wallpaper).
7. **Tipografi Weather Only & TWS Only**: Samakan gaya teks, ukuran, dan alignment dengan kartu/HUB lain (sinkron 4 bahasa).
8. **Media Player Box Only & Full HUB**: Pisahkan zona sentuh info lagu vs tombol kontrol, rapikan ruang kosong, tambahkan wave ring di tombol Play Full HUB, dan aktifkan marquee untuk judul/detail panjang.

## Checklist Verifikasi Sebelum Rilis
- [ ] `git status` & `git diff --stat` sesuai target (#1–#8).
- [ ] `./gradlew assembleDebug` / build lokal (jika ada) atau GitHub Actions hijau.
- [ ] Bump `release.properties` ke `1.2.2` (`code 24`) via `~/rilis-pre.sh`.
- [ ] Pastikan tag `v1.2.2` ter-push ke `origin` (pakai `push origin refs/tags/v1.2.2 --force` jika terputus).
- [ ] Tes install & OTA di POCO F6.
