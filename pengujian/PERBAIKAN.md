# Daftar Perbaikan AZENKIVO (hasil pengujian 22 Des 2026)

Dokumen ini untuk agen AI (Antigravity). Kerjakan berurutan dari P1. Semua temuan berasal dari hasil pengujian
di `pengujian/hasil/` (unit test, SIT, E2E Espresso di HP OPPO CPH2113 Android 12, JMeter, Android Lint).

## Aturan saat memperbaiki

- Jangan menghapus atau mengganti nama ID view yang dipakai tes Espresso di `app/src/androidTest/.../e2e/AlurPenggunaE2eTest.kt`
  (mis. `btnLogin`, `etUsername`, `btnSos`, `btnBatalSos`, `fabAddLaporan`, `etJudul`, `btnSaveLaporan`, `btnEdit`, `btnDelete`, `btnLogout`, `tvGreeting`).
- Jangan mengubah teks pesan error di Login/Register/Form yang dicek tes, kecuali tesnya ikut diperbarui.
- Setelah selesai, jalankan `pengujian\UJI_AZENKIVO.bat` (pilihan 2, lalu 3 dengan HP tersambung). Semua harus LULUS.
- Kode tes ada di `app/src/test/.../unit`, `app/src/test/.../sit`, `app/src/androidTest/.../sit`, `app/src/androidTest/.../e2e`.

---

## P1. Server VPS mati sebentar hampir setiap menit (PALING PENTING)

**Bukti.** Server `https://azenkivo.kasihnama.my.id` membeku sekitar detik ke-44 sampai 49 setiap menit
(jam laptop WIB), bahkan saat hanya 25 pengguna:

| Jam | Kejadian |
|---|---|
| 18:27:44, 18:28:44, 18:30:44, 18:31:44 | semua request menggantung 14-19 detik |
| 18:29:04-18:29:35, 18:31:05-18:31:36 | semua request dibalas `502 Bad Gateway` selama 32 detik |
| 18:41:46 | E2E05 (daftar akun) gagal: aplikasi menampilkan "Pendaftaran Gagal" |
| 18:42:49-18:43:00 | E2E10 mendapat `HTTP 502` dari server |

Di luar jendela itu server cepat (median 75-95 ms, juga pada 200 pengguna).
Pola ini biasanya berarti ada pekerjaan terjadwal tiap menit yang me-restart PocketBase atau mengunci database SQLite-nya.

**Yang dicek di VPS (lewat SSH):**
```bash
crontab -l ; sudo crontab -l ; ls /etc/cron.d/
systemctl status pocketbase            # lihat jumlah restart & "Active since"
journalctl -u pocketbase --since "2026-12-22 18:27" --until "2026-12-22 18:33"
sudo dmesg -T | grep -iE "oom|killed process"
free -h ; df -h
# bila memakai Docker:
docker ps ; docker inspect <container> | grep -iA5 health ; docker logs --since 10m <container>
# bila memakai nginx/caddy di depan PocketBase:
sudo tail -n 100 /var/log/nginx/error.log
```

**Perbaikan yang dicari:** hapus/ubah cron yang me-restart PocketBase tiap menit, perbaiki healthcheck yang salah,
atau tambah RAM/swap bila proses dibunuh OOM. Backup database jangan tiap menit.

**Selesai bila:** `UJI_AZENKIVO.bat` pilihan 5 (JMeter) tidak ada lagi `502` dan tidak ada request > 5 detik,
dan pilihan 3 (E2E) lulus 12/12.

---

## P1. Keamanan: siapa pun bisa menambah, mengubah, dan menghapus laporan & posko tanpa login

**Bukti.** SIT06-SIT11 berhasil `POST`, `PATCH`, dan `DELETE` ke `laporan_darurat` dan `posko_evakuasi` tanpa token.
Aplikasi memang tidak pernah mengirim header `Authorization` (lihat `data/api/RetrofitClient.kt`, `OkHttpClient` tanpa interceptor),
jadi aturan API PocketBase dibiarkan publik. Orang luar bisa menghapus semua laporan darurat dengan satu skrip.

**Perbaikan aplikasi:**
1. Di `RetrofitClient`, tambah interceptor OkHttp yang membaca `auth_token` dari SharedPreferences `user_pref`
   dan mengirim `Authorization: <token>` bila tidak kosong. Signature `LaporanApiService` tidak perlu berubah.
2. Saat membuat laporan (form dan SOS), kirim juga `user_id` pembuat (field baru, mis. `pembuat`, relasi ke `users`, boleh kosong untuk Tamu).

**Perbaikan aturan API di dashboard PocketBase (`/_/`):**

| Koleksi | List/View | Create | Update/Delete |
|---|---|---|---|
| `laporan_darurat` | publik (`""`) | publik, agar SOS mode Tamu tetap jalan | `@request.auth.id != "" && pembuat = @request.auth.id` |
| `posko_evakuasi` | publik | `@request.auth.id != ""` | `@request.auth.id != ""` (atau khusus peran petugas) |
| `live_responders`, `tenants` | publik | hanya superuser (kosongkan/lock) | hanya superuser |

Untuk tombol **Batal SOS** dari mode Tamu (tanpa akun), pakai field tersembunyi (hidden) `kode_batal` acak yang disimpan di HP
saat SOS dibuat, lalu aturan delete mengizinkan bila kode cocok. Atau putuskan bahwa SOS Tamu hanya bisa dibatalkan petugas.

**Setelah ini, tes perlu diperbarui:** SIT06-SIT11 di `app/src/test/.../sit/ApiServerSitTest.kt` dan E2E10 harus login dulu
dan mengirim token. Tambahkan juga tes negatif baru: `DELETE` laporan tanpa token harus ditolak (`403`/`404`).

**Tambahan kecil:** `RetrofitClient.tenantFilter()` menyusun filter dengan string langsung (`"tenant_code='$code'"`).
Escape tanda kutip pada `code` agar tidak bisa disisipi filter lain.

---

## P2. Pesan error menyesatkan saat server gangguan

- `LoginActivity.cobaLogin()`: semua respons gagal (termasuk `502`, `500`, `429`) menampilkan
  "Email atau kata sandi salah". Tampilkan pesan itu hanya untuk `400`. Untuk `5xx` tampilkan
  "Server sedang sibuk, coba lagi sebentar atau masuk sebagai Tamu".
- `RegisterActivity.cobaDaftar()`: `5xx` menampilkan "Periksa kembali data yang diisi" padahal datanya benar (terjadi di E2E05).
  Bedakan `400` (data salah / email sudah dipakai) dengan `5xx` (server bermasalah).
- `RegisterActivity`: bila login otomatis setelah daftar gagal, aplikasi tetap menyimpan `isLogin = true` dengan token kosong.
  Sebaiknya arahkan ke halaman Login.

## P2. Cache offline laporan bisa memicu hapus/ubah dengan ID yang salah

`FragmentLaporan.loadData()`: saat offline, daftar diisi dari Room dengan `id = it.id.toString()` (ID lokal Room, mis. "3").
Tombol Ubah/Hapus tetap aktif, lalu memanggil API dengan ID lokal itu. Sembunyikan tombol Ubah/Hapus untuk data cache,
atau simpan ID server PocketBase di `LaporanEntity` (butuh migrasi Room versi 2).

## P3. SOS tanpa izin lokasi memakai koordinat perkiraan tanpa peringatan

`HomeFragment.kirimSosKeVps()`: bila GPS/izin lokasi tidak ada, SOS dikirim dengan titik default Pekanbaru (0.5071, 101.4478).
Beri tahu pengguna sebelum mengirim (mis. dialog "Lokasi tidak terdeteksi, kirim dengan perkiraan?") atau minta izin lokasi dulu.

---

## P3. Kualitas kode (Android Lint: 0 error, 207 warning)

Laporan lengkap: `pengujian/hasil/6-lint/lint-results-debug.html`. Prioritaskan:

| Jumlah | Jenis | Tindakan |
|---|---|---|
| 44 | HardcodedText | pindahkan teks di layout ke `strings.xml` |
| 40 | UnusedResources | hapus resource yang tidak dipakai |
| 19 | SetTextI18n | pakai string resource ber-placeholder, bukan gabung string di `setText` |
| 16 | UseKtx | pakai ekstensi KTX (`edit {}`, `toUri()`, dst.) |
| 15 | UseTomlInstead | pindahkan dependensi di `app/build.gradle.kts` ke `gradle/libs.versions.toml` |
| 14 | Overdraw | hapus background ganda di layout |
| 2 | NotifyDataSetChanged | `LaporanAdapter.kt:98`, `ResponderAdapter.kt:28` pakai `ListAdapter` + `DiffUtil` |
| 2 | ObsoleteSdkInt | `LiveLocationHelper.kt:31` cek SDK P tidak perlu (minSdk 29); gabung `mipmap-anydpi-v26` ke `mipmap-anydpi` |
| 2 | SmallSp | `fragment_home.xml:132`, `fragment_tracking.xml:146` teks 10sp, naikkan ke minimal 11-12sp |

Yang **tidak perlu diubah**: performa aplikasi sudah baik (cold start rata-rata 1,0 detik, Beranda 1,1 detik setelah splash,
memori 116 MB, scroll 1,4% frame tersendat).

---

## Catatan HP uji (bukan bug aplikasi)

HP OPPO/ColorOS menolak pemberian izin otomatis dari tes. Agar tes SOS memakai GPS sungguhan, nyalakan
**Opsi pengembang > Nonaktifkan pemantauan izin**, lalu cabut-colok kabel USB.
