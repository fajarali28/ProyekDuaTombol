# Cara memasang 5 lagu ke katalog aplikasi

Repositori: https://github.com/fajarali28/ProyekDuaTombol
Branch aplikasi: `version-23-menu-dropdown`

## Langkah unggah
1. Buka halaman Releases: https://github.com/fajarali28/ProyekDuaTombol/releases
2. Klik **Create a new release**.
3. Isi tag, misalnya `musik-v1`, dan judul `Katalog Musik v1`.
4. Unggah kelima file MP3 dari paket ZIP yang disiapkan.
5. Terbitkan release.
6. Salin URL **browser_download_url** masing-masing aset MP3.
7. Isi URL tersebut ke `catalog/music_catalog.json` pada field `url` setiap lagu. URL harus HTTPS langsung menuju file MP3, bukan halaman release.
8. Commit perubahan JSON ke branch `version-23-menu-dropdown`.

## Daftar file
- Hanya-UntukMu.mp3
- Sumpah-Mati.mp3
- Mantan-Terindah.mp3
- Romansa-Ke-Masa-Depan.mp3
- Sampai-Jumpa.mp3

## Catatan
Katalog aplikasi membaca `catalog/music_catalog.json`. Jangan mengisi URL contoh atau placeholder sebagai URL aktif. Pastikan kamu memiliki hak untuk menyediakan dan membagikan file audio tersebut kepada pengguna aplikasi.
