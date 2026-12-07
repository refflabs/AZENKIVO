package com.example.azenkivo.Panduan

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.azenkivo.R
import com.example.azenkivo.databinding.ItemSopBinding

// Adapter RecyclerView daftar SOP (pola ProductAdapter, Modul P10 4.4)
class SopAdapter(
    private val sopList: List<SopModel>,
    private val onItemClick: (SopModel) -> Unit
) : RecyclerView.Adapter<SopAdapter.SopViewHolder>() {

    inner class SopViewHolder(val binding: ItemSopBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SopViewHolder {
        val binding = ItemSopBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return SopViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SopViewHolder, position: Int) {
        val item = sopList[position]
        val context = holder.itemView.context
        with(holder.binding) {
            tvJudulSop.text = item.title
            tvDeskripsiSop.text = item.desc
            tvKategoriSop.text = item.kategori
            tvBadgeSop.text = item.badge

            // Isi kedua kondisi (if dan else) karena baris dipakai ulang (Modul P10 PENTING)
            if (item.kategori == "Pertolongan Pertama (P3K)") {
                ivIconSop.setImageResource(R.drawable.ic_tab_medis)
                ivIconSop.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.brand))
                tvKategoriSop.setTextColor(ContextCompat.getColor(context, R.color.brand))
                tvBadgeSop.setBackgroundResource(R.drawable.bg_badge_accent)
                tvBadgeSop.setTextColor(ContextCompat.getColor(context, R.color.accent_strong))
            } else {
                ivIconSop.setImageResource(R.drawable.ic_tab_bencana)
                ivIconSop.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.danger_strong))
                tvKategoriSop.setTextColor(ContextCompat.getColor(context, R.color.danger_strong))
                tvBadgeSop.setBackgroundResource(R.drawable.bg_badge_danger)
                tvBadgeSop.setTextColor(ContextCompat.getColor(context, R.color.danger_strong))
            }

            root.contentDescription =
                context.getString(R.string.pand_card_desc, item.title, item.kategori, item.desc)
            root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun getItemCount(): Int = sopList.size
}
