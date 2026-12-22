package com.example.azenkivo.unit

import android.content.ContextWrapper
import android.content.SharedPreferences

/**
 * SharedPreferences tiruan di memori, supaya logika yang membaca "user_pref"
 * bisa diuji di JVM tanpa HP atau emulator.
 */
class PenyimpananTiruan : SharedPreferences {

    val isi = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = isi.toMutableMap()

    override fun getString(key: String?, defValue: String?): String? =
        if (isi.containsKey(key)) isi[key] as String? else defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        if (isi.containsKey(key)) isi[key] as MutableSet<String>? else defValues

    override fun getInt(key: String?, defValue: Int): Int = (isi[key] as Int?) ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = (isi[key] as Long?) ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = (isi[key] as Float?) ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (isi[key] as Boolean?) ?: defValue

    override fun contains(key: String?): Boolean = isi.containsKey(key)

    override fun edit(): SharedPreferences.Editor = Pengubah()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    private inner class Pengubah : SharedPreferences.Editor {
        private val perubahan = mutableMapOf<String, Any?>()
        private val dihapus = mutableSetOf<String>()
        private var kosongkan = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor {
            perubahan[key] = value
            return this
        }
        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor {
            perubahan[key] = values
            return this
        }
        override fun putInt(key: String, value: Int): SharedPreferences.Editor {
            perubahan[key] = value
            return this
        }
        override fun putLong(key: String, value: Long): SharedPreferences.Editor {
            perubahan[key] = value
            return this
        }
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor {
            perubahan[key] = value
            return this
        }
        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor {
            perubahan[key] = value
            return this
        }
        override fun remove(key: String): SharedPreferences.Editor {
            dihapus.add(key)
            return this
        }
        override fun clear(): SharedPreferences.Editor {
            kosongkan = true
            return this
        }

        override fun commit(): Boolean {
            if (kosongkan) isi.clear()
            dihapus.forEach { isi.remove(it) }
            isi.putAll(perubahan)
            return true
        }

        override fun apply() {
            commit()
        }
    }
}

/** Context tiruan: hanya getSharedPreferences yang dipakai RetrofitClient. */
class ContextTiruan(val penyimpanan: PenyimpananTiruan = PenyimpananTiruan()) : ContextWrapper(null) {
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = penyimpanan
}
