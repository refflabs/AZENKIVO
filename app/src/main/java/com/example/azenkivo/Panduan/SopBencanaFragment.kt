package com.example.azenkivo.Panduan

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.azenkivo.R
import com.example.azenkivo.SopDetailActivity
import com.example.azenkivo.databinding.FragmentSopListBinding

// Tab 2 Panduan: daftar SOP mitigasi bencana dengan RecyclerView (Modul P10)
class SopBencanaFragment : Fragment() {

    private var _binding: FragmentSopListBinding? = null
    private val binding get() = _binding!!

    // Data SOP kategori Mitigasi Bencana
    private val sopList = listOf(
        SopModel(
            title = "Gempa Bumi",
            desc = "Merunduk, berlindung, bertahan",
            kategori = "Mitigasi Bencana",
            badge = "DROP • COVER • HOLD",
            nomor = "112",
            langkahJudul = arrayOf(
                "Merunduk",
                "Berlindung",
                "Bertahan",
                "Evakuasi ke Titik Kumpul"
            ),
            langkahIsi = arrayOf(
                "Segera turunkan badan ke lantai agar tidak terjatuh saat guncangan.",
                "Masuk ke bawah meja yang kokoh dan lindungi kepala serta leher dengan tangan.",
                "Pegang kaki meja sampai guncangan berhenti. Jauhi kaca, lemari, dan jendela.",
                "Setelah guncangan berhenti, keluar lewat tangga menuju area terbuka. Waspadai gempa susulan."
            )
        ),
        SopModel(
            title = "Kebakaran Gedung",
            desc = "Evakuasi lewat tangga darurat",
            kategori = "Mitigasi Bencana",
            badge = "JANGAN PAKAI LIFT",
            nomor = "113",
            langkahJudul = arrayOf(
                "Beri Peringatan",
                "Gunakan Tangga Darurat",
                "Merangkak di Bawah Asap",
                "Kumpul & Hubungi 113"
            ),
            langkahIsi = arrayOf(
                "Teriakkan \"Kebakaran!\" dan bunyikan alarm agar orang lain segera keluar.",
                "Jangan memakai lift. Ikuti tanda jalur evakuasi menuju pintu keluar.",
                "Asap naik ke atas. Merangkak rendah dan tutup hidung dengan kain basah.",
                "Tuju titik kumpul, jangan kembali ke dalam gedung, lalu hubungi pemadam kebakaran."
            )
        ),
        SopModel(
            title = "Banjir",
            desc = "Amankan listrik dan pindah ke tempat tinggi",
            kategori = "Mitigasi Bencana",
            badge = "MATIKAN LISTRIK",
            nomor = "115",
            langkahJudul = arrayOf(
                "Matikan Listrik & Gas",
                "Amankan Dokumen Penting",
                "Pindah ke Tempat Tinggi",
                "Hubungi 115 Bila Terjebak"
            ),
            langkahIsi = arrayOf(
                "Turunkan MCB dan tutup gas sebelum air masuk ke dalam rumah.",
                "Simpan dokumen dan barang berharga di wadah kedap air di tempat yang tinggi.",
                "Jangan menyeberangi arus. Arus setinggi 15 cm sudah bisa menjatuhkan orang dewasa.",
                "Hubungi Basarnas dan beri tanda keberadaan Anda dengan kain terang atau senter."
            )
        )
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSopListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvJudulDaftar.setText(R.string.pand_bencana_title)
        binding.tvJumlahSop.text = getString(R.string.pand_count, sopList.size)

        // Klik item -> buka SopDetailActivity (aksi ditentukan di Fragment, bukan di adapter)
        val sopAdapter = SopAdapter(sopList) { selectedItem ->
            val intent = Intent(requireContext(), SopDetailActivity::class.java)
            intent.putExtra("EXTRA_JUDUL", selectedItem.title)
            intent.putExtra("EXTRA_DESKRIPSI", selectedItem.desc)
            intent.putExtra("EXTRA_KATEGORI", selectedItem.kategori)
            intent.putExtra("EXTRA_BADGE", selectedItem.badge)
            intent.putExtra("EXTRA_NOMOR", selectedItem.nomor)
            intent.putExtra("EXTRA_LANGKAH_JUDUL", selectedItem.langkahJudul)
            intent.putExtra("EXTRA_LANGKAH_ISI", selectedItem.langkahIsi)
            startActivity(intent)
        }

        binding.rvSop.apply {
            // Mode Linear: satu SOP per baris
            layoutManager = LinearLayoutManager(requireContext())
            adapter = sopAdapter
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
