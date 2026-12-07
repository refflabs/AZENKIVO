package com.example.azenkivo.Panduan

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.azenkivo.R
import com.example.azenkivo.databinding.ItemFasilitasBinding

// Adapter RecyclerView fasilitas darurat (Modul P10 4.4)
class FasilitasAdapter(
    private val fasilitasList: List<FasilitasModel>,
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
        with(holder.binding) {
            tvJenisFasilitas.text = item.jenis
            tvNamaFasilitas.text = item.nama
            tvJarakFasilitas.text = context.getString(R.string.fas_jarak, item.jarak, item.layanan)
            Glide.with(context)
                .load(item.imageUrl)
                .placeholder(R.drawable.bg_image_placeholder)
                .error(R.drawable.bg_image_placeholder)
                .centerCrop()
                .into(imgFasilitas)
            root.contentDescription = context.getString(
                R.string.fas_card_desc, item.nama, item.jenis, item.jarak, item.layanan
            )
            root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun getItemCount(): Int = fasilitasList.size
}
