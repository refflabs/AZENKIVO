package com.example.azenkivo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.Home.HomeFragment
import com.example.azenkivo.Laporan.FragmentLaporan
import com.example.azenkivo.Panduan.PanduanFragment
import com.example.azenkivo.Profile.ProfileFragment
import com.example.azenkivo.Tracking.TrackingFragment
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // Fokus koordinat sementara ketika pengguna memilih laporan/posko atau mengirim SOS
    var pendingMapFocus: Triple<Double, Double, String>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Status bar transparan
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0) // bottom = 0
            insets
        }

        // HomeFragment sebagai fragment default
        if (savedInstanceState == null) {
            replaceFragment(HomeFragment())
        }
        terapkanWarnaHeader(binding.bottomNavView.selectedItemId)


        binding.bottomNavView.setOnItemSelectedListener {
            when (it.itemId) {
                R.id.beranda -> {
                    replaceFragment(HomeFragment())
                    terapkanWarnaHeader(R.id.beranda)
                    true
                }
                R.id.tracking -> {
                    replaceFragment(TrackingFragment())
                    terapkanWarnaHeader(R.id.tracking)
                    true
                }
                R.id.panduan -> {
                    replaceFragment(PanduanFragment())
                    terapkanWarnaHeader(R.id.panduan)
                    true
                }
                R.id.laporan -> {
                    replaceFragment(FragmentLaporan())
                    terapkanWarnaHeader(R.id.laporan)
                    true
                }
                R.id.profil -> {
                    replaceFragment(ProfileFragment())
                    terapkanWarnaHeader(R.id.profil)
                    true
                }
                else -> false // false jika item tidak dikenal
            }
        }
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            // .addToBackStack sengaja dinonaktifkan
            .commit()
    }

    // Area status bar mengikuti bagian atas tab aktif
    private fun terapkanWarnaHeader(menuId: Int) {
        val warna = when (menuId) {
            R.id.beranda -> R.color.brand
            R.id.tracking -> R.color.map_bg
            else -> R.color.canvas
        }
        binding.main.setBackgroundColor(ContextCompat.getColor(this, warna))
        WindowCompat.getInsetsController(window, binding.main).isAppearanceLightStatusBars =
            (menuId != R.id.beranda)
    }

    // Dipanggil dari Fragment untuk pindah tab
    fun bukaTab(menuId: Int) {
        binding.bottomNavView.selectedItemId = menuId
    }

    // Pindah ke tab Live Tracking sekaligus memfokuskan kamera peta ke koordinat tertentu
    fun bukaPetaDiLokasi(lat: Double, lng: Double, label: String) {
        pendingMapFocus = Triple(lat, lng, label)
        binding.bottomNavView.selectedItemId = R.id.tracking
    }

    // Option Menu Toolbar
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.toolbar_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_notifikasi -> {
                showNotifikasiDialog()
                true
            }
            R.id.action_pesan_darurat -> {
                kirimPesanDarurat()
                true
            }
            R.id.action_kontak_keluarga -> {
                teleponKontakKeluarga()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // Bagikan pesan minta tolong lewat WhatsApp, SMS, dll.
    private fun kirimPesanDarurat() {
        val nama = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("username", null)?.takeIf { it.isNotBlank() } ?: ""
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, getString(R.string.pesan_darurat_isi, nama).replace("  ", " "))
        }
        startActivity(Intent.createChooser(intent, getString(R.string.pesan_darurat_pilih)))
    }

    // Telepon nomor kontak keluarga yang diisi di Profil
    private fun teleponKontakKeluarga() {
        val kontak = getSharedPreferences("user_pref", MODE_PRIVATE).getString("kontak_darurat", null)
        // Ambil angka saja dari isian, contoh "Ibu - 0812 3456 7890" -> "081234567890"
        val nomor = kontak?.filter { it.isDigit() } ?: ""
        if (nomor.length >= 6) {
            startActivity(Intent(Intent.ACTION_DIAL, "tel:$nomor".toUri()))
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.kontak_kosong_judul)
                .setMessage(R.string.kontak_kosong_pesan)
                .setPositiveButton(R.string.kontak_kosong_isi) { dialog, _ ->
                    dialog.dismiss()
                    bukaTab(R.id.profil)
                }
                .setNegativeButton(R.string.kontak_kosong_batal) { dialog, _ -> dialog.dismiss() }
                .show()
        }
    }

    private fun showNotifikasiDialog() {
        val pref = getSharedPreferences("user_pref", MODE_PRIVATE)
        if (!pref.getBoolean("notif_siaga", true)) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Peringatan Darurat")
                .setMessage("Ringkasan peringatan darurat sedang dinonaktifkan di Profil.")
                .setPositiveButton("Buka Profil") { dialog, _ ->
                    dialog.dismiss()
                    bukaTab(R.id.profil)
                }
                .setNeutralButton("Info BMKG") { dialog, _ ->
                    dialog.dismiss()
                    startActivity(Intent(this, WebViewActivity::class.java))
                }
                .setNegativeButton("Tutup", null)
                .show()
            return
        }

        val tenantName = RetrofitClient.getTenantName(this)
        val filter = RetrofitClient.tenantFilter(this)
        val loadingDialog = MaterialAlertDialogBuilder(this)
            .setTitle("Peringatan Terbaru")
            .setMessage("Memuat laporan darurat di $tenantName...")
            .setNegativeButton("Batal", null)
            .show()

        lifecycleScope.launch {
            try {
                val items = RetrofitClient.service
                    .getLaporan(filter = filter, perPage = 5)
                    .items
                if (isFinishing || isDestroyed) return@launch
                loadingDialog.dismiss()

                if (items.isEmpty()) {
                    MaterialAlertDialogBuilder(this@MainActivity)
                        .setTitle("Peringatan Terbaru")
                        .setMessage("Belum ada laporan darurat aktif di $tenantName.")
                        .setPositiveButton("Info BMKG") { d, _ ->
                            d.dismiss()
                            startActivity(Intent(this@MainActivity, WebViewActivity::class.java))
                        }
                        .setNegativeButton("Tutup", null)
                        .show()
                } else {
                    val labels = items.map { "${it.tingkatDarurat} · ${it.judul} (${it.lokasi})" }
                        .toTypedArray()
                    MaterialAlertDialogBuilder(this@MainActivity)
                        .setTitle("Peringatan Terbaru ($tenantName)")
                        .setItems(labels) { d, idx ->
                            d.dismiss()
                            val chosen = items[idx]
                            if (chosen.latitude != 0.0 || chosen.longitude != 0.0) {
                                bukaPetaDiLokasi(chosen.latitude, chosen.longitude, chosen.judul)
                            } else {
                                bukaTab(R.id.laporan)
                            }
                        }
                        .setNeutralButton("Info BMKG") { d, _ ->
                            d.dismiss()
                            startActivity(Intent(this@MainActivity, WebViewActivity::class.java))
                        }
                        .setPositiveButton("Tutup", null)
                        .show()
                }
            } catch (e: Exception) {
                if (isFinishing || isDestroyed) return@launch
                loadingDialog.dismiss()
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setTitle("Peringatan Terbaru")
                    .setMessage("Gagal memuat laporan darurat terbaru. Periksa koneksi internet Anda.")
                    .setPositiveButton("Coba lagi") { d, _ ->
                        d.dismiss()
                        showNotifikasiDialog()
                    }
                    .setNeutralButton("Info BMKG") { d, _ ->
                        d.dismiss()
                        startActivity(Intent(this@MainActivity, WebViewActivity::class.java))
                    }
                    .setNegativeButton("Tutup", null)
                    .show()
            }
        }
    }

    fun showLogoutDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_logout_title))
            .setMessage(getString(R.string.dialog_logout_message))
            .setIcon(R.drawable.ic_app_mark)
            .setCancelable(false)
            .setPositiveButton(getString(R.string.dialog_logout_yes)) { dialog, _ ->
                val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
                val tutorialSeen = sharedPref.getBoolean("tutorial_seen", false)
                sharedPref.edit {
                    clear()
                    putBoolean("tutorial_seen", tutorialSeen) // tutorial tidak muncul lagi
                }
                dialog.dismiss()

                Toast.makeText(this, R.string.main_logout_toast, Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton(getString(R.string.dialog_logout_no)) { dialog, _ ->
                dialog.dismiss()
                Toast.makeText(this, R.string.main_stay_toast, Toast.LENGTH_SHORT).show()
            }
            .show()
    }
}
