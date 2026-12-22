# DESIGN.md - AZENKIVO

## Identitas & Tujuan Produk
- **Produk:** AZENKIVO, aplikasi Android Native siaga tanggap darurat untuk warga dan relawan di wilayah aktif (mis. BPBD Kota Pekanbaru dan Satgas Kampus PCR).
- **Karakter visual:** Tenang, tegas, cepat dibaca dalam kondisi panik, bebas jargon teknis pemrograman, dan tanpa dekorasi berlebih.
- **Dial:** `ENERGY 1 / RHYTHM 2 / MOTION 1`
  - **ENERGY 1 (Tenang):** Aplikasi layanan darurat publik memprioritaskan ketenangan dan keterbacaan instan dibanding efek dramatis.
  - **RHYTHM 2 (Teratur dengan variasi terarah):** Tata letak konsisten antar layar (canvas terang, kartu datar 16dp) dengan titik fokus berbeda sesuai fungsi tiap tab (peta penuh di Tracking, tombol SOS menempel di Beranda, tab geser di Panduan).
  - **MOTION 1 (Minimal terarah):** Transisi standar sistem dan umpan balik sentuh ripple, ditambah satu animasi radar sinyal darurat kustom (`SiagaRadarView`) di Splash yang menegaskan identitas peta langsung & beacon SOS (tetap menghormati pengaturan reduced motion `ANIMATOR_DURATION_SCALE`).

## Palet Warna ("Batu", Sanzo Wada No. 245)
Palet dibatasi pada 3 warna fungsional utama + 1 aksen khusus peta/posko di atas permukaan netral (`R-29`), seluruh teks dan batas kontrol diuji menggunakan `contrast-check.py` (`R-25`):

| Token | Hex | Peran | Rasio Terukur |
|---|---|---|---|
| `brand` | `#34454C` | Slate utama: header Beranda, tombol utama, chip aktif, tab aktif | `9.99:1` (teks putih) |
| `brand_pressed` | `#263439` | Status tekan `brand` | - |
| `brand_tint` | `#EDF0F1` | Latar lembut wadah ikon dan badge netral | `8.72:1` (`brand` di atas tint) |
| `accent` / `accent_strong` | `#12354E` | Biru tua petugas/tracking: ikon hotline, pin petugas, badge ETA | `12.77:1` (putih), `9.99:1` (di atas `accent_tint`) |
| `danger` | `#A62C37` | Merah carmine khusus darurat: tombol SOS, pin laporan darurat, Ambulans 119 | `6.92:1` (teks putih) |
| `danger_strong` | `#84212B` | Merah gelap untuk teks error, badge darurat, teks tombol Keluar | `9.40:1` (di atas putih), `7.78:1` (di atas `danger_tint`) |
| `danger_stroke` | `#B34A55` | Garis batas kontrol merah outlined (tombol Keluar) | `5.21:1` (di atas putih), `4.89:1` (di atas canvas) |
| `posko` | `#819238` | Hijau zaitun khusus pin peta dan ikon Posko Evakuasi | `3.44:1` (grafis ikon putih) |
| `safety_green` / `status_online` | `#556221` | Hijau gelap untuk teks badge kapasitas posko dan status petugas siaga | `5.84:1` (di atas `#EFF2DF`), `6.66:1` (di atas putih) |
| `status_patrol` / `safety_orange` | `#7A5C20` | Amber gelap untuk status patroli dan ikon peringatan 3A | `5.37:1` (di atas `#F4EEDF`), `6.21:1` (di atas putih) |
| `canvas` / `surface` | `#F6F8F8` / `#FFFFFF` | Latar halaman dan permukaan kartu/panel | - |
| `ink` / `ink_secondary` | `#22303A` / `#56646B` | Teks utama dan teks pendukung | `13.53:1` / `6.12:1` (di atas putih) |
| `stroke` | `#D9DFE1` | Garis pemisah non-interaktif antar baris dan kartu | Dekoratif/pemisah |
| `stroke_control` | `#76848B` | Batas kontrol interaktif (kolom input, tombol outlined, chip, handle panel) | `3.86:1` (di atas putih), `3.62:1` (di atas canvas) |

## Tipografi
- **Font:** `Plus Jakarta Sans` (`jakarta_regular`, `jakarta_medium`, `jakarta_semibold`, `jakarta_bold`).
- **Alasan (`R-06`):** Geometris bersih dengan bukaan huruf lebar, angka jelas untuk nomor hotline (112, 119, 113, 115) dan koordinat/ETA, serta nyaman dibaca pada ukuran 12sp-28sp di layar ponsel.

## Motif Identitas & Struktur Layar
- **Satu titik fokus per layar:**
  - **Beranda:** Tombol `Kirim SOS` menempel di bawah (`danger`), didukung peta mini dan hotline 2x2 di atasnya.
  - **Live Tracking:** Peta interaktif OpenStreetMap layar penuh dengan pin berkode warna + ikon (merah laporan, hijau posko, biru petugas) dan panel bawah geser (`BottomSheetBehavior`).
  - **Panduan:** 3 tab geser (`P3K`, `Bencana`, `Fasilitas`) dengan jumlah nyata pada tiap tab.
  - **Laporan & Posko:** Daftar kategori dengan filter chip, cache perangkat untuk kondisi tanpa internet, dan tombol tambah mengambang.
  - **Profil:** Kartu identitas medis darurat (golongan darah, kontak keluarga, catatan medis) dan pilihan wilayah siaga.
- **Hierarki radius (`R-11`):** Kartu dan panel memakai `16dp` (`24dp` di sudut atas bottom sheet), tombol dan input memakai `12dp`, badge status `8dp`, dan tombol SOS memakai `28dp` agar langsung dibedakan dari tombol aksi biasa.
- **Alasan keputusan utama (`R-31`):**
  - Mode terang tetap (`forceDarkAllowed=false`) dipilih karena keterbacaan peta luar ruangan dan kontras nomor darurat di bawah cahaya matahari adalah prioritas utama aplikasi kebencanaan (`R-21`).
  - Kartu datar (`cardElevation="0dp"`) memisahkan konten tanpa bayangan berat; elevasi (`8dp`) hanya dipakai pada panel geser yang melayang di atas peta (`R-12`).
  - Seluruh komponen wajib modul praktikum (P1-P14) terintegrasi secara alami ke alur tanggap darurat.
