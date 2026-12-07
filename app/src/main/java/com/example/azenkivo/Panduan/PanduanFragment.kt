package com.example.azenkivo.Panduan

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.widget.ViewPager2
import com.example.azenkivo.R
import com.example.azenkivo.TutorialActivity
import com.example.azenkivo.databinding.FragmentPanduanBinding
import com.google.android.material.tabs.TabLayoutMediator

/**
 * Fragment Panduan AZENKIVO
 * Modul P9: Toolbar Menu Tutorial
 * Modul P10: TabLayout + ViewPager2 + TabLayoutMediator (3 tab: P3K, Bencana, Fasilitas)
 */
class PanduanFragment : Fragment() {

    private var _binding: FragmentPanduanBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPanduanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.pand_title)
        (requireActivity() as AppCompatActivity).supportActionBar?.subtitle = getString(R.string.pand_subtitle)

        // Option menu di Toolbar: ikon Info membuka Tutorial (Modul P9 5.4)
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.panduan_toolbar_menu, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    R.id.action_tutorial -> {
                        val intent = Intent(requireContext(), TutorialActivity::class.java)
                        intent.putExtra(TutorialActivity.EXTRA_DARI_MENU, true)
                        startActivity(intent)
                        true
                    }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        // 1. Inisialisasi adapter (Modul P10 1.4)
        val tabsAdapter = PanduanTabsAdapter(this)

        // 2. Pasang adapter ke ViewPager2
        binding.viewPagerPanduan.adapter = tabsAdapter

        // 3. Hubungkan TabLayout dan ViewPager2, beri ikon & badge (Modul P10 2.1)
        val warnaBadge = ContextCompat.getColor(requireContext(), R.color.accent)
        val warnaTeksBadge = ContextCompat.getColor(requireContext(), R.color.white)

        TabLayoutMediator(binding.tabLayoutPanduan, binding.viewPagerPanduan) { tab, position ->
            when (position) {
                0 -> {
                    tab.text = getString(R.string.tab_panduan_p3k)
                    tab.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_tab_medis)
                    // Badge angka: jumlah SOP P3K (5 panduan)
                    val badge = tab.getOrCreateBadge()
                    badge.isVisible = true
                    badge.number = 5
                    badge.backgroundColor = warnaBadge
                    badge.badgeTextColor = warnaTeksBadge
                }
                1 -> {
                    tab.text = getString(R.string.tab_panduan_bencana)
                    tab.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_tab_bencana)
                    // Badge angka: jumlah SOP bencana (3 panduan)
                    val badge = tab.getOrCreateBadge()
                    badge.isVisible = true
                    badge.number = 3
                    badge.backgroundColor = warnaBadge
                    badge.badgeTextColor = warnaTeksBadge
                }
                2 -> {
                    tab.text = getString(R.string.tab_panduan_fasilitas)
                    tab.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_tab_fasilitas)
                    // Badge titik: penanda data fasilitas baru
                    val badge = tab.getOrCreateBadge()
                    badge.isVisible = true
                    badge.backgroundColor = warnaBadge
                }
            }
        }.attach()

        // Badge titik Fasilitas hilang setelah tab dibuka
        binding.viewPagerPanduan.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (position == 2) {
                    binding.tabLayoutPanduan.getTabAt(2)?.removeBadge()
                }
            }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
