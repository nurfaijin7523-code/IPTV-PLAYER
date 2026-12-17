# NURFA IPTV PLAYER (Android TV Box B866F & Android Mobile)

Aplikasi IPTV / M3U Player Native Android berbasis **Kotlin**, **Jetpack Compose**, **AndroidX Media3 ExoPlayer**, **Room Database**, dan **Jetpack DataStore**.


## Versi 1.2.0 — Perbaikan Remote Setbox B866F

1. **Pintasan ke Menu**: dari daftar channel tekan tombol **•••** (Menu) atau **⌫** (hapus) di remote untuk langsung menyorot tombol *Menu*, tanpa menekan Atas berkali-kali. Tombol **0** tetap untuk ♥ MY MIX; tombol Kiri tetap untuk menampilkan daftar channel dari fullscreen.
2. **Cari Channel dihapus** (mengganggu navigasi remote). Tombol urut A-Z/nomor dipindah ke baris tombol atas (di sebelah *Menu*).
3. **Fullscreen + tombol Kiri**: daftar channel kini tampil di kiri dan gambar otomatis menyesuaikan di sisi kanan (tidak lagi tertimpa dalam ukuran penuh).
4. **Tambah Playlist M3U** disederhanakan: tombol *Tempel* dan *Pilih dari GitHub* dihapus. Isi Nama → URL → *Simpan & Muat*. URL EPG hanya muncul bila menekan tombol **+ EPG**. (Download dari GitHub tetap ada di halaman Playlists.)
5. **Anti hang/stagnan**: pengaman fokus remote — bila elemen yang sedang disorot hilang (mis. channel dikeluarkan dari MY MIX, dialog tertutup), fokus otomatis dikembalikan sehingga remote tetap berfungsi. Penyaringan/pengurutan daftar channel juga dipindah ke thread latar.
6. **Atur MY MIX**: kolom *Kategori baru* dihapus dari dialog; kategori dibuat lewat tombol **＋ Kategori** di baris MY MIX.

7. **Batas GitHub 60/jam**: bila API GitHub menolak karena batas, daftar file `.m3u/.m3u8` otomatis diambil lewat jsDelivr (tanpa batas) untuk input `user/repo`; hasil juga di-cache selama aplikasi berjalan. Untuk input `username` saja tetap butuh API GitHub, jadi gunakan `user/repo`.

## Versi 1.1.0 — MY MIX Kategori, Input URL Mudah, Download dari GitHub

### 1. MY MIX dengan kategori sendiri
- Pilih chip **♥ MY MIX** → muncul baris kategori: **ALL** (bawaan, berisi semua channel MY MIX dari semua playlist) + kategori buatan sendiri (mis. *News*, *Olahraga*) + tombol **＋ Kategori** untuk membuat / ganti nama / hapus kategori.
- Memasukkan channel ke kategori: sorot channel lalu **tahan OK** (atau tekan **\***), atau di layar sentuh **tekan lama** / ikon folder. Centang kategori yang diinginkan; bisa juga membuat kategori baru langsung dari dialog itu.
- `0` / `Menu` / ♥ tetap menambah-menghapus channel dari MY MIX (ALL). Menghapus dari ALL otomatis mengeluarkannya dari semua kategori.
- Keanggotaan kategori disimpan berdasarkan URL stream, jadi tetap aman saat playlist di-refresh.
- Database naik ke versi 2 dengan migrasi (data playlist / favorit lama tidak hilang).

### 2. Input URL playlist lebih mudah
- Tombol **Tempel** mengambil URL dari clipboard.
- Link GitHub otomatis dirapikan: `github.com/.../blob/main/x.m3u` → link *raw*, link Gist → raw, bentuk singkat `user/repo/folder/file.m3u` → raw, baris baru hasil copy terpotong dibuang, `https://` ditambahkan bila hilang. Hasilnya ditampilkan sebagai pratinjau sebelum disimpan.
- Nama playlist otomatis diambil dari nama file bila dikosongkan.

### 3. Download playlist dari GitHub
- Playlists → **Download GitHub**. Ketik **username** (atau `user/repo`, atau tempel link repo) → pilih repository → centang satu / banyak file `.m3u` / `.m3u8` → **Download**.
- Username terakhir diingat. Playlist yang sudah pernah di-download diperbarui (tidak diduplikasi).
- Memakai GitHub API publik (batas 60 permintaan/jam tanpa login); hanya repository publik.
