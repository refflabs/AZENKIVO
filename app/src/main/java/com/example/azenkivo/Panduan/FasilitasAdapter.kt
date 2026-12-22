package com.example.azenkivo.Panduan

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.azenkivo.R
import com.example.azenkivo.databinding.ItemFasilitasBinding

class FasilitasAdapter(
    private val fasilitasList: List<FasilitasModel>,
    private val distanceFormatter: (FasilitasModel) -> String?,
    private val onItemClick: (FasilitasModel) -> Unit
) : RecyclerView.Adapter<FasilitasAdapter.FasilitasViewHolder>() {

    inner class FasilitasViewHolder(val binding: ItemFasilitasBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FasilitasViewHolder {
        val binding = ItemFasilitasBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return FasilitasViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FasilitasViewHolder, position: Int) {
        val item = fasilitasList[position]
        val context = holder.itemView.context
        val jarak = distanceFormatter(item)
        val isKesehatan = item.kategori == "Kesehatan"

        with(holder.binding) {
            bannerFasilitas.setBackgroundColor(
                ContextCompat.getColor(
                    context,
                    if (isKesehatan) R.color.brand_tint else R.color.accent_tint
                )
            )
            imgFasilitas.setImageResource(item.iconRes)
            imgFasilitas.imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(
                    context,
                    if (isKesehatan) R.color.brand else R.color.accent
                )
            )
            tvJenisFasilitas.text = item.jenis
            tvNamaFasilitas.text = item.nama
            tvJarakFasilitas.text = if (jarak != null) {
                context.getString(R.string.fas_jarak, jarak, item.layanan)
            } else {
                item.layanan
            }
            root.contentDescription = if (jarak != null) {
                context.getString(R.string.fas_card_desc, item.nama, item.jenis, jarak, item.layanan)
            } else {
                context.getString(R.string.fas_card_desc_no_dist, item.nama, item.jenis, item.layanan)
            }
            root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun getItemCount(): Int = fasilitasList.size
}
