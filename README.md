<p align="center">
  <img src=".github/assets/banner.png" alt="Nonton Indo: aplikasi nonton anime, film, dan drama dari situs streaming Indonesia" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/badge/Download-APK-FF4D5E?style=for-the-badge&logo=android&logoColor=white" alt="Download APK"></a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 6.0+">
  <img src="https://img.shields.io/badge/Lisensi-GPL--3.0-6C63FF?style=for-the-badge" alt="Lisensi GPL-3.0">
</p>

<p align="center">
  <a href="#tampilan">Tampilan</a> ·
  <a href="#fitur">Fitur</a> ·
  <a href="#cara-pasang">Cara pasang</a> ·
  <a href="#pindah-dari-cloudstream">Pindah dari CloudStream</a> ·
  <a href="#pertanyaan-umum">Pertanyaan umum</a> ·
  <a href="#untuk-developer">Untuk developer</a>
</p>

---

## Apa itu Nonton Indo?

<img src=".github/assets/logo.svg" alt="Logo Nonton Indo" width="96" align="right">

**Nonton Indo** adalah aplikasi Android untuk menonton anime, donghua, film, series, dan drama dari situs streaming Indonesia, semuanya dalam satu tempat.

Aplikasi ini dibangun dari [CloudStream](https://github.com/recloudstream/cloudstream), lalu tampilannya dirombak total supaya lebih rapi, lebih cepat dipakai, dan berbahasa Indonesia. Begitu dibuka pertama kali, ekstensi dari repo [Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo) (Otakudesu, Kuramanime, Oploverz, Idlix, LK21, dan lainnya) langsung terpasang, jadi kamu bisa langsung nonton tanpa setting apa-apa.

> [!NOTE]
> Nonton Indo **tidak menyimpan atau mengunggah video apa pun**. Semua konten diambil langsung dari situs pihak ketiga lewat ekstensi. Nonton Indo bukan aplikasi resmi CloudStream; laporkan masalah di [Issues](../../issues), bukan ke tim CloudStream.

---

## Tampilan

<p align="center">
  <img src="docs/screenshots/beranda.jpg" alt="Beranda" width="24%">
  <img src="docs/screenshots/detail.jpg" alt="Halaman detail" width="24%">
  <img src="docs/screenshots/episode.jpg" alt="Daftar episode" width="24%">
  <img src="docs/screenshots/pencarian.jpg" alt="Pencarian" width="24%">
  <br><sub>Beranda, halaman detail, daftar episode dengan progres tonton, dan pencarian ke semua sumber sekaligus</sub>
</p>

<p align="center">
  <img src="docs/screenshots/feed.jpg" alt="Feed tanpa batas" width="24%">
  <img src="docs/screenshots/riwayat.jpg" alt="Riwayat tontonan" width="24%">
  <img src="docs/screenshots/sumber.jpg" alt="Pilih sumber" width="24%">
  <img src="docs/screenshots/pengaturan.jpg" alt="Pengaturan" width="24%">
  <br><sub>Feed yang terus dimuat saat di-scroll, riwayat tontonan, pilihan sumber, dan pengaturan</sub>
</p>

<p align="center">
  <img src="docs/screenshots/player.jpg" alt="Player video" width="90%">
  <br><sub>Player: subtitle, kualitas, lompat 10 detik, kunci layar, dan ganti server</sub>
</p>

<p align="center">
  <img src="docs/screenshots/tablet.jpg" alt="Tampilan tablet landscape" width="90%">
  <br><sub>Di tablet dan layar lebar, menu pindah ke samping. Tampilan juga menyesuaikan HP kecil, landscape, dan Android TV</sub>
</p>

---

## Fitur

### Nonton

- **Satu aplikasi, banyak situs.** Anime, donghua, film, series, dan drama dari sekitar 20 situs Indonesia lewat ekstensi Nonton Indo.
- **Langsung siap pakai.** Repo dan ekstensi Nonton Indo otomatis terpasang di pembukaan pertama.
- **Pilih server dan kualitas.** Kalau satu server lambat atau mati, tinggal ganti ke server lain.
- **Player lengkap.** Subtitle, kecepatan putar, lompat opening, gestur kecerahan dan volume, serta mode gambar-dalam-gambar.
- **Download.** Simpan episode untuk ditonton offline.

### Beranda yang rapi

- **Sorotan** judul pilihan, dengan warna latar yang menyesuaikan poster.
- **Lanjutkan nonton** dari menit terakhir, lengkap dengan garis progres.
- **Daftarku** dengan label status: Ditonton, Rencana, Ditunda, Berhenti, Selesai.
- **Feed tanpa batas** yang tidak membosankan: grid, kartu pilihan, daftar, dan kartu lebar bergantian. Bisa diganti ke mode daftar saja.
- **Badge episode** ("Eps 12") dan rating langsung di poster.
- **Balik ke atas sekali tap.** Sudah scroll jauh ke bawah? Tap tombol Beranda lagi, langsung kembali ke paling atas.

### Riwayat dan data

- **Riwayat tontonan permanen.** Judul yang sudah tamat tetap ada di riwayat.
- **Beberapa profil** dalam satu aplikasi, masing-masing dengan riwayat dan Daftarku sendiri.
- **Cadangkan dan pulihkan** data ke file, untuk pindah HP.
- **Sinkron ke AniList, MyAnimeList, dan Simkl** (opsional).

### Lainnya

- Tema gelap dengan aksen merah dan font Plus Jakarta Sans.
- Menyesuaikan HP kecil, HP besar, tablet, landscape, dan **Android TV** (bisa pakai remote).
- Konten 18+ **mati secara default**. Bisa dinyalakan di Pengaturan › Umum.
- Bisa dipasang berdampingan dengan CloudStream resmi.

---

## Cara pasang

1. Buka halaman [**Releases**](../../releases/latest), lalu download file `.apk` di bagian **Assets**. Cukup satu file untuk semua HP dan Android TV.

2. Buka file APK yang sudah didownload. Kalau muncul peringatan, izinkan **"Instal aplikasi tidak dikenal"** untuk browser atau file manager yang kamu pakai.
3. Buka **Nonton Indo**, tunggu sebentar sampai ekstensi selesai terpasang, lalu pilih sumber di beranda.

> [!TIP]
> Kalau beranda kosong, ketuk tombol sumber di beranda lalu pilih situs lain. Situs streaming kadang sedang down atau ganti alamat.

**Syarat:** Android 6.0 atau lebih baru. Android TV juga didukung.

---

## Pindah dari CloudStream

Data dari aplikasi CloudStream bisa dibawa ke Nonton Indo lewat file cadangan:

1. Di **CloudStream**: buka Settings › Updates and Backup › **Back up data** (atau di bahasa Indonesia: Update dan Cadangan › Cadangkan data).
2. Di **Nonton Indo**: buka Pengaturan › Update dan Cadangan › **Pulihkan data dari cadangan**, lalu pilih file tadi.

Yang ikut pindah: riwayat dan posisi tonton, Daftarku, profil, daftar repo ekstensi, dan setelan.
Yang tidak ikut: ekstensinya sendiri (pasang ulang dari repo), login AniList/MAL/Simkl, dan file download.

---

## Pertanyaan umum

<details>
<summary><b>Apakah Nonton Indo gratis?</b></summary>

Ya, gratis dan open source. Tidak ada langganan.
</details>

<details>
<summary><b>Kenapa ada judul yang tidak bisa diputar?</b></summary>

Situs streaming sering ganti alamat atau sedang down. Coba server lain di halaman episode, atau ganti sumber. Kalau tetap tidak bisa, laporkan di [Issues repo ekstensi](https://github.com/ExtremeBoyGG/nonton-indo/issues).
</details>

<details>
<summary><b>Apakah aman? Kenapa harus mengizinkan "aplikasi tidak dikenal"?</b></summary>

Izin itu wajib untuk semua aplikasi yang dipasang di luar Play Store. Kode Nonton Indo terbuka di repo ini, jadi siapa pun bisa memeriksanya. Download APK hanya dari halaman Releases repo ini.
</details>

<details>
<summary><b>Apakah data saya disimpan di server?</b></summary>

Tidak. Riwayat, Daftarku, dan setelan hanya tersimpan di HP kamu. Untuk pindah HP, pakai Cadangkan dan Pulihkan data.
</details>

<details>
<summary><b>Apa bedanya dengan CloudStream?</b></summary>

Mesin di dalamnya sama (ekstensi, player, download). Bedanya: tampilan dirombak total dan berbahasa Indonesia, ekstensi Nonton Indo langsung terpasang, riwayat tontonan permanen, feed beranda baru, dan nama paket sendiri (`com.extremeboy.nontonindo`) sehingga bisa dipasang berdampingan dengan CloudStream.
</details>

---

## Untuk developer

Butuh JDK 17 dan Android SDK.

```sh
# APK uji coba
./gradlew assemblePrereleaseDebug
```

Hasilnya ada di `app/build/outputs/apk/prerelease/debug/`.

Ekstensi dikelola di repo terpisah: [ExtremeBoyGG/nonton-indo](https://github.com/ExtremeBoyGG/nonton-indo).

Mau ikut memperbaiki bug atau menambah fitur? Baca [panduan kontribusi](CONTRIBUTING.md) dulu.

---

## Lisensi dan kredit

Nonton Indo dibangun dari [CloudStream](https://github.com/recloudstream/cloudstream) karya para kontributor recloudstream, dan dirilis dengan lisensi yang sama, **GNU General Public License v3.0**. Lihat [LICENSE](LICENSE).

- README asli CloudStream disimpan di [UPSTREAM-README.md](UPSTREAM-README.md).
- Font Plus Jakarta Sans: lihat [FONTS-NOTICE.md](FONTS-NOTICE.md).
