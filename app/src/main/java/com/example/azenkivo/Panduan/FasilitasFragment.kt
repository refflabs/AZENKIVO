package com.example.azenkivo.Panduan

import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.example.azenkivo.MainActivity
import com.example.azenkivo.R
import com.example.azenkivo.data.location.LiveLocationHelper
import com.example.azenkivo.databinding.FragmentFasilitasBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class FasilitasFragment : Fragment() {

    private var _binding: FragmentFasilitasBinding? = null
    private val binding get() = _binding!!

    private var activeKategori: String? = null

    private val fasilitasList = listOf(
        FasilitasModel("RSUD Arifin Achmad", "Rumah Sakit Umum", "Kesehatan", "Jl. Diponegoro No. 2, Pekanbaru", "IGD 24 jam", "076121618", 0.5236, 101.4521, R.drawable.ic_tab_medis),
        FasilitasModel("RS Awal Bros Sudirman", "Rumah Sakit", "Kesehatan", "Jl. Jend. Sudirman No. 117, Pekanbaru", "IGD 24 jam", "076147333", 0.4969, 101.4562, R.drawable.ic_tab_medis),
        FasilitasModel("RSUD Petala Bumi", "Rumah Sakit Daerah", "Kesehatan", "Jl. Dr. Sutomo No. 65, Pekanbaru", "IGD 24 jam", "076123024", 0.5318, 101.4557, R.drawable.ic_tab_medis),
        FasilitasModel("RS Santa Maria", "Rumah Sakit", "Kesehatan", "Jl. Jend. Ahmad Yani No. 68, Pekanbaru", "IGD 24 jam", "076122213", 0.5245, 101.4437, R.drawable.ic_tab_medis),
        FasilitasModel("RS Bhayangkara", "Rumah Sakit Polri", "Kesehatan", "Jl. R.A. Kartini No. 14, Pekanbaru", "IGD 24 jam", "076126114", 0.5210, 101.4488, R.drawable.ic_tab_medis),
        FasilitasModel("RS Eka Hospital", "Rumah Sakit", "Kesehatan", "Jl. Soekarno-Hatta KM 6.5, Pekanbaru", "IGD 24 jam", "07616989999", 0.4820, 101.4197, R.drawable.ic_tab_medis),
        FasilitasModel("Puskesmas Simpang Tiga", "Puskesmas", "Kesehatan", "Jl. Kaharuddin Nasution, Pekanbaru", "Rawat jalan", "119", 0.4596, 101.4561, R.drawable.ic_ambulans),
        FasilitasModel("PMI Kota Pekanbaru", "Unit Donor Darah", "Kesehatan", "Jl. Diponegoro No. 40, Pekanbaru", "Stok darah", "076123126", 0.5229, 101.4547, R.drawable.ic_water_drop),
        FasilitasModel("Damkar Kota Pekanbaru", "Pemadam Kebakaran", "Penyelamatan", "Jl. Cempaka, Pekanbaru", "Siaga 113", "113", 0.5276, 101.4384, R.drawable.ic_damkar),
        FasilitasModel("BPBD Kota Pekanbaru", "Posko Bencana", "Penyelamatan", "Jl. Mustafa Sari, Pekanbaru", "Siaga 112", "112", 0.4987, 101.4554, R.drawable.ic_shield),
        FasilitasModel("Kantor SAR Pekanbaru", "Basarnas", "Penyelamatan", "Jl. Jend. Sudirman, Simpang Tiga", "Siaga 115", "115", 0.4609, 101.4472, R.drawable.ic_pelampung),
        FasilitasModel("Polresta Pekanbaru", "Kepolisian", "Penyelamatan", "Jl. Jend. Ahmad Yani No. 11, Pekanbaru", "Siaga 110", "110", 0.5313, 101.4426, R.drawable.ic_operator)
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFasilitasBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvFasilitas.layoutManager = GridLayoutManager(requireContext(), 2)
        tampilkanFasilitas(null)

        binding.chipGroupFasilitas.setOnCheckedStateChangeListener { _, checkedIds ->
            val selectedChipId = checkedIds.firstOrNull()
            val kategori = when (selectedChipId) {
                R.id.chipKesehatan -> "Kesehatan"
                R.id.chipPenyelamatan -> "Penyelamatan"
                else -> null
            }
            activeKategori = kategori
            tampilkanFasilitas(kategori)
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            tampilkanFasilitas(activeKategori)
        }
    }

    private fun tampilkanFasilitas(kategori: String?) {
        val ctx = requireContext()
        val posisi = LiveLocationHelper.getBestLastKnown(ctx)
        val filtered = if (kategori == null) {
            fasilitasList
        } else {
            fasilitasList.filter { it.kategori == kategori }
        }
        val hasil = if (posisi != null) {
            filtered.sortedBy { hitungJarakMeter(posisi, it) }
        } else {
            filtered
        }

        binding.tvJumlahFasilitas.text = getString(R.string.fas_count, hasil.size)
        binding.rvFasilitas.adapter = FasilitasAdapter(
            fasilitasList = hasil,
            distanceFormatter = { item ->
                posisi?.let { formatJarak(hitungJarakMeter(it, item)) }
            },
            onItemClick = { selectedItem ->
                tampilkanDetailFasilitas(selectedItem, posisi)
            }
        )
    }

    private fun tampilkanDetailFasilitas(item: FasilitasModel, posisi: Location?) {
        val jarakBaris = posisi?.let {
            "\nJarak dari lokasi Anda: ${formatJarak(hitungJarakMeter(it, item))}"
        }.orEmpty()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.nama)
            .setMessage(
                "${item.jenis} (${item.layanan})\n" +
                    "Alamat: ${item.alamat}$jarakBaris\n" +
                    "Nomor telepon: ${item.nomor}"
            )
            .setPositiveButton("Hubungi ${item.nomor}") { dialog, _ ->
                dialog.dismiss()
                startActivity(Intent(Intent.ACTION_DIAL, "tel:${item.nomor}".toUri()))
            }
            .setNeutralButton("Lihat di Peta") { dialog, _ ->
                dialog.dismiss()
                (requireActivity() as? MainActivity)
                    ?.bukaPetaDiLokasi(item.latitude, item.longitude, item.nama)
            }
            .setNegativeButton(R.string.home_dialog_close, null)
            .show()
    }

    private fun hitungJarakMeter(posisi: Location, item: FasilitasModel): Float {
        val hasil = FloatArray(1)
        Location.distanceBetween(
            posisi.latitude, posisi.longitude,
            item.latitude, item.longitude,
            hasil
        )
        return hasil[0]
    }

    private fun formatJarak(meter: Float): String {
        return if (meter < 1000) {
            "${meter.toInt()} m"
        } else {
            String.format(Locale.forLanguageTag("id-ID"), "%.1f km", meter / 1000)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
