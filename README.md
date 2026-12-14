# Jadwal Sekolah

Aplikasi Android sederhana untuk jadwal pelajaran Senin sampai Jumat, dengan widget home screen.

- Layar utama otomatis membuka hari ini dan menyorot pelajaran yang sedang berlangsung.
- Widget home screen menampilkan pelajaran berikutnya dan diperbarui di setiap pergantian jam pelajaran.
- Widget **Jadwal per hari**: tanpa latar, putih dan abu-abu. Ketuk Mon–Fri untuk melihat mata pelajaran hari itu (tanpa jam dan istirahat); setiap hari baru otomatis kembali ke hari ini.
- Mengikuti mode terang dan gelap.

## Unduh APK

Setiap push ke `main` membangun APK lewat GitHub Actions. Ambil yang terbaru di
[Releases](../../releases/latest), file `JadwalSekolah.apk`.

## Mengubah jadwal

Semua data jadwal ada di `app/src/main/java/id/jadwalsekolah/Schedule.kt`.
