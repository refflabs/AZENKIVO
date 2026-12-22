package com.example.azenkivo

import android.app.Application
import com.example.azenkivo.data.api.RetrofitClient

class AzenkivoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RetrofitClient.init(this)
    }
}
