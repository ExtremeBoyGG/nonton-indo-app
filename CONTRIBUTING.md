# Cara berkontribusi

Terima kasih sudah mau membantu Nonton Indo. Panduan ini menjelaskan cara melapor masalah, mengusulkan fitur, dan mengirim perubahan kode supaya cepat ditinjau dan digabung.

## Repo yang mana?

Nonton Indo terdiri dari dua repo. Pastikan kamu melapor atau mengirim perubahan ke tempat yang benar.

- **Repo ini (aplikasi):** tampilan, player, download, riwayat, pengaturan, dan semua yang ada di dalam aplikasi.
- **[ExtremeBoyGG/nonton-indo](https://github.com/ExtremeBoyGG/nonton-indo) (ekstensi):** situs sumber seperti Otakudesu, Idlix, atau Anichin. Judul tidak muncul, video tidak bisa diputar di satu situs, situs ganti alamat, atau mau minta situs baru, semuanya masuk ke sana.

Kalau masalahnya hanya terjadi di satu sumber, hampir pasti itu urusan repo ekstensi.

## Melapor bug

Cari dulu di [Issues](../../issues) apakah masalah yang sama sudah dilaporkan. Kalau sudah ada, tambahkan informasimu di sana daripada membuat laporan baru.

Laporan yang mudah ditindaklanjuti berisi:

1. **Versi aplikasi.** Tertulis di bagian bawah halaman Pengaturan.
2. **HP dan versi Android.** Contoh: Redmi Note 12, Android 14.
3. **Langkah untuk memunculkan masalah**, berurutan dari membuka aplikasi.
4. **Apa yang seharusnya terjadi** dan **apa yang terjadi**.
5. **Screenshot atau rekaman layar**, kalau masalahnya terlihat.
6. **Log**, kalau aplikasi force close. Buka Pengaturan › Update dan Cadangan › Tampilkan Logcat, lalu salin isinya.

Satu laporan untuk satu masalah. Kalau ada tiga masalah berbeda, buat tiga laporan.

## Mengusulkan fitur

Buka issue baru dan ceritakan **masalah** yang ingin diselesaikan, bukan hanya solusinya. "Saya sering scroll jauh di beranda dan capek balik ke atas" lebih membantu daripada "tambah tombol ke atas", karena bisa ada cara yang lebih baik untuk menyelesaikannya.

Untuk perubahan besar (layar baru, mengubah cara kerja fitur yang sudah ada), diskusikan dulu di issue sebelum mulai menulis kode, supaya kerjamu tidak sia-sia.

## Mengirim perubahan kode

### Persiapan

Yang dibutuhkan:

- JDK 17
- Android SDK (paling mudah lewat Android Studio)
- HP Android atau emulator untuk mencoba hasilnya

Langkahnya:

```sh
# 1. Fork repo ini di GitHub, lalu clone fork-mu
git clone https://github.com/<username>/nonton-indo-app.git
cd nonton-indo-app

# 2. Buat branch baru dari branch utama
git checkout -b fix/riwayat-tidak-tersimpan

# 3. Build APK uji coba
./gradlew assemblePrereleaseDebug
```

APK hasil build ada di `app/build/outputs/apk/prerelease/debug/`. Versi debug ini bisa dipasang berdampingan dengan versi rilis karena nama paketnya berbeda.

### Saat menulis kode

- **Satu pull request, satu topik.** Perbaikan bug dan fitur baru dikirim terpisah. PR kecil jauh lebih cepat ditinjau daripada PR besar.
- **Ikuti gaya kode di sekitarnya.** Jangan merapikan atau memformat ulang file yang tidak kamu ubah, karena itu membuat perubahan sebenarnya sulit dilihat.
- **Tandai perubahan terhadap kode CloudStream** dengan komentar `// Nonton Indo:` beserta alasannya. Aplikasi ini dibangun dari CloudStream dan rutin menarik pembaruan dari sana. Komentar ini membantu saat menggabungkan pembaruan, supaya perubahan kita tidak tertimpa.
  ```kotlin
  // Nonton Indo: tap Beranda lagi untuk kembali ke atas, feed-nya panjang
  binding?.navView?.setOnItemReselectedListener { ... }
  ```
- **Teks yang tampil di layar** ditulis di `app/src/main/res/values/strings.xml` (bahasa Inggris) dan `app/src/main/res/values-b+in/strings.xml` (bahasa Indonesia). Jangan menulis teks langsung di kode atau layout.
- **Jangan menambah library baru** tanpa dibahas dulu di issue. Setiap library menambah ukuran APK.
- **Jangan memasukkan kunci API, password, atau token** ke dalam kode.

### Sebelum mengirim

- [ ] Build berhasil tanpa error: `./gradlew assemblePrereleaseDebug`
- [ ] Sudah dicoba di HP atau emulator, termasuk alur yang kamu ubah dari awal sampai akhir
- [ ] Kalau mengubah tampilan, sudah dicek di layar HP biasa dan, kalau bisa, di tablet atau mode landscape
- [ ] Tidak ada file yang tidak sengaja ikut berubah (cek dengan `git status` dan `git diff`)

### Pesan commit

Pakai format singkat seperti ini, dalam bahasa Inggris:

```
fix: keep finished titles in watch history
feat: scroll home to top when Beranda is tapped again
docs: explain how to restore a CloudStream backup
```

Awalan yang dipakai: `feat` untuk fitur baru, `fix` untuk perbaikan bug, `docs` untuk dokumentasi, `refactor` untuk merapikan kode tanpa mengubah perilaku, dan `chore` untuk hal lain seperti build atau dependensi.

### Isi pull request

Di deskripsi PR, jelaskan:

- **Apa yang berubah** dan **kenapa**. Kalau menutup issue, tulis `Closes #nomor`.
- **Cara kamu mengujinya.** HP apa, langkah apa saja yang dicoba.
- **Screenshot sebelum dan sesudah** untuk setiap perubahan tampilan.
- **Penggunaan AI**, kalau ada. Boleh memakai AI, tapi kamu harus sudah mencoba kodenya sendiri dan bisa menjelaskan serta memperbaikinya kalau ada masukan. Baca [aturan penggunaan AI](AI-POLICY.md).

Setelah PR dikirim, mungkin ada permintaan perubahan. Itu hal biasa. Cukup push commit baru ke branch yang sama, PR-nya akan ikut diperbarui.

## Terjemahan

Sebagian besar teks aplikasi berasal dari CloudStream dan diterjemahkan lewat [Weblate CloudStream](https://hosted.weblate.org/engage/cloudstream/). Teks khusus Nonton Indo (yang namanya diawali `nk_` di `strings.xml`) diperbaiki langsung di repo ini lewat pull request.

## Lisensi

Nonton Indo dirilis dengan lisensi [GPL-3.0](LICENSE). Dengan mengirim kontribusi, kamu setuju kontribusimu dirilis dengan lisensi yang sama.
