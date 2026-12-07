package com.example.azenkivo.Laporan

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.azenkivo.MainActivity
import com.example.azenkivo.R
import com.example.azenkivo.data.AppDatabase
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.entity.LaporanEntity
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.databinding.FragmentLaporanBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class FragmentLaporan : Fragment() {
    private var _binding: FragmentLaporanBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: LaporanAdapter
    private var loadJob: Job? = null

    private val isPoskoMode get() = binding.chipGroupTabel.checkedChipId == R.id.chipPosko

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLaporanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        perbaruiHeaderTenant()

        adapter = LaporanAdapter(
            onEdit = { item -> openForm(item) },
            onDelete = { item -> confirmDelete(item) },
            onOpenMap = { lat, lng, label ->
                (requireActivity() as? MainActivity)?.bukaPetaDiLokasi(lat, lng, label)
            }
        )
        binding.rvLaporan.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLaporan.adapter = adapter

        binding.chipGroupTabel.setOnCheckedStateChangeListener { _, _ -> loadData() }
        binding.fabAddLaporan.setOnClickListener { openForm() }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            perbaruiHeaderTenant()
            loadData()
        }
    }

    private fun perbaruiHeaderTenant() {
        val ctx = requireContext()
        val tenantName = RetrofitClient.getTenantName(ctx)
        val tenantPlan = RetrofitClient.getTenantPlan(ctx)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = "Laporan & Posko"
            subtitle = "$tenantName · $tenantPlan"
        }
    }

    private fun openForm(item: Any? = null) {
        val intent = Intent(requireContext(), LaporanFormActivity::class.java)
            .putExtra("mode", if (isPoskoMode) "posko" else "laporan")
        when (item) {
            is Laporan -> intent
                .putExtra("id", item.id)
                .putExtra("f1", item.judul)
                .putExtra("f2", item.lokasi)
                .putExtra("f3", item.tingkatDarurat)
                .putExtra("f4", item.deskripsi)
                .putExtra("lat", item.latitude)
                .putExtra("lng", item.longitude)
            is Posko -> intent
                .putExtra("id", item.id)
                .putExtra("f1", item.namaPosko)
                .putExtra("f2", item.alamat)
                .putExtra("f3", item.kapasitas)
                .putExtra("f4", item.kontakPj)
                .putExtra("lat", item.latitude)
                .putExtra("lng", item.longitude)
        }
        startActivity(intent)
    }

    private fun loadData() {
        // Batalkan request sebelumnya agar perpindahan chip cepat tidak saling menimpa
        loadJob?.cancel()
        val poskoMode = isPoskoMode
        val ctx = requireContext()
        val filter = RetrofitClient.tenantFilter(ctx)

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            binding.progressLaporan.isVisible = true
            try {
                val api = RetrofitClient.service
                val list: List<Any> = if (poskoMode) {
                    api.getPosko(filter = filter).items
                } else {
                    val laporanItems = api.getLaporan(filter = filter).items
                    simpanCacheRoom(laporanItems)
                    laporanItems
                }
                if (_binding == null || isPoskoMode != poskoMode) return@launch
                adapter.updateData(list)
                binding.tvEmptyLaporan.isVisible = list.isEmpty()
            } catch (e: Exception) {
                if (_binding == null) return@launch
                if (!poskoMode) {
                    // Fallback offline: baca cache Room Database (Modul P12)
                    val cached = AppDatabase.getInstance(ctx).laporanDao().getAll().map {
                        Laporan(
                            id = it.id.toString(),
                            judul = it.judul,
                            lokasi = it.lokasi,
                            tingkatDarurat = it.tingkatDarurat,
                            deskripsi = it.deskripsi
                        )
                    }
                    if (cached.isNotEmpty()) {
                        adapter.updateData(cached)
                        binding.tvEmptyLaporan.isVisible = false
                        Toast.makeText(ctx, "Mode offline: menampilkan laporan tersimpan", Toast.LENGTH_SHORT).show()
                        binding.progressLaporan.isVisible = false
                        return@launch
                    }
                }
                Toast.makeText(ctx, "Gagal memuat data, periksa koneksi internet", Toast.LENGTH_SHORT).show()
            } finally {
                if (_binding != null) binding.progressLaporan.isVisible = false
            }
        }
    }

    // Sinkronkan data terbaru ke Room lokal agar tetap tersedia saat jaringan terputus
    private suspend fun simpanCacheRoom(items: List<Laporan>) {
        runCatching {
            val dao = AppDatabase.getInstance(requireContext()).laporanDao()
            dao.clearAll()
            items.forEach {
                dao.insert(
                    LaporanEntity(
                        judul = it.judul,
                        lokasi = it.lokasi,
                        tingkatDarurat = it.tingkatDarurat,
                        deskripsi = it.deskripsi
                    )
                )
            }
        }
    }

    private fun confirmDelete(item: Any) {
        val (id, label) = when (item) {
            is Laporan -> item.id to item.judul
            is Posko -> item.id to item.namaPosko
            else -> return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus laporan")
            .setMessage("Hapus '$label' dari daftar?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        val api = RetrofitClient.service
                        val res = if (item is Posko) api.deletePosko(id) else api.deleteLaporan(id)
                        if (_binding == null) return@launch
                        if (res.isSuccessful) {
                            Toast.makeText(requireContext(), "Data dihapus", Toast.LENGTH_SHORT).show()
                            loadData()
                        } else {
                            Toast.makeText(requireContext(), "Gagal menghapus data", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        if (_binding != null) {
                            Toast.makeText(requireContext(), "Koneksi internet terganggu", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }.show()
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        binding.rvLaporan.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
