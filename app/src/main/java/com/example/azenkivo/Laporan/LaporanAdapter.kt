package com.example.azenkivo.Laporan

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.databinding.ItemLaporanBinding
import java.util.Locale

class LaporanAdapter(
    private val onEdit: (Any) -> Unit,
    private val onDelete: (Any) -> Unit,
    private val onOpenMap: ((Double, Double, String) -> Unit)? = null
) : RecyclerView.Adapter<LaporanAdapter.ViewHolder>() {

    private val items = mutableListOf<Any>()

    class ViewHolder(val binding: ItemLaporanBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemLaporanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val item = items[position]
        val waktu: String?
        val lat: Double
        val lng: Double
        val label: String

        when (item) {
            is Laporan -> {
                tvTingkatDarurat.text = item.tingkatDarurat.uppercase(Locale.getDefault())
                tvJudul.text = item.judul
                tvLokasi.text = "Lokasi: ${item.lokasi}"
                tvDeskripsi.text = item.deskripsi
                waktu = item.created
                lat = item.latitude
                lng = item.longitude
                label = item.judul
            }
            is Posko -> {
                tvTingkatDarurat.text = "KAPASITAS: ${item.kapasitas.uppercase(Locale.getDefault())}"
                tvJudul.text = item.namaPosko
                tvLokasi.text = "Alamat: ${item.alamat}"
                tvDeskripsi.text = "Kontak PJ: ${item.kontakPj}"
                waktu = item.created
                lat = item.latitude
                lng = item.longitude
                label = item.namaPosko
            }
            else -> {
                waktu = null
                lat = 0.0
                lng = 0.0
                label = ""
            }
        }

        val gpsText = if (lat != 0.0 || lng != 0.0) {
            String.format(Locale.US, " · GPS %.4f, %.4f", lat, lng)
        } else {
            ""
        }
        tvWaktu.text = "Waktu: ${waktu?.take(16)?.replace("T", " ") ?: "-"}$gpsText"

        root.setOnClickListener {
            if ((lat != 0.0 || lng != 0.0) && onOpenMap != null) {
                onOpenMap.invoke(lat, lng, label)
            }
        }
        btnEdit.setOnClickListener { onEdit(item) }
        btnDelete.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount() = items.size

    fun updateData(newItems: List<Any>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }
}
