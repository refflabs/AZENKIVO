package com.example.azenkivo.Laporan

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.R
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.databinding.ActivityLaporanFormBinding
import kotlinx.coroutines.launch
import java.util.Locale

class LaporanFormActivity : AppCompatActivity() {

    private var currentLat: Double = DEFAULT_LAT
    private var currentLng: Double = DEFAULT_LNG

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val binding = ActivityLaporanFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val toolbarPaddingTop = binding.toolbar.paddingTop
        val scrollPaddingBottom = binding.scrollForm.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.toolbar.updatePadding(top = toolbarPaddingTop + bars.top)
            binding.scrollForm.updatePadding(bottom = scrollPaddingBottom + maxOf(bars.bottom, ime.bottom))
            insets
        }

        val isPosko = intent.getStringExtra("mode") == "posko"
        val isEdit = intent.hasExtra("id")
        val itemId = intent.getStringExtra("id").orEmpty()
        val label = if (isPosko) "Posko Evakuasi" else "Laporan Darurat"

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = if (isEdit) "Edit $label" else "Tambah $label"
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnSaveLaporan.text = if (isEdit) "Update" else "Simpan"

        if (isPosko) {
            binding.llTingkatOpsi.visibility = View.GONE
            binding.tilTingkatDarurat.visibility = View.VISIBLE
            binding.tilJudul.hint = "Nama Posko (mis. Posko GOR Pekanbaru)"
            binding.tilLokasi.hint = "Alamat Lengkap Posko"
            binding.tilTingkatDarurat.hint = "Kapasitas (mis. 150 Orang / Tersedia)"
            binding.tilDeskripsi.hint = "Kontak Penanggung Jawab (Nama & No. HP)"
        } else {
            binding.llTingkatOpsi.visibility = View.VISIBLE
            binding.tilTingkatDarurat.visibility = View.GONE
        }

        val extraLat = intent.getDoubleExtra("lat", 0.0)
        val extraLng = intent.getDoubleExtra("lng", 0.0)
        if (extraLat != 0.0 || extraLng != 0.0) {
            currentLat = extraLat
            currentLng = extraLng
        } else {
            ambilLokasiTerakhir()?.let {
                currentLat = it.latitude
                currentLng = it.longitude
            }
        }
        tampilkanKoordinat(binding)

        binding.btnAmbilGps.setOnClickListener {
            val loc = ambilLokasiTerakhir()
            if (loc != null) {
                currentLat = loc.latitude
                currentLng = loc.longitude
                tampilkanKoordinat(binding)
                Toast.makeText(this, "Koordinat GPS diperbarui", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "GPS belum aktif, memakai koordinat Pekanbaru", Toast.LENGTH_SHORT).show()
            }
        }

        if (isEdit) {
            binding.etJudul.setText(intent.getStringExtra("f1"))
            binding.etLokasi.setText(intent.getStringExtra("f2"))
            val f3 = intent.getStringExtra("f3").orEmpty()
            if (isPosko) {
                binding.etTingkatDarurat.setText(f3)
            } else {
                val chipId = when (f3.lowercase(Locale.ROOT)) {
                    "waspada" -> R.id.chipTingkatWaspada
                    "siaga" -> R.id.chipTingkatSiaga
                    else -> R.id.chipTingkatDarurat
                }
                binding.chipGroupTingkat.check(chipId)
            }
            binding.etDeskripsi.setText(intent.getStringExtra("f4"))
        }

        val keys = if (isPosko) listOf("nama_posko", "alamat", "kapasitas", "kontak_pj")
        else listOf("judul", "lokasi", "tingkat_darurat", "deskripsi")

        binding.btnSaveLaporan.setOnClickListener {
            val nilaiKetiga = if (isPosko) {
                binding.etTingkatDarurat.text.toString().trim()
            } else {
                when (binding.chipGroupTingkat.checkedChipId) {
                    R.id.chipTingkatWaspada -> "Waspada"
                    R.id.chipTingkatSiaga -> "Siaga"
                    else -> "Darurat"
                }
            }
            val values = listOf(
                binding.etJudul.text.toString().trim(),
                binding.etLokasi.text.toString().trim(),
                nilaiKetiga,
                binding.etDeskripsi.text.toString().trim()
            )
            if (values.any { it.isBlank() }) {
                Toast.makeText(this, "Isi semua kolom!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val data = mutableMapOf<String, Any>()
            keys.zip(values).forEach { (k, v) -> data[k] = v }
            data["tenant_code"] = RetrofitClient.writableTenantCode(this)
            data["latitude"] = currentLat
            data["longitude"] = currentLng
            if (!isPosko) {
                val username = getSharedPreferences("user_pref", MODE_PRIVATE)
                    .getString("username", "Tim Siaga") ?: "Tim Siaga"
                data["pelapor"] = username
            }

            binding.btnSaveLaporan.isEnabled = false
            lifecycleScope.launch {
                try {
                    val api = RetrofitClient.service
                    val response = when {
                        isPosko && isEdit -> api.editPosko(itemId, data)
                        isPosko -> api.addPosko(data)
                        isEdit -> api.editLaporan(itemId, data)
                        else -> api.addLaporan(data)
                    }
                    if (response.isSuccessful) {
                        Toast.makeText(this@LaporanFormActivity, "$label berhasil dikirim", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        Toast.makeText(this@LaporanFormActivity, "Gagal mengirim data", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@LaporanFormActivity, "Koneksi internet terganggu", Toast.LENGTH_SHORT).show()
                }
                binding.btnSaveLaporan.isEnabled = true
            }
        }
    }

    private fun tampilkanKoordinat(binding: ActivityLaporanFormBinding) {
        binding.tvKoordinat.text = String.format(
            Locale.US,
            "Pin Peta Live: %.5f, %.5f",
            currentLat,
            currentLng
        )
    }

    @SuppressLint("MissingPermission")
    private fun ambilLokasiTerakhir(): Location? {
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        return providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    companion object {
        private const val DEFAULT_LAT = 0.5071
        private const val DEFAULT_LNG = 101.4478
    }
}
