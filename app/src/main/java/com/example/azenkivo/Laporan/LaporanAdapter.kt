package com.example.azenkivo.Laporan

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.azenkivo.R
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.databinding.ItemLaporanBinding
import java.util.Locale

class LaporanAdapter(
    private val onEdit: (Any) -> Unit,
    private val onDelete: (Any) -> Unit,
    private val onOpenMap: ((Double, Double, String) -> Unit)? = null
) : ListAdapter<LaporanAdapter.RowItem, LaporanAdapter.ViewHolder>(DIFF_CALLBACK) {

    data class RowItem(
        val data: Any,
        val canModify: Boolean
    )

    class ViewHolder(val binding: ItemLaporanBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemLaporanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val ctx = root.context
        val row = getItem(position)
        val item = row.data
        val waktu: String?
        val lat: Double
        val lng: Double
        val label: String

        when (item) {
            is Laporan -> {
                tvTingkatDarurat.text = item.tingkatDarurat
                when (item.tingkatDarurat.lowercase(Locale.ROOT)) {
                    "waspada" -> warnaiLencana(this, R.drawable.bg_badge_accent, R.color.accent_strong)
                    "siaga" -> warnaiLencana(this, R.drawable.bg_badge_brand, R.color.brand)
                    else -> warnaiLencana(this, R.drawable.bg_badge_darurat, R.color.danger_strong)
                }
                tvJudul.text = item.judul
                tvLokasi.text = item.lokasi
                tvDeskripsi.text = item.deskripsi
                waktu = item.created
                lat = item.latitude
                lng = item.longitude
                label = item.judul
            }
            is Posko -> {
                tvTingkatDarurat.text = ctx.getString(R.string.laporan_kapasitas, item.kapasitas)
                warnaiLencana(this, R.drawable.bg_badge_posko, R.color.safety_green)
                tvJudul.text = item.namaPosko
                tvLokasi.text = item.alamat
                tvDeskripsi.text = ctx.getString(R.string.laporan_kontak_pj, item.kontakPj)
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
            String.format(Locale.US, ", GPS %.4f, %.4f", lat, lng)
        } else {
            ""
        }
        tvWaktu.text = ctx.getString(
            R.string.laporan_dibuat,
            waktu?.take(16)?.replace("T", " ") ?: "-",
            gpsText
        )

        btnEdit.isVisible = row.canModify
        btnDelete.isVisible = row.canModify

        root.setOnClickListener {
            if ((lat != 0.0 || lng != 0.0) && onOpenMap != null) {
                onOpenMap.invoke(lat, lng, label)
            }
        }
        btnEdit.setOnClickListener { onEdit(item) }
        btnDelete.setOnClickListener { onDelete(item) }
    }

    private fun warnaiLencana(baris: ItemLaporanBinding, @DrawableRes latar: Int, @ColorRes teks: Int) {
        baris.tvTingkatDarurat.setBackgroundResource(latar)
        baris.tvTingkatDarurat.setTextColor(ContextCompat.getColor(baris.root.context, teks))
    }

    fun updateData(newItems: List<RowItem>, onCommitted: (() -> Unit)? = null) {
        submitList(newItems, onCommitted)
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RowItem>() {
            override fun areItemsTheSame(oldItem: RowItem, newItem: RowItem): Boolean {
                val oldData = oldItem.data
                val newData = newItem.data
                return when {
                    oldData is Laporan && newData is Laporan -> oldData.id == newData.id
                    oldData is Posko && newData is Posko -> oldData.id == newData.id
                    else -> false
                }
            }

            override fun areContentsTheSame(oldItem: RowItem, newItem: RowItem): Boolean =
                oldItem == newItem
        }
    }
}
