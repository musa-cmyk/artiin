# Artiin

**Terjemahkan dokumen dan teks langsung di HP, tanpa internet.**

Dibuat oleh **musa-cmyk · Ruang Digital** · [☕ Dukung pengembangan](https://saweria.co/pixeldev) · Lisensi [GPL-3.0-or-later + NOTICE](#lisensi)

Aplikasi Android (8.0 ke atas). Tidak dirilis di Play Store: unduh APK dari [Releases](../../releases/latest).

## Fitur

| | |
|---|---|
| Kelola Bahasa | 59 bahasa, **diunduh hanya yang dipilih** (±30 MB per bahasa), bisa dihapus lagi. Opsi "Unduh hanya lewat Wi-Fi" |
| Terjemah dokumen | **PDF, Word (.docx), EPUB, TXT** dari bahasa apa pun ke bahasa apa pun yang terpasang |
| Deteksi bahasa | Bahasa asal bisa dikenali otomatis |
| Pratinjau berdampingan | Asli dan terjemahan per paragraf, ketuk untuk mengoreksi, lalu simpan ulang |
| Dwibahasa | Teks asli di atas setiap terjemahan (TXT dan PDF) |
| Berjalan di latar | Dokumen panjang tetap diproses saat aplikasi ditutup, dengan notifikasi progres; bisa dihentikan lalu dilanjutkan |
| Riwayat & progres tersimpan | Setiap dokumen disimpan di HP beserta progresnya; kalau aplikasi tertutup di tengah jalan, tinggal buka dari Riwayat lalu Lanjutkan |
| Banyak file sekaligus | Pilih beberapa file, diterjemahkan berurutan dengan bahasa yang sama |
| Glosarium | Istilah yang tidak diterjemahkan (nama, istilah agama) atau selalu diterjemahkan dengan kata tertentu |
| PDF → Word | Hasil terjemahan PDF bisa disimpan sebagai PDF atau DOCX yang bisa diedit |
| **Komik & gambar** (Fase 2) | Halaman komik, manga, webtoon, foto, CBZ, atau PDF hasil scan: teks di balon dibaca, diterjemahkan, lalu ditulis kembali di tempatnya. Bisa diperbaiki per balon, dan disimpan sebagai gambar, CBZ, atau PDF |
| **Buka dari link** | Tempel/bagikan link file (PDF, Word, EPUB, gambar, CBZ), termasuk link Google Drive/Docs dan Dropbox yang dibagikan untuk umum |
| **Tab Web** | Browser di dalam Artiin: terjemahkan teks halaman web di tempat, atau gambar komik/webtoon online yang sedang tampil. Tombol Asli untuk membandingkan, dan hasilnya bisa dibuka di tab Komik untuk disimpan |
| **Terjemah layar** | Tombol mengambang A文 di atas aplikasi lain: ketuk untuk menerjemahkan layar saat itu (butuh izin tampil di atas aplikasi lain dan izin rekam layar) |
| Terjemah teks | Ketik/tempel teks, atau Bagikan → Artiin dari aplikasi lain |
| Bagikan / Buka dengan | Kirim file dari pengelola file atau WhatsApp langsung ke Artiin |

Hasil disimpan sebagai **file baru** di `Download/Artiin/` dengan nama `judul (Bahasa).ext`. File asli tidak pernah diubah.

### Cara tiap format diterjemahkan

- **DOCX**: diterjemahkan di tempat. Tata letak, tabel, gambar, header/footer tetap. Format di tengah kalimat (satu kata tebal) mengikuti awal paragraf. Bahasa Arab/Persia/Ibrani/Urdu otomatis dibuat kanan-ke-kiri.
- **EPUB**: bab, gambar, dan daftar isi tetap. Huruf tebal/miring di tengah paragraf menjadi teks biasa.
- **PDF**: teks dibaca per halaman, lalu disusun ulang menjadi PDF A4 baru. Gambar dan tata letak kolom tidak ikut. PDF hasil scan (gambar) belum bisa dibaca; itu bagian Fase 2.
- **TXT**: paragraf dan baris kosong tetap.
- **Komik/gambar**: teks dibaca dengan ML Kit Text Recognition (modelnya sudah ada di dalam aplikasi, jadi langsung bisa dipakai tanpa internet; aksaranya dikenali otomatis, termasuk tulisan Jepang tegak). Huruf yang bisa dibaca: Latin, Jepang, Korea, Mandarin, Devanagari. Teks Arab, Thai, Kiril, dll. di gambar belum bisa dibaca. Balon berlatar polos ditutup dengan warna balonnya; teks di atas gambar rumit diberi label lembut.

### Izin untuk Terjemah layar (Android 15 ke atas)

Kalau muncul peringatan bahwa aplikasi tidak diberi akses: tekan OK, buka Setelan → Aplikasi → Artiin, ketuk titik tiga (⋮) → **Izinkan setelan terbatas**, lalu nyalakan izin "Tampilkan di atas aplikasi lain" lagi. Aplikasi yang melarang tangkapan layar (bank, sebagian komik berbayar) tidak bisa diterjemahkan.

### Keterbatasan mesin offline

- Jumlah bahasa mengikuti Google ML Kit (59 bahasa).
- Terjemahan antara dua bahasa yang sama-sama bukan Inggris (mis. Arab ↔ Indonesia) melewati bahasa Inggris di dalam mesin, jadi hasilnya bisa sedikit kurang halus.
- Mesin dibuat lewat antarmuka `MesinTerjemah`, sehingga mesin online bisa ditambahkan nanti tanpa mengubah layar maupun pembaca dokumen.

## Rencana

1. **Fase 1 (selesai):** Kelola Bahasa, terjemah dokumen, terjemah teks, riwayat, glosarium, banyak file, PDF → Word.
2. **Fase 2:** terjemah komik dan gambar, link online, tab Web, terjemah layar. Riwayat komik juga tersimpan.
3. **Fase 3:** suara: ucapan ke teks, teks ke suara, percakapan live dengan mikrofon.

## Privasi

Penerjemahan berjalan di HP. Isi dokumen dan teks tidak dikirim ke mana pun, termasuk ke cadangan akun Google. Terjemah layar hanya menangkap layar saat tombol A文 diketuk, dan tangkapan itu tidak disimpan. Internet hanya dipakai untuk mengunduh paket bahasa (server Google) dan memeriksa pembaruan aplikasi (`meta/info.json` dan GitHub Releases di repo ini). Pustaka ML Kit dapat mengirim statistik teknis anonim ke Google, tanpa isi teks.

## Pengumuman di lonceng notifikasi

Tulis di [`meta/info.json`](meta/info.json). Setiap item butuh `id` unik (mis. `2027-01-05-fitur-baru`), `type` (`info`, `update`, atau `penting`), `title`, `body`, `date`; opsional `url`, `minVersion`/`maxVersion` (hanya tampil untuk versi tertentu) dan `pinned`. Item `penting` muncul sekali sebagai dialog saat aplikasi dibuka. Aplikasi memeriksa paling sering sekali per 6 jam.

## Membangun

Setiap push ke `main` membangun APK lewat GitHub Actions dan menerbitkan rilis `v1.0.N`. Supaya setiap versi bisa dipasang menimpa versi sebelumnya, isi dua secret repo: `ARTIIN_KEYSTORE_B64` (keystore PKCS12 dengan alias `artiin`, di-base64) dan `ARTIIN_KEY_PASS`.

```
cd android && ./gradlew :app:assembleRelease
```

Sebelum rilis terbit, setiap perubahan diuji otomatis: logika dokumen dan teks, lalu komik, tab Web, dan Terjemah layar di emulator Android 14.

## Dukung Proyek Ini

Artiin gratis, tanpa iklan, dan open source. Kalau terbantu, dukung pengembangannya lewat [Saweria](https://saweria.co/pixeldev). Semua fitur tetap gratis.

## Lisensi

Artiin © 2026 musa-cmyk · Ruang Digital, dirilis di bawah **GPL-3.0-or-later** ([LICENSE](LICENSE)) dengan ketentuan tambahan di [NOTICE](NOTICE):

- atribusi "Dibuat oleh musa-cmyk · Ruang Digital" dan tautan ke repo ini wajib tetap tampil di layar Tentang (pasal 7b);
- izin tambahan untuk menggabungkan dengan pustaka Google ML Kit (pasal 7).

Komponen pihak ketiga:

| Komponen | Lisensi |
|---|---|
| Google ML Kit Translation, Language ID, Text Recognition | Ketentuan ML Kit (bukan open source; lihat izin tambahan di NOTICE) |
| PdfBox-Android | Apache-2.0 |
| jsoup | MIT |
| Jetpack Compose, AndroidX, Kotlin Coroutines | Apache-2.0 |
