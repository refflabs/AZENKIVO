package com.example.azenkivo.Laporan

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.R
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.location.LiveLocationHelper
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
        supportActionBar?.title = if (isEdit) "Ubah $label" else "Tambah $label"
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnSaveLaporan.text = if (isEdit) "Simpan perubahan" else "Simpan"

        binding.etJudul.doAfterTextChanged { binding.tilJudul.error = null }
        binding.etLokasi.doAfterTextChanged { binding.tilLokasi.error = null }
        binding.etTingkatDarurat.doAfterTextChanged { binding.tilTingkatDarurat.error = null }
        binding.etDeskripsi.doAfterTextChanged { binding.tilDeskripsi.error = null }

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
            tampilkanKoordinat(binding)
        } else {
            tampilkanKoordinat(binding)
            LiveLocationHelper.requestSingleLocation(this) { loc ->
                if (!isDestroyed && loc != null) {
                    currentLat = loc.latitude
                    currentLng = loc.longitude
                    tampilkanKoordinat(binding)
                }
            }
        }

        binding.btnAmbilGps.setOnClickListener {
            binding.btnAmbilGps.isEnabled = false
            LiveLocationHelper.requestSingleLocation(this) { loc ->
                if (isDestroyed) return@requestSingleLocation
                binding.btnAmbilGps.isEnabled = true
                if (loc != null) {
                    currentLat = loc.latitude
                    currentLng = loc.longitude
                    tampilkanKoordinat(binding)
                    Toast.makeText(this, "Koordinat GPS live diperbarui", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Aktifkan izin & GPS HP untuk mengambil lokasi saat ini", Toast.LENGTH_SHORT).show()
                }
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
            val judulVal = binding.etJudul.text.toString().trim()
            val lokasiVal = binding.etLokasi.text.toString().trim()
            val deskripsiVal = binding.etDeskripsi.text.toString().trim()

            when {
                judulVal.isBlank() -> {
                    binding.tilJudul.error = if (isPosko) "Nama posko wajib diisi" else "Jenis kejadian wajib diisi"
                    binding.etJudul.requestFocus()
                    return@setOnClickListener
                }
                lokasiVal.isBlank() -> {
                    binding.tilLokasi.error = if (isPosko) "Alamat posko wajib diisi" else "Lokasi kejadian wajib diisi"
                    binding.etLokasi.requestFocus()
                    return@setOnClickListener
                }
                isPosko && nilaiKetiga.isBlank() -> {
                    binding.tilTingkatDarurat.error = "Kapasitas posko wajib diisi"
                    binding.etTingkatDarurat.requestFocus()
                    return@setOnClickListener
                }
                deskripsiVal.isBlank() -> {
                    binding.tilDeskripsi.error = if (isPosko) "Kontak penanggung jawab wajib diisi" else "Deskripsi kondisi wajib diisi"
                    binding.etDeskripsi.requestFocus()
                    return@setOnClickListener
                }
            }

            val values = listOf(judulVal, lokasiVal, nilaiKetiga, deskripsiVal)

            val data = mutableMapOf<String, Any>()
            keys.zip(values).forEach { (k, v) -> data[k] = v }
            data["tenant_code"] = RetrofitClient.writableTenantCode(this)
            data["latitude"] = currentLat
            data["longitude"] = currentLng
            if (!isPosko) {
                val username = getSharedPreferences("user_pref", MODE_PRIVATE)
                    .getString("username", "Tim Siaga") ?: "Tim Siaga"
                data["pelapor"] = username
                if (!isEdit) {
                    val userId = RetrofitClient.getUserId(this)
                    if (userId.isNotBlank()) {
                        data["pembuat"] = userId
                    }
                }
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
                        val pesan = when {
                            response.code() in listOf(401, 403, 404) ||
                                (response.code() == 400 && isPosko && !RetrofitClient.isAuthenticated(this@LaporanFormActivity)) ->
                                getString(R.string.form_auth_required_error)
                            response.code() >= 500 || response.code() == 429 -> getString(R.string.form_server_busy_error)
                            else -> getString(R.string.form_submit_failed)
                        }
                        Toast.makeText(this@LaporanFormActivity, pesan, Toast.LENGTH_LONG).show()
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

    companion object {
        private const val DEFAULT_LAT = 0.5071
        private const val DEFAULT_LNG = 101.4478
    }
}
