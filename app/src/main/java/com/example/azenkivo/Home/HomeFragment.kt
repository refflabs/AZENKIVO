package com.example.azenkivo.Home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.isEmpty
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.MainActivity
import com.example.azenkivo.DetailActivity
import com.example.azenkivo.R
import com.example.azenkivo.WebViewActivity
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.location.LiveLocationHelper
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.databinding.FragmentHomeBinding
import com.example.azenkivo.databinding.ItemLaporanDekatBinding
import com.example.azenkivo.ui.PetaHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val mintaIzinLokasiSos = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        if (hasil.values.any { it }) {
            Toast.makeText(requireContext(), R.string.home_gps_granted_sos, Toast.LENGTH_SHORT).show()
        }
    }

    // Data hotline untuk dialog "Semua"
    private val daftarNomor = listOf("112", "119", "113", "115")
    private val daftarHotline = listOf(
        "112 - Panggilan Darurat Umum",
        "119 - Ambulans / Medis",
        "113 - Pemadam Kebakaran",
        "115 - Basarnas (SAR)"
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // osmdroid harus disiapkan sebelum layout yang berisi MapView dibuat
        PetaHelper.siapkanKonfigurasi(requireContext())
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        // Judul bawaan disembunyikan, sapaan sudah ada di Toolbar
        (requireActivity() as AppCompatActivity).supportActionBar?.setDisplayShowTitleEnabled(false)

        // Sapaan dari SharedPreferences
        val sharedPref = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val username = sharedPref.getString("username", null)
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.home_default_name)
        binding.tvGreeting.text = getString(R.string.home_greeting, username)
        // Avatar: huruf pertama nama pengguna
        binding.tvAvatar.text = username.first().uppercaseChar().toString()
        if (username == getString(R.string.login_guest_name)) {
            binding.tvStatus.setText(R.string.home_status_guest)
        } else {
            binding.tvStatus.text = RetrofitClient.getTenantName(requireContext())
        }

        // Baris hotline -> buka aplikasi telepon
        pasangHotline(binding.card112, "112", R.string.home_112_label)
        pasangHotline(binding.card119, "119", R.string.home_119_label)
        pasangHotline(binding.card113, "113", R.string.home_113_label)
        pasangHotline(binding.card115, "115", R.string.home_115_label)

        binding.tvSemuaHotline.setOnClickListener { tampilkanSemuaHotline() }

        pasangTombolSos()
        siapkanPetaMini()

        // Baris info gempa -> halaman Info BMKG
        binding.bannerGempa.setOnClickListener {
            startActivity(Intent(requireContext(), WebViewActivity::class.java))
        }

        // Banner SOP -> pindah ke tab Panduan
        binding.btnBukaSop.setOnClickListener {
            (requireActivity() as MainActivity).bukaTab(R.id.panduan)
        }
        binding.cardBannerSop.setOnClickListener {
            (requireActivity() as MainActivity).bukaTab(R.id.panduan)
        }

        binding.btnToDetail.setOnClickListener {
            startActivity(Intent(requireContext(), DetailActivity::class.java))
        }
        binding.btnCobaLagiDekat.setOnClickListener {
            muatLaporanDekat()
        }
    }

    // Peta kecil sekitar pengguna: hanya untuk dilihat, ketuk -> tab Tracking
    private fun siapkanPetaMini() {
        PetaHelper.pasangGaya(binding.petaMini)
        binding.petaMini.controller.setZoom(14.0)
        binding.petaMini.controller.setCenter(PetaHelper.TITIK_PEKANBARU)

        binding.areaPetaMini.setOnClickListener {
            (requireActivity() as MainActivity).bukaTab(R.id.tracking)
        }
        binding.btnLihatPeta.setOnClickListener {
            (requireActivity() as MainActivity).bukaTab(R.id.tracking)
        }
    }

    private fun muatLaporanDekat() {
        val ctx = requireContext()
        val posisi = LiveLocationHelper.getBestLastKnown(ctx)
        if (binding.petaMini.overlays.isEmpty()) gambarPetaMini(emptyList(), posisi)
        if (binding.wadahLaporanDekat.isEmpty()) {
            binding.tvLaporanDekatInfo.setText(R.string.home_nearby_loading)
            binding.tvLaporanDekatInfo.isVisible = true
            binding.btnCobaLagiDekat.isVisible = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val daftar = RetrofitClient.service
                    .getLaporan(filter = RetrofitClient.tenantFilter(ctx)).items
                    .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                if (_binding == null) return@launch
                binding.btnCobaLagiDekat.isVisible = false
                gambarPetaMini(daftar, posisi)
                tampilkanLaporanDekat(daftar, posisi)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                // Daftar lama tetap tampil kalau sebelumnya sudah berhasil dimuat
                if (binding.wadahLaporanDekat.isEmpty()) {
                    binding.tvLaporanDekatInfo.setText(R.string.home_nearby_error)
                    binding.tvLaporanDekatInfo.isVisible = true
                    binding.btnCobaLagiDekat.isVisible = true
                }
            }
        }
    }

    private fun gambarPetaMini(daftar: List<Laporan>, posisi: Location?) {
        val ctx = requireContext()
        val peta = binding.petaMini
        peta.overlays.clear()

        daftar.forEach { laporan ->
            val pin = Marker(peta)
            pin.position = GeoPoint(laporan.latitude, laporan.longitude)
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            pin.icon = PetaHelper.buatPin(ctx, PetaHelper.ikonLaporan(laporan.judul), R.color.danger)
            peta.overlays.add(pin)
        }

        // Titik pengguna hanya digambar kalau GPS benar-benar punya posisi
        if (posisi != null) {
            val titik = GeoPoint(posisi.latitude, posisi.longitude)
            val penanda = Marker(peta)
            penanda.position = titik
            penanda.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            penanda.icon = PetaHelper.buatTitikUser(ctx)
            peta.overlays.add(penanda)
            peta.controller.setCenter(titik)
        } else if (daftar.isNotEmpty()) {
            peta.controller.setCenter(GeoPoint(daftar[0].latitude, daftar[0].longitude))
        }
        peta.invalidate()
    }

    // Dua laporan terdekat. Tanpa GPS: dua laporan terbaru, jaraknya dikosongkan
    private fun tampilkanLaporanDekat(daftar: List<Laporan>, posisi: Location?) {
        val terdekat = if (posisi != null) {
            daftar.sortedBy { hitungJarakMeter(posisi, it) }.take(2)
        } else {
            daftar.take(2)
        }

        binding.wadahLaporanDekat.removeAllViews()
        binding.tvLaporanDekatInfo.setText(R.string.home_nearby_empty)
        binding.tvLaporanDekatInfo.isVisible = terdekat.isEmpty()

        terdekat.forEach { laporan ->
            val baris = ItemLaporanDekatBinding.inflate(layoutInflater, binding.wadahLaporanDekat, true)
            baris.ivIkonLaporan.setImageResource(PetaHelper.ikonLaporan(laporan.judul))
            baris.tvJudulLaporan.text = laporan.judul
            baris.tvInfoLaporan.text = listOf(laporan.lokasi, waktuLalu(laporan.created))
                .filter { it.isNotBlank() }
                .joinToString(", ")
            baris.tvJarakLaporan.text =
                if (posisi != null) formatJarak(hitungJarakMeter(posisi, laporan)) else ""
            baris.root.setOnClickListener {
                (requireActivity() as MainActivity)
                    .bukaPetaDiLokasi(laporan.latitude, laporan.longitude, laporan.judul)
            }
        }
    }

    private fun hitungJarakMeter(posisi: Location, laporan: Laporan): Float {
        val hasil = FloatArray(1)
        Location.distanceBetween(
            posisi.latitude, posisi.longitude,
            laporan.latitude, laporan.longitude,
            hasil
        )
        return hasil[0]
    }

    // 180 -> "180 m", 2300 -> "2,3 km"
    private fun formatJarak(meter: Float): String {
        return if (meter < 1000) {
            "${meter.toInt()} m"
        } else {
            String.format(Locale.forLanguageTag("id-ID"), "%.1f km", meter / 1000)
        }
    }

    // Waktu server (UTC), contoh "2026-12-22 03:15:00.000Z" -> "2 jam lalu"
    private fun waktuLalu(created: String?): String {
        if (created.isNullOrBlank()) return ""
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        val waktu = runCatching { format.parse(created.replace("T", " ")) }.getOrNull() ?: return ""
        val menit = (System.currentTimeMillis() - waktu.time) / 60000
        return when {
            menit < 1 -> "baru saja"
            menit < 60 -> "$menit menit lalu"
            menit < 1440 -> "${menit / 60} jam lalu"
            else -> "${menit / 1440} hari lalu"
        }
    }

    // Klik baris -> dialer
    private fun pasangHotline(baris: View, nomor: String, @StringRes labelRes: Int) {
        baris.contentDescription = getString(R.string.home_call_desc, nomor, getString(labelRes))
        baris.setOnClickListener { bukaDialer(nomor) }
    }

    // Intent ACTION_DIAL: membuka aplikasi telepon dengan nomor terisi
    private fun bukaDialer(nomor: String) {
        val intent = Intent(Intent.ACTION_DIAL)
        intent.data = "tel:$nomor".toUri()
        startActivity(intent)
    }

    private fun tampilkanSemuaHotline() {
        // ArrayAdapter + simple_list_item_1 ditampilkan di dalam dialog
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_list_item_1,
            daftarHotline
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.home_dialog_hotline_title)
            .setAdapter(adapter) { dialog, position ->
                bukaDialer(daftarNomor[position])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.home_dialog_close) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun tampilkanDialogSos() {
        val ctx = requireContext()
        val punyaIzin = LiveLocationHelper.hasLocationPermission(ctx)
        val gpsAktif = LiveLocationHelper.isLocationEnabled(ctx)
        if (!punyaIzin || !gpsAktif) {
            val builder = MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.home_dialog_sos_title)
                .setMessage(R.string.home_dialog_sos_no_gps_message)
                .setIcon(R.drawable.ic_app_mark)
                .setPositiveButton(R.string.home_dialog_sos_send_approx) { dialog, _ ->
                    dialog.dismiss()
                    kirimSosKeVps()
                }
                .setNegativeButton(R.string.home_dialog_sos_cancel) { dialog, _ -> dialog.dismiss() }
            if (!punyaIzin) {
                builder.setNeutralButton(R.string.home_dialog_sos_allow_gps) { dialog, _ ->
                    dialog.dismiss()
                    mintaIzinLokasiSos.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            } else {
                builder.setNeutralButton(R.string.home_dialog_sos_enable_gps) { dialog, _ ->
                    dialog.dismiss()
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            }
            builder.show()
            return
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.home_dialog_sos_title)
            .setMessage(R.string.home_dialog_sos_message)
            .setIcon(R.drawable.ic_app_mark)
            .setPositiveButton(R.string.home_dialog_sos_send) { dialog, _ ->
                dialog.dismiss()
                kirimSosKeVps()
            }
            .setNegativeButton(R.string.home_dialog_sos_cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun kirimSosKeVps() {
        val ctx = requireContext()
        val pref = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val username = pref.getString("username", "Tim Siaga")
            ?.takeIf { it.isNotBlank() } ?: "Tim Siaga"
        val userId = RetrofitClient.getUserId(ctx)

        binding.btnSos.isEnabled = false
        binding.btnSos.setText(R.string.home_sos_sending)

        LiveLocationHelper.requestSingleLocation(ctx) { loc ->
            if (_binding == null) return@requestSingleLocation
            val lat = loc?.latitude ?: 0.5071
            val lng = loc?.longitude ?: 101.4478
            val lokasiTeks = if (loc != null) {
                String.format(Locale.US, "GPS %.5f, %.5f", lat, lng)
            } else {
                String.format(Locale.US, "Perkiraan %.5f, %.5f (GPS tidak aktif)", lat, lng)
            }

            val payload = mutableMapOf<String, Any>(
                "tenant_code" to RetrofitClient.writableTenantCode(ctx),
                "judul" to "SOS DARURAT · $username",
                "lokasi" to lokasiTeks,
                "tingkat_darurat" to "Darurat",
                "deskripsi" to "Sinyal SOS darurat dikirim oleh $username. Mohon petugas segera menuju titik lokasi.",
                "latitude" to lat,
                "longitude" to lng,
                "pelapor" to username
            )
            if (userId.isNotBlank()) {
                payload["pembuat"] = userId
            }

            val previousCancelCode = pref.getString(RetrofitClient.KEY_SOS_CANCEL_CODE, null)
            val kodeBatal = UUID.randomUUID().toString()
            pref.edit(commit = true) { putString(RetrofitClient.KEY_SOS_CANCEL_CODE, kodeBatal) }

            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val response = RetrofitClient.service.addLaporan(payload)
                    if (_binding == null) return@launch
                    binding.btnSos.isEnabled = true
                    binding.btnSos.setText(R.string.home_sos_title)

                    val created = response.body()
                    if (response.isSuccessful && created != null) {
                        pref.edit { putString("active_sos_id", created.id) }
                        Toast.makeText(ctx, R.string.home_sos_sent, Toast.LENGTH_SHORT).show()
                        (requireActivity() as MainActivity).bukaPetaDiLokasi(lat, lng, "SOS · $username")
                    } else {
                        pulihkanKodeBatal(pref, previousCancelCode)
                        tampilkanDialogGagalSos()
                    }
                } catch (e: Exception) {
                    if (_binding == null) return@launch
                    binding.btnSos.isEnabled = true
                    binding.btnSos.setText(R.string.home_sos_title)
                    pulihkanKodeBatal(pref, previousCancelCode)
                    tampilkanDialogGagalSos()
                }
            }
        }
    }

    private fun pulihkanKodeBatal(pref: android.content.SharedPreferences, kodeLama: String?) {
        pref.edit {
            if (kodeLama.isNullOrBlank()) {
                remove(RetrofitClient.KEY_SOS_CANCEL_CODE)
            } else {
                putString(RetrofitClient.KEY_SOS_CANCEL_CODE, kodeLama)
            }
        }
    }

    private fun tampilkanDialogGagalSos() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.home_sos_failed_title)
            .setMessage(R.string.home_sos_failed_message)
            .setPositiveButton(R.string.home_sos_call_112) { dialog, _ ->
                dialog.dismiss()
                bukaDialer("112")
            }
            .setNeutralButton(R.string.action_retry) { dialog, _ ->
                dialog.dismiss()
                kirimSosKeVps()
            }
            .setNegativeButton(R.string.home_dialog_close, null)
            .show()
    }

    // Tombol SOS: ketuk -> muncul AlertDialog konfirmasi
    private fun pasangTombolSos() {
        binding.btnSos.setOnClickListener {
            tampilkanDialogSos()
        }
    }

    override fun onResume() {
        super.onResume()
        binding.petaMini.onResume()
        muatLaporanDekat()
    }

    override fun onPause() {
        binding.petaMini.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.petaMini.onDetach()
        _binding = null
    }
}
