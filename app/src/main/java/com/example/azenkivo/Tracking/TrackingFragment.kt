package com.example.azenkivo.Tracking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.location.Location
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.azenkivo.Laporan.LaporanFormActivity
import com.example.azenkivo.MainActivity
import com.example.azenkivo.R
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.location.LiveLocationHelper
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.LiveResponder
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.databinding.FragmentTrackingBinding
import com.example.azenkivo.ui.PetaHelper
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.util.Locale
import kotlin.math.roundToInt

// Live Tracking Map (OpenStreetMap + Fused GPS Live + BottomSheet Geser + Filter Kategori)
class TrackingFragment : Fragment() {

    private var _binding: FragmentTrackingBinding? = null
    private val binding get() = _binding!!

    private var sheetBehavior: BottomSheetBehavior<LinearLayout>? = null
    private var responderAdapter: ResponderAdapter? = null

    // Lokasi user live (diisi oleh FusedLocationProviderClient; default Pekanbaru hanya sebelum fix pertama)
    private var userLat: Double = DEFAULT_LAT
    private var userLng: Double = DEFAULT_LNG
    private var userAccuracyM: Float = 0f
    private var hasRealGps: Boolean = false
    private var followUser: Boolean = true
    private var zoomedToRealGps: Boolean = false
    private var askedPermissionOnce: Boolean = false
    private var stopLiveLocation: (() -> Unit)? = null

    private var laporanList: List<Laporan> = emptyList()
    private var poskoList: List<Posko> = emptyList()
    private var responderRawList: List<LiveResponder> = emptyList()
    private var currentResponderCount: Int = 0
    private var hasFetchedOnce: Boolean = false
    private var lastFetchFailed: Boolean = false

    private val mintaIzinLokasi = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        if (hasil.values.any { it }) {
            mulaiTrackingGps()
            Toast.makeText(requireContext(), "GPS aktif, peta mengikuti lokasi Anda", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), "Izin lokasi diperlukan agar titik peta sesuai posisi Anda", Toast.LENGTH_LONG).show()
        }
        perbaruiTampilanGps()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // osmdroid harus disiapkan sebelum layout yang berisi MapView dibuat
        PetaHelper.siapkanKonfigurasi(requireContext())
        _binding = FragmentTrackingBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.track_title)
        perbaruiSubtitleHeader()

        siapkanBottomSheet()
        siapkanPeta()

        responderAdapter = ResponderAdapter(requireContext(), mutableListOf()) { selected ->
            if (selected.latitude != 0.0 || selected.longitude != 0.0) {
                followUser = false
                sheetBehavior?.state = BottomSheetBehavior.STATE_COLLAPSED
                binding.mapView.controller.setZoom(15.5)
                binding.mapView.controller.animateTo(GeoPoint(selected.latitude, selected.longitude))
            }
        }
        binding.listResponder.adapter = responderAdapter

        // Saat pengguna menggeser peta secara manual, jeda auto-follow sampai tombol GPS diketuk lagi
        binding.mapView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_MOVE) {
                followUser = false
            }
            false
        }

        // Minta izin lokasi otomatis jika belum diberikan agar posisi langsung live
        if (!LiveLocationHelper.hasLocationPermission(requireContext()) && !askedPermissionOnce) {
            askedPermissionOnce = true
            mintaIzinLokasi.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            mulaiTrackingGps()
        }

        binding.chipGroupMapFilter.setOnCheckedStateChangeListener { _, _ ->
            renderPetaDanDaftar()
        }

        // Ketuk chip GPS -> minta izin, buka pengaturan lokasi bila mati, atau pusatkan & kunci auto-follow
        binding.chipGps.setOnClickListener {
            val ctx = requireContext()
            when {
                !LiveLocationHelper.hasLocationPermission(ctx) -> {
                    mintaIzinLokasi.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
                !LiveLocationHelper.isLocationEnabled(ctx) -> {
                    Toast.makeText(ctx, "Aktifkan Layanan Lokasi (GPS) di pengaturan HP", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                else -> {
                    followUser = true
                    if (hasRealGps) {
                        binding.mapView.controller.setZoom(16.0)
                        binding.mapView.controller.animateTo(GeoPoint(userLat, userLng))
                        Toast.makeText(ctx, "Mengikuti lokasi Anda secara langsung", Toast.LENGTH_SHORT).show()
                    } else {
                        mulaiTrackingGps()
                        Toast.makeText(ctx, "Memperbarui sinyal GPS Anda...", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        binding.chipSync.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                tarikDataLiveDariVps(tampilkanToast = true)
            }
        }
        binding.btnCobaLagiMap.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                tarikDataLiveDariVps(tampilkanToast = true)
            }
        }

        binding.btnHubungiAmbulans.setOnClickListener { bukaDialer("119") }
        perbaruiTombolBatalSos()

        binding.btnBatalSos.setOnClickListener {
            val ctx = requireContext()
            val pref = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            val sosId = pref.getString("active_sos_id", null)
            if (sosId.isNullOrBlank()) {
                perbaruiTombolBatalSos()
                return@setOnClickListener
            }

            MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.track_dialog_cancel_title)
                .setMessage(R.string.track_dialog_cancel_message)
                .setPositiveButton(R.string.track_dialog_cancel_yes) { dialog, _ ->
                    dialog.dismiss()
                    batalkanSosDiServer(sosId)
                }
                .setNegativeButton(R.string.track_dialog_cancel_no) { dialog, _ -> dialog.dismiss() }
                .show()
        }

        // Polling otomatis setiap 8 detik selama halaman aktif
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    tarikDataLiveDariVps(tampilkanToast = false)
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun siapkanBottomSheet() {
        val behavior = BottomSheetBehavior.from(binding.sheet)
        behavior.state = BottomSheetBehavior.STATE_COLLAPSED
        sheetBehavior = behavior

        val toggleSheet = View.OnClickListener {
            behavior.state = if (behavior.state == BottomSheetBehavior.STATE_EXPANDED) {
                BottomSheetBehavior.STATE_COLLAPSED
            } else {
                BottomSheetBehavior.STATE_EXPANDED
            }
        }
        binding.sheetHandleArea.setOnClickListener(toggleSheet)
        binding.rowListHeader.setOnClickListener(toggleSheet)

        behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                perbaruiLabelHeaderDaftar()
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) = Unit
        })
    }

    private fun perbaruiLabelHeaderDaftar() {
        val b = _binding ?: return
        val expanded = sheetBehavior?.state == BottomSheetBehavior.STATE_EXPANDED
        val aksi = getString(if (expanded) R.string.track_list_close else R.string.track_list_open)
        b.tvJumlahUnit.text = if (currentResponderCount > 0) {
            getString(R.string.track_list_action_count, aksi, currentResponderCount)
        } else {
            getString(R.string.track_list_count, 0)
        }
    }

    private fun siapkanPeta() {
        PetaHelper.pasangGaya(binding.mapView)
        binding.mapView.apply {
            setMultiTouchControls(true)
            controller.setZoom(13.5)
            controller.setCenter(GeoPoint(userLat, userLng))
        }

        // Fokus otomatis jika datang dari klik Laporan/Posko atau tombol SOS Home
        val mainAct = activity as? MainActivity
        mainAct?.pendingMapFocus?.let { (lat, lng, label) ->
            if (lat != 0.0 || lng != 0.0) {
                followUser = false
                binding.mapView.controller.setZoom(15.5)
                binding.mapView.controller.animateTo(GeoPoint(lat, lng))
                Toast.makeText(requireContext(), "Fokus peta: $label", Toast.LENGTH_SHORT).show()
            }
            mainAct.pendingMapFocus = null
        }
    }

    private fun perbaruiSubtitleHeader() {
        val ctx = context ?: return
        val tenantName = RetrofitClient.getTenantName(ctx)
        val totalPin = laporanList.size + poskoList.size + responderRawList.size
        (activity as? AppCompatActivity)?.supportActionBar?.subtitle =
            "$totalPin titik aktif di $tenantName"
    }

    private fun perbaruiTombolBatalSos() {
        val b = _binding ?: return
        val ctx = context ?: return
        val activeSosId = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("active_sos_id", null)
        b.btnBatalSos.isVisible = !activeSosId.isNullOrBlank()
    }

    private fun batalkanSosDiServer(sosId: String) {
        val ctx = context ?: return
        binding.btnBatalSos.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            var berhasil = false
            for (attempt in 0..1) {
                val res = runCatching { RetrofitClient.service.deleteLaporan(sosId) }.getOrNull()
                if (res != null && (res.isSuccessful || res.code() == 404)) {
                    berhasil = true
                    break
                }
                if (res != null && res.code() in 400..499) {
                    break
                }
                if (attempt == 0) delay(3_000)
            }
            if (_binding == null) return@launch
            binding.btnBatalSos.isEnabled = true
            if (berhasil) {
                ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE).edit {
                    remove("active_sos_id")
                    remove(RetrofitClient.KEY_SOS_CANCEL_CODE)
                }
                perbaruiTombolBatalSos()
                Toast.makeText(ctx, R.string.track_cancelled, Toast.LENGTH_SHORT).show()
                tarikDataLiveDariVps(tampilkanToast = false)
            } else {
                Toast.makeText(ctx, R.string.track_cancel_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun tarikDataLiveDariVps(tampilkanToast: Boolean) {
        val ctx = context ?: return
        val filter = RetrofitClient.tenantFilter(ctx)
        if (_binding != null) {
            binding.tvSyncStatus.setText(R.string.track_sync_loading)
            if (!hasFetchedOnce) {
                binding.progressResponder.isVisible = true
                binding.layoutResponderState.isVisible = true
                binding.tvResponderState.setText(R.string.track_loading_state)
                binding.btnCobaLagiMap.isVisible = false
            }
        }

        try {
            val api = RetrofitClient.service
            val laporanDef = viewLifecycleOwner.lifecycleScope.async { api.getLaporan(filter = filter).items }
            val poskoDef = viewLifecycleOwner.lifecycleScope.async { api.getPosko(filter = filter).items }
            val respDef = viewLifecycleOwner.lifecycleScope.async { api.getResponders(filter = filter).items }

            laporanList = laporanDef.await()
            poskoList = poskoDef.await()
            responderRawList = respDef.await()
            hasFetchedOnce = true
            lastFetchFailed = false

            if (_binding == null) return
            binding.progressResponder.isVisible = false
            binding.dotSync.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_online))
            binding.tvSyncStatus.setText(R.string.track_sync_connected)
            perbaruiSubtitleHeader()
            renderPetaDanDaftar()
            if (tampilkanToast) {
                Toast.makeText(ctx, "Peta diperbarui (${laporanList.size} darurat, ${poskoList.size} posko)", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            if (_binding == null) return
            lastFetchFailed = true
            binding.progressResponder.isVisible = false
            binding.dotSync.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_patrol))
            binding.tvSyncStatus.setText(R.string.track_sync_disconnected)
            if (responderRawList.isEmpty()) {
                renderPetaDanDaftar()
            }
            if (tampilkanToast) {
                Toast.makeText(ctx, "Gagal memperbarui peta, periksa koneksi internet Anda", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderPetaDanDaftar() {
        val b = _binding ?: return
        val ctx = context ?: return

        val checkedId = b.chipGroupMapFilter.checkedChipId
        val showDarurat = checkedId == R.id.chipMapSemua || checkedId == R.id.chipMapDarurat
        val showPosko = checkedId == R.id.chipMapSemua || checkedId == R.id.chipMapPosko
        val showResponder = checkedId == R.id.chipMapSemua || checkedId == R.id.chipMapResponder

        b.mapView.overlays.clear()
        b.mapView.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) tawarkanTambahTitikDiPeta(p)
                return true
            }
        }))

        val userPoint = GeoPoint(userLat, userLng)
        if (hasRealGps && userAccuracyM > 5f) {
            val accuracyCircle = Polygon(b.mapView).apply {
                points = Polygon.pointsAsCircle(userPoint, userAccuracyM.coerceAtMost(250f).toDouble())
                val biru = ContextCompat.getColor(ctx, R.color.accent)
                fillPaint.color = ColorUtils.setAlphaComponent(biru, 30)
                outlinePaint.color = ColorUtils.setAlphaComponent(biru, 110)
                outlinePaint.strokeWidth = 2f
            }
            b.mapView.overlays.add(accuracyCircle)
        }

        val userMarker = Marker(b.mapView).apply {
            position = userPoint
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = PetaHelper.buatTitikUser(ctx)
            title = if (hasRealGps) "Lokasi Anda" else "Lokasi perkiraan"
            snippet = String.format(Locale.US, "%.5f, %.5f", userLat, userLng)
        }
        b.mapView.overlays.add(userMarker)

        var pinCount = 0

        if (showDarurat) {
            // Satu gambar pin dipakai ulang untuk jenis kejadian yang sama
            val pinLaporan = mutableMapOf<Int, Drawable>()
            laporanList.forEach { lap ->
                if (lap.latitude != 0.0 || lap.longitude != 0.0) {
                    pinCount++
                    val m = Marker(b.mapView).apply {
                        position = GeoPoint(lap.latitude, lap.longitude)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = pinLaporan.getOrPut(PetaHelper.ikonLaporan(lap.judul)) {
                            PetaHelper.buatPin(ctx, PetaHelper.ikonLaporan(lap.judul), R.color.danger)
                        }
                        title = lap.judul
                        setOnMarkerClickListener { _, _ ->
                            tampilkanDetailLaporan(lap)
                            true
                        }
                    }
                    b.mapView.overlays.add(m)
                }
            }
        }

        if (showPosko) {
            val greenIcon = PetaHelper.buatPin(ctx, R.drawable.ic_posko, R.color.posko)
            poskoList.forEach { posko ->
                if (posko.latitude != 0.0 || posko.longitude != 0.0) {
                    pinCount++
                    val m = Marker(b.mapView).apply {
                        position = GeoPoint(posko.latitude, posko.longitude)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = greenIcon
                        title = posko.namaPosko
                        setOnMarkerClickListener { _, _ ->
                            tampilkanDetailPosko(posko)
                            true
                        }
                    }
                    b.mapView.overlays.add(m)
                }
            }
        }

        val respondersUi = responderRawList.map { r ->
            val jarakKm = hitungJarakKm(userLat, userLng, r.latitude, r.longitude)
            val etaMenit = (jarakKm / 35.0 * 60.0).roundToInt().coerceAtLeast(1)
            Triple(
                jarakKm,
                r,
                ResponderModel(
                    namaUnit = r.namaUnit,
                    instansi = r.instansi,
                    status = r.status,
                    jarak = String.format(Locale.US, "%.1f km", jarakKm),
                    eta = "$etaMenit menit",
                    nomor = r.nomor,
                    fotoUrl = r.fotoUrl,
                    latitude = r.latitude,
                    longitude = r.longitude
                )
            )
        }.sortedBy { it.first }

        if (showResponder) {
            val blueIcon = PetaHelper.buatPin(ctx, R.drawable.ic_ambulans, R.color.accent)
            respondersUi.forEach { (_, raw, uiModel) ->
                if (raw.latitude != 0.0 || raw.longitude != 0.0) {
                    pinCount++
                    val m = Marker(b.mapView).apply {
                        position = GeoPoint(raw.latitude, raw.longitude)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = blueIcon
                        title = raw.namaUnit
                        setOnMarkerClickListener { _, _ ->
                            tampilkanDetailResponder(uiModel)
                            true
                        }
                    }
                    b.mapView.overlays.add(m)
                }
            }
        }

        b.mapView.invalidate()

        b.tvBadgeLive.text = getString(R.string.track_badge_active, pinCount)
        val models = respondersUi.map { it.third }
        currentResponderCount = models.size
        if (models.isNotEmpty()) {
            val terdekat = models[0]
            b.tvEta.text = terdekat.eta
            b.tvJarak.text = getString(R.string.track_distance, terdekat.jarak)
            b.layoutResponderState.isVisible = false
            b.listResponder.isVisible = true
        } else {
            b.tvEta.text = "-"
            b.tvJarak.text = if (lastFetchFailed) {
                getString(R.string.track_error_short)
            } else {
                getString(R.string.track_empty_state)
            }
            b.listResponder.isVisible = false
            b.layoutResponderState.isVisible = true
            if (lastFetchFailed) {
                b.tvResponderState.setText(R.string.track_error_state)
                b.btnCobaLagiMap.isVisible = true
            } else {
                b.tvResponderState.setText(R.string.track_empty_state)
                b.btnCobaLagiMap.isVisible = false
            }
        }
        perbaruiLabelHeaderDaftar()
        responderAdapter?.updateData(models)
    }

    private fun tawarkanTambahTitikDiPeta(point: GeoPoint) {
        val ctx = context ?: return
        val koor = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Tambah Titik Baru di Peta")
            .setMessage("Koordinat dipilih: $koor\n\nPilih jenis laporan yang ingin ditambahkan di titik ini:")
            .setPositiveButton("Laporan Darurat") { d, _ ->
                d.dismiss()
                bukaFormDenganKoordinat("laporan", point)
            }
            .setNeutralButton("Posko Evakuasi") { d, _ ->
                d.dismiss()
                bukaFormDenganKoordinat("posko", point)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun bukaFormDenganKoordinat(mode: String, point: GeoPoint) {
        val intent = Intent(requireContext(), LaporanFormActivity::class.java)
            .putExtra("mode", mode)
            .putExtra("lat", point.latitude)
            .putExtra("lng", point.longitude)
        startActivity(intent)
    }

    private fun tampilkanDetailLaporan(lap: Laporan) {
        val jarak = String.format(Locale.US, "%.1f km", hitungJarakKm(userLat, userLng, lap.latitude, lap.longitude))
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(lap.judul)
            .setMessage(
                "Tingkat: ${lap.tingkatDarurat}\n" +
                    "Lokasi: ${lap.lokasi}\n" +
                    "Jarak dari Anda: $jarak\n" +
                    "Pelapor: ${lap.pelapor.ifBlank { "-" }}\n\n" +
                    lap.deskripsi
            )
            .setPositiveButton("Hubungi 112") { d, _ ->
                d.dismiss()
                bukaDialer("112")
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun tampilkanDetailPosko(posko: Posko) {
        val jarak = String.format(Locale.US, "%.1f km", hitungJarakKm(userLat, userLng, posko.latitude, posko.longitude))
        val nomorPj = posko.kontakPj.filter { it.isDigit() }
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(posko.namaPosko)
            .setMessage(
                "Alamat: ${posko.alamat}\n" +
                    "Kapasitas: ${posko.kapasitas}\n" +
                    "Jarak dari Anda: $jarak\n" +
                    "Kontak PJ: ${posko.kontakPj}"
            )
            .setNegativeButton("Tutup", null)
        if (nomorPj.length >= 6) {
            builder.setPositiveButton("Hubungi PJ") { d, _ ->
                d.dismiss()
                bukaDialer(nomorPj)
            }
        }
        builder.show()
    }

    private fun tampilkanDetailResponder(unit: ResponderModel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(unit.namaUnit)
            .setMessage(
                getString(R.string.resp_dialog_message, unit.instansi, unit.status, unit.jarak, unit.eta)
            )
            .setPositiveButton(getString(R.string.resp_dialog_call, unit.nomor)) { d, _ ->
                d.dismiss()
                bukaDialer(unit.nomor)
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun hitungJarakKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        if (lat2 == 0.0 && lng2 == 0.0) return 0.0
        val hasil = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, hasil)
        return hasil[0] / 1000.0
    }

    private fun mulaiTrackingGps() {
        val ctx = context ?: return
        perbaruiTampilanGps()
        if (!LiveLocationHelper.hasLocationPermission(ctx)) return

        stopLiveLocation?.invoke()
        stopLiveLocation = LiveLocationHelper.startLiveUpdates(ctx) { loc ->
            if (_binding == null) return@startLiveUpdates
            userLat = loc.latitude
            userLng = loc.longitude
            userAccuracyM = loc.accuracy
            hasRealGps = true
            perbaruiTampilanGps()

            if (followUser) {
                if (!zoomedToRealGps) {
                    binding.mapView.controller.setZoom(15.5)
                    zoomedToRealGps = true
                }
                binding.mapView.controller.animateTo(GeoPoint(userLat, userLng))
            }
            renderPetaDanDaftar()
        }
    }

    private fun perbaruiTampilanGps() {
        val b = _binding ?: return
        val ctx = context ?: return
        when {
            !LiveLocationHelper.hasLocationPermission(ctx) -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_patrol))
                b.tvStatusGps.setText(R.string.track_gps_allow)
            }
            !LiveLocationHelper.isLocationEnabled(ctx) -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.danger))
                b.tvStatusGps.setText(R.string.track_gps_enable)
            }
            hasRealGps -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_online))
                val akurasi = userAccuracyM.roundToInt().coerceAtLeast(1)
                b.tvStatusGps.text = getString(R.string.track_gps_accuracy, akurasi)
            }
            else -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_patrol))
                b.tvStatusGps.setText(R.string.track_gps_searching)
            }
        }
    }

    private fun bukaDialer(nomor: String) {
        startActivity(Intent(Intent.ACTION_DIAL, "tel:$nomor".toUri()))
    }

    override fun onResume() {
        super.onResume()
        _binding?.mapView?.onResume()
        perbaruiSubtitleHeader()
        perbaruiTombolBatalSos()
        mulaiTrackingGps()
    }

    override fun onPause() {
        stopLiveLocation?.invoke()
        stopLiveLocation = null
        _binding?.mapView?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        stopLiveLocation?.invoke()
        stopLiveLocation = null
        sheetBehavior = null
        responderAdapter = null
        _binding?.mapView?.onDetach()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val DEFAULT_LAT = 0.5280
        private const val DEFAULT_LNG = 101.4470
        private const val POLL_INTERVAL_MS = 8000L
    }
}
