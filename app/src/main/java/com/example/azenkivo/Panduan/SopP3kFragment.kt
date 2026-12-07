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

// Tab 1 Panduan: daftar SOP P3K dengan RecyclerView (Modul P10)
class SopP3kFragment : Fragment() {

    private var _binding: FragmentSopListBinding? = null
    private val binding get() = _binding!!

    // Data SOP kategori Pertolongan Pertama (P3K)
    private val sopList = listOf(
        SopModel(
            title = "Resusitasi Jantung Paru (CPR)",
            desc = "Penanganan henti napas & henti jantung",
            kategori = "Pertolongan Pertama (P3K)",
            badge = "GOLDEN RATIO 30:2",
            nomor = "119",
            langkahJudul = arrayOf(
                "Cek Respon & Kesadaran Korban",
                "Buka Jalan Napas & Periksa Napas",
                "Kompresi Dada 30 Kali Cepat & Kuat",
                "Beri 2 Kali Napas Buatan & Ulangi"
            ),
            langkahIsi = arrayOf(
                "Tepuk bahu perlahan dan panggil dengan suara lantang. Jika tidak merespon, segera panggil bantuan 119.",
                "Tengadahkan kepala, topang dagu (head-tilt chin-lift). Dekatkan pipi ke hidung untuk merasakan hembusan.",
                "Letakkan tumit tangan di tengah dada, kedalaman 5-6 cm. Kecepatan 100-120 kali kompresi per menit.",
                "Tutup hidung korban, tiupkan napas hingga dada mengembang. Lakukan hingga korban bernapas atau ambulans tiba."
            )
        ),
        SopModel(
            title = "Pendarahan Hebat",
            desc = "Hentikan darah dengan tekanan langsung",
            kategori = "Pertolongan Pertama (P3K)",
            badge = "TEKAN LANGSUNG",
            nomor = "119",
            langkahJudul = arrayOf(
                "Lindungi Diri",
                "Tekan Luka dengan Kuat",
                "Tambah Lapisan Bila Tembus",
                "Baringkan & Panggil 119"
            ),
            langkahIsi = arrayOf(
                "Gunakan sarung tangan atau plastik bersih sebelum menyentuh darah korban.",
                "Tekan langsung luka memakai kain bersih atau kassa steril tanpa dilepas-lepas.",
                "Jangan angkat kain pertama. Tambahkan kain baru di atasnya dan terus tekan.",
                "Baringkan korban, jaga tetap hangat, dan hubungi ambulans bila darah tidak berhenti."
            )
        ),
        SopModel(
            title = "Luka Bakar",
            desc = "Dinginkan luka dengan air mengalir",
            kategori = "Pertolongan Pertama (P3K)",
            badge = "AIR MENGALIR 20 MENIT",
            nomor = "119",
            langkahJudul = arrayOf(
                "Jauhkan dari Sumber Panas",
                "Dinginkan 20 Menit",
                "Lepas Perhiasan",
                "Tutup dengan Longgar"
            ),
            langkahIsi = arrayOf(
                "Pastikan api atau sumber panas sudah padam dan lokasi aman.",
                "Alirkan air bersih bersuhu biasa ke luka selama 20 menit. Jangan memakai es.",
                "Lepaskan cincin, jam, atau pakaian ketat di sekitar luka sebelum membengkak.",
                "Tutup dengan plastik wrap atau kain bersih. Jangan oles pasta gigi, mentega, atau kecap."
            )
        ),
        SopModel(
            title = "Tersedak",
            desc = "Tepukan punggung & hentakan perut",
            kategori = "Pertolongan Pertama (P3K)",
            badge = "5 TEPUKAN + 5 HENTAKAN",
            nomor = "119",
            langkahJudul = arrayOf(
                "Pastikan Korban Tersedak",
                "5 Tepukan Punggung",
                "5 Hentakan Perut",
                "Ulangi atau Mulai CPR"
            ),
            langkahIsi = arrayOf(
                "Tanya \"Apakah kamu tersedak?\". Jika korban masih bisa batuk, dorong untuk terus batuk.",
                "Condongkan badan korban ke depan, tepuk keras di antara tulang belikat sebanyak 5 kali.",
                "Berdiri di belakang korban, kepalkan tangan di atas pusar, hentakkan ke dalam dan ke atas.",
                "Ulangi sampai benda keluar. Jika korban tidak sadar, panggil 119 dan mulai CPR."
            )
        ),
        SopModel(
            title = "Patah Tulang",
            desc = "Imobilisasi tanpa meluruskan tulang",
            kategori = "Pertolongan Pertama (P3K)",
            badge = "JANGAN DIGERAKKAN",
            nomor = "119",
            langkahJudul = arrayOf(
                "Jangan Gerakkan Bagian Cedera",
                "Pasang Bidai",
                "Kompres Dingin",
                "Bawa ke Fasilitas Kesehatan"
            ),
            langkahIsi = arrayOf(
                "Biarkan posisi tulang seperti saat ditemukan, jangan mencoba meluruskannya.",
                "Ikat bidai (papan atau kardus) melewati sendi di atas dan di bawah bagian yang patah.",
                "Kompres dengan es yang dibungkus kain untuk mengurangi bengkak dan nyeri.",
                "Hubungi 119, terutama bila tulang menembus kulit atau cedera di leher dan punggung."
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

        binding.tvJudulDaftar.text = "Pertolongan Pertama (P3K)"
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
