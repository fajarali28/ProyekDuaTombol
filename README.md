# Proyek Dua Tombol

Aplikasi Android sederhana dengan pilihan mood, musik, riwayat lokal, dan kamera.

## Privasi foto dan mode tanpa biaya

- Foto kamera disimpan di penyimpanan privat aplikasi pada perangkat.
- Foto dari galeri hanya dipakai untuk pratinjau sampai pengguna memilih tindakan.
- Tidak ada backend, cloud storage, dashboard admin online, atau pengiriman WhatsApp otomatis.
- Tombol **Bagikan** membuka menu berbagi Android. Pengguna sendiri memilih aplikasi dan penerima.
- Tidak diperlukan akun Cloudflare, nomor WhatsApp Business API, token server, maupun paket berlangganan.
- Foto lokal dapat hilang jika data aplikasi dihapus atau aplikasi di-uninstall. Simpan/cadangkan foto penting secara manual.

## Build APK

GitHub Actions membangun APK debug setiap ada push ke branch yang dikonfigurasi workflow.

Buka tab **Actions**, pilih workflow **Build Android APK**, lalu unduh artifact APK.
