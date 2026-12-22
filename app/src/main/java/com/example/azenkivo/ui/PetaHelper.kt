package com.example.azenkivo.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Drawable
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.example.azenkivo.R
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import java.io.File
import java.util.Locale

// Fungsi peta yang dipakai bersama oleh Beranda dan Tracking
object PetaHelper {

    // Titik tengah saat GPS belum terbaca
    val TITIK_PEKANBARU = GeoPoint(0.5280, 101.4470)

    private val sumberPeta = XYTileSource(
        "OpenStreetMapAzenkivo",
        0, 19, 256, ".png",
        arrayOf("https://tile.openstreetmap.org/")
    )

    // Wajib dipanggil sebelum layout yang berisi MapView di-inflate
    fun siapkanKonfigurasi(context: Context) {
        val folder = File(context.applicationContext.cacheDir, "osmdroid")
        Configuration.getInstance().apply {
            userAgentValue = "AZENKIVO/1.0 (https://azenkivo.kasihnama.my.id)"
            osmdroidBasePath = folder
            osmdroidTileCache = File(folder, "tiles")
        }
    }

    // Gaya peta AZENKIVO: tulisan jalan terbaca di layar HP dan warnanya dibuat kalem
    fun pasangGaya(peta: MapView) {
        peta.setTileSource(sumberPeta)
        peta.isTilesScaledToDpi = true
        peta.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        val warna = ColorMatrix().apply { setSaturation(0.45f) }
        peta.overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(warna))
    }

    // Pin bulat: lingkaran berwarna, ikon di tengah, ujung lancip di bawah
    fun buatPin(
        context: Context,
        @DrawableRes ikon: Int,
        @ColorRes warna: Int
    ): Drawable {
        val d = context.resources.displayMetrics.density
        val lebar = (38 * d).toInt()
        val tinggi = (46 * d).toInt()
        val bitmap = createBitmap(lebar, tinggi)
        val canvas = Canvas(bitmap)
        val tengah = lebar / 2f
        val radius = 18 * d

        val catPutih = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(1.5f * d, 0f, 0.5f * d, Color.argb(90, 0, 0, 0))
        }
        val catWarna = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, warna)
        }

        val ujung = Path().apply {
            moveTo(tengah - 7 * d, 33 * d)
            lineTo(tengah + 7 * d, 33 * d)
            lineTo(tengah, 44 * d)
            close()
        }
        canvas.drawPath(ujung, catPutih)
        canvas.drawCircle(tengah, tengah, radius, catPutih)
        canvas.drawCircle(tengah, tengah, radius - 2.5f * d, catWarna)

        ContextCompat.getDrawable(context, ikon)?.mutate()?.apply {
            val setengah = (10 * d).toInt()
            val pusat = tengah.toInt()
            setBounds(pusat - setengah, pusat - setengah, pusat + setengah, pusat + setengah)
            setTint(Color.WHITE)
            draw(canvas)
        }
        return bitmap.toDrawable(context.resources)
    }

    // Titik posisi pengguna: lingkaran biru tua bergaris putih dengan halo
    fun buatTitikUser(context: Context): Drawable {
        val d = context.resources.displayMetrics.density
        val ukuran = (28 * d).toInt()
        val bitmap = createBitmap(ukuran, ukuran)
        val canvas = Canvas(bitmap)
        val c = ukuran / 2f
        val biru = ContextCompat.getColor(context, R.color.accent)
        val cat = Paint(Paint.ANTI_ALIAS_FLAG)

        cat.color = biru
        cat.alpha = 50
        canvas.drawCircle(c, c, 13 * d, cat)
        cat.color = Color.WHITE
        canvas.drawCircle(c, c, 8.5f * d, cat)
        cat.color = biru
        canvas.drawCircle(c, c, 6 * d, cat)
        return bitmap.toDrawable(context.resources)
    }

    // Ikon laporan dipilih dari kata di judulnya
    @DrawableRes
    fun ikonLaporan(judul: String): Int {
        val teks = judul.lowercase(Locale.ROOT)
        return when {
            "banjir" in teks || "genangan" in teks -> R.drawable.ic_banjir
            "bakar" in teks || "api" in teks.split(" ") -> R.drawable.ic_kebakaran
            "gempa" in teks || "retak" in teks || "runtuh" in teks -> R.drawable.ic_gempa
            else -> R.drawable.ic_warning_mark
        }
    }
}
