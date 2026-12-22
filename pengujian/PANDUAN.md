# Pengujian AZENKIVO

Klik dua kali `UJI_AZENKIVO.bat`, lalu pilih nomor. Hasil tersimpan di `pengujian/hasil/`.

| No | Pengujian | Alat | Butuh HP | Lokasi kode |
|---|---|---|---|---|
| 2 | Unit test (UT01-UT21) | JUnit 4 | Tidak | `app/src/test/.../unit/` |
| 2 | SIT aplikasi ke server VPS (SIT01-SIT12) | JUnit + Retrofit | Tidak | `app/src/test/.../sit/` |
| 3 | SIT Room cache (SIT13-SIT16) | AndroidJUnit4 + Room | Ya | `app/src/androidTest/.../sit/` |
| 3 | E2E alur pengguna (E2E01-E2E12) | Espresso + Espresso-Intents | Ya | `app/src/androidTest/.../e2e/` |
| 4 | Performa aplikasi (cold start, memori, frame) | adb + PowerShell | Ya | `performa-aplikasi.ps1` |
| 5 | Uji beban & stres API (25/50/100/200 pengguna) | JMeter 5.6.3 | Tidak | `jmeter/azenkivo-api.jmx` |
| 6 | Analisis kode statis | Android Lint, konfigurasi SonarQube | Tidak | `sonar-project.properties` |

## Sebelum menyambungkan HP

1. Pengaturan > Tentang ponsel > ketuk **Nomor build** 7 kali.
2. Opsi pengembang: nyalakan **USB debugging**.
   - Xiaomi/Redmi/POCO: nyalakan juga **Instal via USB** dan **USB debugging (Pengaturan keamanan)**.
   - OPPO/realme (ColorOS): nyalakan **Nonaktifkan pemantauan izin** (Disable permission monitoring), lalu cabut-colok kabel.
3. Sambungkan kabel, pilih **Izinkan** di layar HP.
4. Buka kunci layar HP dan biarkan menyala selama pengujian.

## Catatan

- Data uji di server diberi penanda `UJI-SIT`, `UJI-E2E`, `UJI-JMETER` dan akun `uji.*@example.com`, lalu dihapus otomatis.
- Pengujian HP memasang ulang aplikasi debug. Setelah pilihan 3, aplikasi AZENKIVO di HP terhapus; pilihan 4 memasangnya lagi dalam mode Tamu.
- Animasi HP dimatikan sementara saat E2E dan dikembalikan setelahnya.
