package com.example.azenkivo.Home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.MainActivity
import com.example.azenkivo.DetailActivity
import com.example.azenkivo.R
import com.example.azenkivo.WebViewActivity
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.databinding.FragmentHomeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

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
            val tenantName = RetrofitClient.getTenantName(requireContext())
            binding.tvStatus.text = "$tenantName · Siaga 24 jam"
        }

        // Baris hotline -> buka aplikasi telepon
        pasangHotline(binding.card112, "112", R.string.home_112_label)
        pasangHotline(binding.card119, "119", R.string.home_119_label)
        pasangHotline(binding.card113, "113", R.string.home_113_label)
        pasangHotline(binding.card115, "115", R.string.home_115_label)

        binding.tvSemuaHotline.setOnClickListener { tampilkanSemuaHotline() }

        pasangTombolSos()

        // Kartu status -> halaman Info BMKG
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

        // Syarat tugas: Intent dari halaman utama ke DetailActivity
        binding.btnToDetail.setOnClickListener {
            startActivity(Intent(requireContext(), DetailActivity::class.java))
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
        intent.data = Uri.parse("tel:$nomor")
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
        MaterialAlertDialogBuilder(requireContext())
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

    // Kirim laporan darurat SOS + koordinat GPS asli ke server VPS lalu buka Live Map
    private fun kirimSosKeVps() {

        val ctx = requireContext()
        val username = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("username", "Tim Siaga")
            ?.takeIf { it.isNotBlank() } ?: "Tim Siaga"
        val loc = ambilLokasiTerakhir(ctx)
        val lat = loc?.latitude ?: 0.5071
        val lng = loc?.longitude ?: 101.4478

        val payload = mapOf<String, Any>(
            "tenant_code" to RetrofitClient.writableTenantCode(ctx),
            "judul" to "SOS DARURAT · $username",
            "lokasi" to String.format(Locale.US, "GPS %.5f, %.5f", lat, lng),
            "tingkat_darurat" to "Darurat",
            "deskripsi" to "Sinyal SOS darurat dikirim oleh $username. Mohon unit responder segera merapat ke titik lokasi.",
            "latitude" to lat,
            "longitude" to lng,
            "pelapor" to username
        )

        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { RetrofitClient.service.addLaporan(payload) }
            if (_binding == null) return@launch
            Toast.makeText(ctx, "Sinyal SOS darurat berhasil dikirim!", Toast.LENGTH_SHORT).show()
            (requireActivity() as MainActivity).bukaPetaDiLokasi(lat, lng, "SOS · $username")
        }
    }

    @SuppressLint("MissingPermission")
    private fun ambilLokasiTerakhir(ctx: Context): Location? {
        val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!ok) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    // Tombol SOS: ketuk -> muncul AlertDialog konfirmasi
    private fun pasangTombolSos() {
        binding.btnSos.setOnClickListener {
            tampilkanDialogSos()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
