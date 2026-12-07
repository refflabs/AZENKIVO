package com.example.azenkivo.Panduan

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter

// Adapter ViewPager2 untuk 3 tab Panduan (Modul P10 1.3)
class PanduanTabsAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {

    // Jumlah total tab yang ada
    override fun getItemCount(): Int = 3

    // Menentukan Fragment yang ditampilkan berdasarkan posisi tab
    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> SopP3kFragment()
            1 -> SopBencanaFragment()
            2 -> FasilitasFragment()
            else -> throw IllegalStateException("Posisi tidak valid")
        }
    }
}
