<p align="center"><img src="docs/gambar/banner.webp" width="100%" alt="Artiin di HP Android: dokumen Word dan halaman komik yang sudah diterjemahkan ke bahasa Indonesia"></p>

<p align="center">
  <a href="https://github.com/musa-cmyk/artiin/releases/latest/download/Artiin.apk"><img src="docs/gambar/tombol-android.webp" height="62" alt="Unduh untuk Android"></a>
</p>

# Artiin

Terjemahkan dokumen, komik, gambar, halaman web, dan isi layar ke 59 bahasa. Setelah paket bahasanya diunduh, penerjemahan berjalan di HP tanpa internet. Gratis, tanpa iklan, dan open source.

Dibuat oleh **musa-cmyk · Ruang Digital** · [Dukung pengembangan](https://saweria.co/pixeldev) · [Lisensi GPL-3.0-or-later + NOTICE](#lisensi)

## Cara pakai

<table>
  <tr>
    <th width="50%">1. Unduh bahasa</th>
    <th width="50%">2. Pilih berkas</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/gambar/hp-1-bahasa.webp" width="250" alt="Tab Bahasa dengan Indonesia, Inggris, dan Jepang terpasang"></td>
    <td align="center"><img src="docs/gambar/hp-2-pilih.webp" width="250" alt="Dokumen Word siap diterjemahkan ke Indonesia"></td>
  </tr>
  <tr>
    <td align="center">Hanya bahasa yang Anda perlukan, sekitar 30 MB per bahasa</td>
    <td align="center">Bahasa asalnya dikenali otomatis</td>
  </tr>
  <tr>
    <th width="50%">3. Ambil hasilnya</th>
    <th width="50%">4. Perbaiki bila perlu</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/gambar/hp-3-hasil.webp" width="250" alt="Terjemahan selesai dan tersimpan di folder Download"></td>
    <td align="center"><img src="docs/gambar/hp-4-koreksi.webp" width="250" alt="Kotak untuk mengubah satu kalimat terjemahan"></td>
  </tr>
  <tr>
    <td align="center">Tersimpan sebagai berkas baru di <b>Download/Artiin</b></td>
    <td align="center">Ketuk satu kalimat, ubah, lalu simpan ulang</td>
  </tr>
</table>

## Komik dan gambar

Artiin membaca teks di setiap balon, termasuk tulisan Jepang tegak, lalu menuliskan terjemahannya di tempat yang sama.

<table>
  <tr>
    <th width="50%">Halaman asli</th>
    <th width="50%">Hasil Artiin</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/gambar/komik-asli.webp" width="380" alt="Halaman komik contoh dengan balon kata berbahasa Jepang"></td>
    <td align="center"><img src="docs/gambar/komik-terjemahan.webp" width="380" alt="Halaman yang sama dengan balon kata berbahasa Indonesia"></td>
  </tr>
</table>

## Terjemah layar

Tombol **A文** mengambang di atas aplikasi lain. Ketuk untuk menerjemahkan, ketuk lagi untuk menutup.

<table>
  <tr>
    <th width="50%">Sebelum</th>
    <th width="50%">Sesudah</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/gambar/layar-asli.webp" width="250" alt="Artikel berbahasa Jepang di browser dengan tombol Artiin mengambang"></td>
    <td align="center"><img src="docs/gambar/layar-terjemahan.webp" width="250" alt="Artikel yang sama dengan terjemahan Indonesia di atasnya"></td>
  </tr>
</table>

## Tema gelap

Mengikuti pengaturan tema di HP.

<table>
  <tr>
    <th width="50%">Dokumen</th>
    <th width="50%">Komik</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/gambar/gelap-dokumen.webp" width="250" alt="Hasil terjemahan dokumen dalam tema gelap"></td>
    <td align="center"><img src="docs/gambar/gelap-komik.webp" width="250" alt="Hasil terjemahan komik dalam tema gelap"></td>
  </tr>
</table>

<sub>Layar diambil langsung dari Artiin v1.0.26, dan terjemahannya adalah hasil mesin apa adanya. Cerita, komik, dan artikel di gambar adalah contoh buatan sendiri.</sub>

## Fitur

| Fitur | Keterangan |
|---|---|
| Dokumen | PDF, Word (.docx), EPUB, dan TXT. Berkas asli tidak pernah diubah |
| Komik dan gambar | Foto, halaman komik, webtoon, CBZ, dan PDF hasil scan. Disimpan sebagai gambar, CBZ, atau PDF |
| Terjemah layar | Tombol mengambang di atas aplikasi lain |
| Tab Web | Menerjemahkan teks atau gambar komik di halaman web, langsung di tempatnya. Tombol Asli untuk membandingkan |
| Buka dari link | Link berkas langsung, juga Google Drive, Google Docs, dan Dropbox yang dibagikan untuk umum |
| Teks | Ketik atau tempel, atau **Bagikan → Artiin** dari aplikasi lain |
| Bahasa | 59 bahasa. Diunduh hanya yang dipilih, dan bisa dihapus lagi |
| Glosarium | Istilah yang tidak diterjemahkan, misalnya nama, atau selalu diterjemahkan dengan kata tertentu |
| Riwayat | Dokumen dan komik tersimpan beserta progresnya, jadi bisa dilanjutkan setelah aplikasi ditutup |
| Banyak berkas sekaligus | Diterjemahkan berurutan dengan bahasa yang sama |
| Dwibahasa | Teks asli di atas setiap terjemahan, untuk TXT dan PDF |
| PDF ke Word | Hasil terjemahan PDF bisa disimpan sebagai Word supaya mudah diedit |
| Berjalan di latar | Dokumen panjang tetap diproses saat aplikasi ditutup |
| Suara dan percakapan langsung | Belum, direncanakan |

<details>
<summary><b>Cara tiap format diterjemahkan</b></summary>

- **Word:** diterjemahkan di tempat. Tata letak, tabel, gambar, serta header dan footer tetap. Format di tengah kalimat, misalnya satu kata tebal, mengikuti awal paragrafnya. Bahasa Arab, Persia, Ibrani, dan Urdu otomatis ditulis dari kanan ke kiri.
- **EPUB:** bab, gambar, dan daftar isi tetap. Huruf tebal atau miring di tengah paragraf menjadi teks biasa.
- **PDF:** teks dibaca per halaman, lalu disusun ulang menjadi PDF atau Word baru. Gambar dan tata letak kolom tidak ikut. PDF hasil scan dibuka lewat tab **Komik**.
- **TXT:** paragraf dan baris kosong tetap.
- **Komik dan gambar:** huruf yang bisa dibaca adalah Latin, Jepang, Korea, Mandarin, dan Devanagari. Teks Arab, Thai, Kiril, dan lainnya di dalam gambar belum bisa dibaca. Balon berlatar polos ditutup dengan warna balonnya; teks di atas gambar yang ramai diberi label.

Hasil disimpan di `Download/Artiin/` dengan nama `judul (Bahasa).ext`.

</details>

<details>
<summary><b>Batasan mesin offline</b></summary>

- Jumlah bahasa mengikuti Google ML Kit, yaitu 59 bahasa.
- Terjemahan antara dua bahasa yang sama-sama bukan Inggris, misalnya Arab dan Indonesia, melewati bahasa Inggris di dalam mesin. Hasilnya bisa sedikit kurang halus.
- Aplikasi yang melarang tangkapan layar, misalnya aplikasi bank dan sebagian komik berbayar, tidak bisa diterjemahkan dengan Terjemah layar.
- Situs yang melindungi gambarnya tidak bisa diterjemahkan di tab Web.

</details>

## Memasang di HP

1. Ketuk tombol **Unduh untuk Android** di atas. Berkas `Artiin.apk` versi terbaru langsung terunduh dan cocok untuk hampir semua HP sekarang.
2. Kalau gagal dipasang, ambil `Artiin-universal-….apk` di [Releases](../../releases/latest). Untuk HP lama 32-bit, ambil `Artiin-armv7-….apk`.
3. Buka berkas APK-nya, lalu izinkan **Instal dari sumber ini**.
4. Buka Artiin, masuk ke tab **Bahasa**, dan unduh bahasa asal serta bahasa tujuan.

Butuh Android 8.0 ke atas. Artiin tidak dirilis di Play Store. Versi baru diberitahukan lewat ikon lonceng dan bisa dipasang langsung di atas versi lama.

### Izin Terjemah layar di Android 15 ke atas

Android menahan izin ini untuk aplikasi yang dipasang dari berkas APK. Kalau muncul peringatan bahwa aplikasi tidak diberi akses:

1. Tekan **OK** pada peringatan itu.
2. Buka **Setelan → Aplikasi → Artiin**.
3. Ketuk titik tiga di kanan atas, lalu pilih **Izinkan setelan terbatas**.
4. Nyalakan lagi izin **Tampilkan di atas aplikasi lain**.

## Privasi

Penerjemahan berjalan di HP. Isi dokumen dan teks tidak dikirim ke mana pun, termasuk ke cadangan akun Google. Terjemah layar hanya menangkap layar saat tombolnya diketuk, dan tangkapan itu tidak disimpan.

Internet dipakai untuk mengunduh paket bahasa dari server Google, memeriksa pembaruan di GitHub, serta membuka link dan halaman web yang Anda minta. Pustaka ML Kit dapat mengirim statistik teknis anonim ke Google, tanpa isi teks.

## Dukung Proyek Ini

Artiin gratis, tanpa iklan, dan open source. Kalau aplikasi ini membantu, dukung pengembangannya lewat **[Saweria](https://saweria.co/pixeldev)**. Semua fitur tetap gratis.

<img src="docs/gambar/qr-saweria.webp" width="180" alt="Kode QR menuju halaman Saweria">

## Untuk pengembang

<details>
<summary><b>Build sendiri</b></summary>

```
cd android && ./gradlew :app:assembleRelease
```

Setiap perubahan kode di `main` diuji otomatis: logika dokumen dan teks, lalu komik, tab Web, dan Terjemah layar di emulator Android 14. Kalau semua lolos, GitHub Actions menerbitkan rilis `v1.0.N`. Perubahan pada README, `docs/`, dan `meta/` saja tidak menerbitkan versi baru.

Supaya setiap versi bisa dipasang menimpa versi sebelumnya, isi dua secret repo: `ARTIIN_KEYSTORE_B64` (keystore PKCS12 dengan alias `artiin`, dalam base64) dan `ARTIIN_KEY_PASS`.

Mesin terjemah dibuat lewat antarmuka `MesinTerjemah`, sehingga mesin online bisa ditambahkan nanti tanpa mengubah layar maupun pembaca dokumen.

</details>

<details>
<summary><b>Menulis pengumuman di ikon lonceng</b></summary>

Tulis di [`meta/info.json`](meta/info.json), lalu commit ke `main`. Aplikasi memeriksanya paling sering sekali per 6 jam.

| Kolom | Keterangan |
|---|---|
| `id` | Unik dan jangan diubah setelah terbit, misalnya `2027-01-05-fitur-baru` |
| `type` | `info`, `update`, atau `penting`. `penting` juga muncul sekali sebagai dialog saat aplikasi dibuka |
| `title`, `body`, `date` | Judul, isi, dan tanggal `TTTT-BB-HH` |
| `url` | Opsional, menampilkan tombol Buka |
| `minVersion`, `maxVersion` | Opsional, hanya tampil untuk versi dalam rentang itu |
| `pinned` | `true` berarti selalu di urutan teratas |

</details>

<details>
<summary><b>Memperbarui gambar di README</b></summary>

1. Jalankan workflow **Potret layar untuk README** di tab Actions, lalu unduh hasilnya (`potret`). Workflow ini memotret APK yang terakhir dirilis, dengan berkas contoh di `android/uji/demo`.
2. Rangkai dengan `python3 docs/gambar/susun.py <folder-gambar>`.

</details>

## Lisensi

Artiin © 2026 musa-cmyk · Ruang Digital, dirilis di bawah **GNU GPL-3.0-or-later** ([LICENSE](LICENSE)) dengan ketentuan tambahan di [NOTICE](NOTICE):

- Atribusi **"Dibuat oleh musa-cmyk · Ruang Digital"** dan tautan ke repo ini wajib tetap tampil di layar Tentang (pasal 7b).
- Izin tambahan untuk menggabungkan dengan pustaka Google ML Kit (pasal 7).

<details>
<summary><b>Komponen pihak ketiga</b></summary>

| Komponen | Lisensi |
|---|---|
| Google ML Kit Translation, Language ID, Text Recognition | Ketentuan ML Kit (bukan open source; lihat izin tambahan di NOTICE) |
| PdfBox-Android | Apache-2.0 |
| jsoup | MIT |
| Jetpack Compose, AndroidX, Kotlin Coroutines | Apache-2.0 |

</details>
