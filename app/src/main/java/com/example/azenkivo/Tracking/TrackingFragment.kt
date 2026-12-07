package com.example.azenkivo.Tracking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.azenkivo.Laporan.LaporanFormActivity
import com.example.azenkivo.MainActivity
import com.example.azenkivo.R
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.LiveResponder
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.databinding.FragmentTrackingBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

// Live Tracking Map (OpenStreetMap osmdroid + GPS + Filter Kategori VPS PocketBase)
class TrackingFragment : Fragment() {

    private var _binding: FragmentTrackingBinding? = null
    private val binding get() = _binding!!

    // Lokasi user saat ini (default Pekanbaru jika GPS emulator belum diatur)
    private var userLat: Double = DEFAULT_LAT
    private var userLng: Double = DEFAULT_LNG
    private var hasRealGps: Boolean = false
    private var initialCentered: Boolean = false

    // Data live dari server VPS
    private var laporanList: List<Laporan> = emptyList()
    private var poskoList: List<Posko> = emptyList()
    private var responderRawList: List<LiveResponder> = emptyList()

    private var locationManager: LocationManager? = null
    private val locationListener = LocationListener { loc ->
        userLat = loc.latitude
        userLng = loc.longitude
        hasRealGps = true
        perbaruiTampilanGps()
        if (!initialCentered && _binding != null) {
            binding.mapView.controller.animateTo(GeoPoint(userLat, userLng))
            initialCentered = true
        }
        renderPetaDanDaftar()
    }

    private val mintaIzinLokasi = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        if (hasil.values.any { it }) {
            mulaiTrackingGps()
            Toast.makeText(requireContext(), "GPS aktif — melacak posisi Anda", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), "Izin lokasi ditolak, memakai titik default Pekanbaru", Toast.LENGTH_SHORT).show()
        }
        perbaruiTampilanGps()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Konfigurasi cache osmdroid di internal cacheDir agar tidak perlu izin storage (Android 10+)
        val ctx = requireContext().applicationContext
        val cacheBase = File(ctx.cacheDir, "osmdroid")
        val tileCache = File(cacheBase, "tiles")
        Configuration.getInstance().apply {
            userAgentValue = "AZENKIVO/1.0 (https://azenkivo.kasihnama.my.id)"
            osmdroidBasePath = cacheBase
            osmdroidTileCache = tileCache
        }

        _binding = FragmentTrackingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.track_title)
        perbaruiSubtitleHeader()

        siapkanPeta()
        mulaiTrackingGps()

        // Filter kategori marker di peta (Semua / Laporan Darurat / Posko Evakuasi / Responder)
        binding.chipGroupMapFilter.setOnCheckedStateChangeListener { _, _ ->
            renderPetaDanDaftar()
        }

        // Ketuk chip GPS -> minta izin atau pusatkan peta ke posisi user
        binding.chipGps.setOnClickListener {
            if (!punyaIzinLokasi()) {
                mintaIzinLokasi.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                binding.mapView.controller.animateTo(GeoPoint(userLat, userLng))
                binding.mapView.controller.setZoom(14.5)
                Toast.makeText(requireContext(), "Peta dipusatkan ke lokasi Anda", Toast.LENGTH_SHORT).show()
            }
        }

        // Ketuk chip Live VPS -> sync instan dari server VPS
        binding.chipSync.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                tarikDataLiveDariVps(tampilkanToast = true)
            }
        }

        // Hubungi Ambulans -> buka aplikasi telepon nomor 119
        binding.btnHubungiAmbulans.setOnClickListener {
            bukaDialer("119")
        }

        // Batal SOS -> konfirmasi, lalu kembali ke Beranda
        binding.btnBatalSos.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.track_dialog_cancel_title)
                .setMessage(R.string.track_dialog_cancel_message)
                .setPositiveButton(R.string.track_dialog_cancel_yes) { dialog, _ ->
                    dialog.dismiss()
                    Toast.makeText(requireContext(), R.string.track_cancelled, Toast.LENGTH_SHORT).show()
                    (requireActivity() as MainActivity).bukaTab(R.id.beranda)
                }
                .setNegativeButton(R.string.track_dialog_cancel_no) { dialog, _ -> dialog.dismiss() }
                .show()
        }

        // Polling otomatis setiap 8 detik selama halaman aktif (Live Tracking)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    tarikDataLiveDariVps(tampilkanToast = false)
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun siapkanPeta() {
        val osmTileSource = XYTileSource(
            "OpenStreetMapAzenkivo",
            0, 19, 256, ".png",
            arrayOf("https://tile.openstreetmap.org/")
        )
        binding.mapView.apply {
            setTileSource(osmTileSource)
            setMultiTouchControls(true)
            controller.setZoom(13.0)
            controller.setCenter(GeoPoint(userLat, userLng))
        }

        // Fokus otomatis jika datang dari klik Laporan/Posko atau tombol SOS Home
        val mainAct = activity as? MainActivity
        mainAct?.pendingMapFocus?.let { (lat, lng, label) ->
            if (lat != 0.0 || lng != 0.0) {
                binding.mapView.controller.setZoom(15.0)
                binding.mapView.controller.animateTo(GeoPoint(lat, lng))
                initialCentered = true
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
            "$tenantName · $totalPin titik live"
    }

    private suspend fun tarikDataLiveDariVps(tampilkanToast: Boolean) {
        val ctx = context ?: return
        val filter = RetrofitClient.tenantFilter(ctx)
        if (_binding != null) binding.tvSyncStatus.text = "Memuat..."

        try {
            val api = RetrofitClient.service
            val laporanDef = viewLifecycleOwner.lifecycleScope.async { api.getLaporan(filter = filter).items }
            val poskoDef = viewLifecycleOwner.lifecycleScope.async { api.getPosko(filter = filter).items }
            val respDef = viewLifecycleOwner.lifecycleScope.async { api.getResponders(filter = filter).items }

            laporanList = laporanDef.await()
            poskoList = poskoDef.await()
            responderRawList = respDef.await()

            if (_binding == null) return
            binding.dotSync.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_online))
            binding.tvSyncStatus.text = "Terhubung"
            perbaruiSubtitleHeader()
            renderPetaDanDaftar()
            if (tampilkanToast) {
                Toast.makeText(ctx, "Peta diperbarui (${laporanList.size} darurat, ${poskoList.size} posko)", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            if (_binding == null) return
            binding.dotSync.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_patrol))
            binding.tvSyncStatus.text = "Terputus"
            if (responderRawList.isEmpty()) {
                renderPetaDanDaftar()
            }
            if (tampilkanToast) {
                Toast.makeText(ctx, "Gagal memperbarui peta, periksa koneksi internet", Toast.LENGTH_SHORT).show()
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

        // Bersihkan overlay lama lalu pasang listener tahan-peta + semua marker kategori aktif
        b.mapView.overlays.clear()
        b.mapView.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null) tawarkanTambahTitikDiPeta(p)
                return true
            }
        }))

        // 1. Pin lokasi pengguna (GPS Live)
        val userMarker = Marker(b.mapView).apply {
            position = GeoPoint(userLat, userLng)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = buatIkonPin(ctx, Color.parseColor("#0F172A"), "●")
            title = "Lokasi Anda"
            snippet = String.format(Locale.US, "%.5f, %.5f", userLat, userLng)
        }
        b.mapView.overlays.add(userMarker)

        var pinCount = 0

        // 2. Pin Kategori: Laporan Darurat (Merah)
        if (showDarurat) {
            val redIcon = buatIkonPin(ctx, Color.parseColor("#C4352B"), "!")
            laporanList.forEach { lap ->
                if (lap.latitude != 0.0 || lap.longitude != 0.0) {
                    pinCount++
                    val m = Marker(b.mapView).apply {
                        position = GeoPoint(lap.latitude, lap.longitude)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = redIcon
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

        // 3. Pin Kategori: Posko Evakuasi (Hijau)
        if (showPosko) {
            val greenIcon = buatIkonPin(ctx, Color.parseColor("#16A34A"), "P")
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

        // 4. Pin Kategori: Live Responder (Biru) + hitung jarak & ETA nyata dari lokasi user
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
            val blueIcon = buatIkonPin(ctx, Color.parseColor("#2563EB"), "R")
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

        // Perbarui badge jumlah titik live & ringkasan unit terdekat
        b.tvBadgeLive.text = "$pinCount titik aktif"
        val models = respondersUi.map { it.third }
        if (models.isNotEmpty()) {
            val terdekat = models[0]
            b.tvEta.text = terdekat.eta
            b.tvJarak.text = getString(R.string.track_distance, terdekat.jarak)
            b.tvJumlahUnit.text = getString(R.string.track_list_count, models.size)
        } else {
            b.tvEta.text = "-"
            b.tvJarak.text = "Belum ada unit responder aktif di wilayah ini"
            b.tvJumlahUnit.text = "0 unit"
        }

        b.listResponder.adapter = ResponderAdapter(ctx, models) { selected ->
            if (selected.latitude != 0.0 || selected.longitude != 0.0) {
                b.mapView.controller.setZoom(15.0)
                b.mapView.controller.animateTo(GeoPoint(selected.latitude, selected.longitude))
            }
        }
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
            .setTitle("[DARURAT] ${lap.judul}")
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
            .setTitle("[POSKO] ${posko.namaPosko}")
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
            .setTitle("[RESPONDER] ${unit.namaUnit}")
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

    // Menggambar pin bulat berwarna + huruf kategori (Merah = !, Hijau = P, Biru = R, Navy = ●)
    private fun buatIkonPin(ctx: Context, colorInt: Int, symbol: String): Drawable {
        val density = ctx.resources.displayMetrics.density
        val sizePx = (32 * density).toInt()
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx / 2f - 2 * density

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14 * density
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawCircle(cx, cy, r + 2 * density, borderPaint)
        canvas.drawCircle(cx, cy, r, fillPaint)
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(symbol, cx, textY, textPaint)
        return BitmapDrawable(ctx.resources, bmp)
    }

    private fun hitungJarakKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        if (lat2 == 0.0 && lng2 == 0.0) return 0.0
        val hasil = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, hasil)
        return hasil[0] / 1000.0
    }

    private fun punyaIzinLokasi(): Boolean {
        val ctx = context ?: return false
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private fun mulaiTrackingGps() {
        val ctx = context ?: return
        perbaruiTampilanGps()
        if (!punyaIzinLokasi()) return

        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager = lm

        val last = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null) {
            userLat = last.latitude
            userLng = last.longitude
            hasRealGps = true
            perbaruiTampilanGps()
            if (!initialCentered && _binding != null) {
                binding.mapView.controller.setCenter(GeoPoint(userLat, userLng))
                initialCentered = true
            }
        }

        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 5f, locationListener)
            }
        }
        runCatching {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 6000L, 10f, locationListener)
            }
        }
    }

    private fun perbaruiTampilanGps() {
        val b = _binding ?: return
        val ctx = context ?: return
        when {
            hasRealGps -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_online))
                b.tvStatusGps.text = String.format(Locale.US, "GPS · %.4f, %.4f", userLat, userLng)
            }
            punyaIzinLokasi() -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.accent))
                b.tvStatusGps.text = "GPS aktif · Pekanbaru"
            }
            else -> {
                b.dotGps.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_patrol))
                b.tvStatusGps.text = "Aktifkan GPS"
            }
        }
    }

    private fun bukaDialer(nomor: String) {
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$nomor")))
    }

    override fun onResume() {
        super.onResume()
        _binding?.mapView?.onResume()
        perbaruiSubtitleHeader()
    }

    override fun onPause() {
        _binding?.mapView?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        runCatching { locationManager?.removeUpdates(locationListener) }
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
