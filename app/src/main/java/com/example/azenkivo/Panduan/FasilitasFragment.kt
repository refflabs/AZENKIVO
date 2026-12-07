package com.example.azenkivo.Panduan

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.example.azenkivo.R
import com.example.azenkivo.databinding.FragmentFasilitasBinding
import com.google.android.material.chip.Chip

// Tab Fasilitas: RecyclerView grid 2 kolom + filter ChipGroup (Modul P10 4 & 5.6)
class FasilitasFragment : Fragment() {

    private var _binding: FragmentFasilitasBinding? = null
    private val binding get() = _binding!!

    // Data fasilitas darurat di Pekanbaru (jarak adalah simulasi)
    private val fasilitasList = listOf(
        FasilitasModel("RSUD Arifin Achmad", "Rumah Sakit Umum", "Kesehatan", "2,4 km", "IGD 24 jam", "https://picsum.photos/seed/azk-rsud/400/300"),
        FasilitasModel("RS Awal Bros Sudirman", "Rumah Sakit", "Kesehatan", "1,8 km", "IGD 24 jam", "https://picsum.photos/seed/azk-awalbros/400/300"),
        FasilitasModel("RSUD Petala Bumi", "Rumah Sakit Daerah", "Kesehatan", "2,9 km", "IGD 24 jam", "https://picsum.photos/seed/azk-petala/400/300"),
        FasilitasModel("RS Santa Maria", "Rumah Sakit", "Kesehatan", "3,0 km", "IGD 24 jam", "https://picsum.photos/seed/azk-santamaria/400/300"),
        FasilitasModel("RS Bhayangkara", "Rumah Sakit Polri", "Kesehatan", "4,2 km", "IGD 24 jam", "https://picsum.photos/seed/azk-bhayangkara/400/300"),
        FasilitasModel("RS Eka Hospital", "Rumah Sakit", "Kesehatan", "5,1 km", "IGD 24 jam", "https://picsum.photos/seed/azk-eka/400/300"),
        FasilitasModel("Puskesmas Simpang Tiga", "Puskesmas", "Kesehatan", "3,6 km", "Rawat jalan", "https://picsum.photos/seed/azk-puskesmas/400/300"),
        FasilitasModel("PMI Kota Pekanbaru", "Unit Donor Darah", "Kesehatan", "2,2 km", "Stok darah", "https://picsum.photos/seed/azk-pmi/400/300"),
        FasilitasModel("Damkar Kota Pekanbaru", "Pemadam Kebakaran", "Penyelamatan", "1,5 km", "Siaga 113", "https://picsum.photos/seed/azk-damkar/400/300"),
        FasilitasModel("BPBD Kota Pekanbaru", "Posko Bencana", "Penyelamatan", "2,7 km", "Siaga bencana", "https://picsum.photos/seed/azk-bpbd/400/300"),
        FasilitasModel("Kantor SAR Pekanbaru", "Basarnas", "Penyelamatan", "6,3 km", "Siaga 115", "https://picsum.photos/seed/azk-sar/400/300"),
        FasilitasModel("Polresta Pekanbaru", "Kepolisian", "Penyelamatan", "2,0 km", "Siaga 110", "https://picsum.photos/seed/azk-polresta/400/300")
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

        // Mode Grid 2 kolom (Modul P10 4.6)
        binding.rvFasilitas.layoutManager = GridLayoutManager(requireContext(), 2)
        tampilkanFasilitas(null)

        // Filter dengan ChipGroup (Modul P9 2.2 & Tantangan P10 5.6)
        binding.chipGroupFasilitas.setOnCheckedStateChangeListener { group, checkedIds ->
            val selectedChipId = checkedIds.firstOrNull()
            if (selectedChipId != null) {
                val chip = group.findViewById<Chip>(selectedChipId)
                Toast.makeText(requireContext(), "Filter: ${chip.text}", Toast.LENGTH_SHORT).show()
            }
            val kategori = when (selectedChipId) {
                R.id.chipKesehatan -> "Kesehatan"
                R.id.chipPenyelamatan -> "Penyelamatan"
                else -> null
            }
            tampilkanFasilitas(kategori)
        }
    }

    // Buat daftar baru dengan filter lalu pasang adapter baru
    private fun tampilkanFasilitas(kategori: String?) {
        val hasil = if (kategori == null) {
            fasilitasList
        } else {
            fasilitasList.filter { it.kategori == kategori }
        }
        binding.tvJumlahFasilitas.text = getString(R.string.fas_count, hasil.size)

        binding.rvFasilitas.adapter = FasilitasAdapter(hasil) { selectedItem ->
            Toast.makeText(
                requireContext(),
                getString(R.string.fas_toast, selectedItem.nama, selectedItem.jarak),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
