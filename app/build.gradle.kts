plugins {
    alias(libs.plugins.android.application)
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.example.azenkivo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.azenkivo"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation("androidx.cardview:cardview:1.0.0")
    // Untuk lifecycleScope + delay() di SplashActivity (Modul P6 Tahap 3)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // Glide: memuat gambar dari URL ke ImageView (Modul P7 langkah 4.1)
    implementation(libs.glide)
    // Modul P9: GridLayout, ViewPager2 (Tutorial Screen), DotsIndicator
    implementation("androidx.gridlayout:gridlayout:1.0.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("com.tbuonomo:dotsindicator:5.1.0")
    // Modul P10: TabLayout (Material Components) & RecyclerView
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // Modul P12: Room Database & KSP (Room 2.7.2 kompatibel dengan Kotlin 2.2.10 & KSP2)
    val roomVersion = "2.7.2"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
    // Modul P13: Retrofit + Gson Converter (REST API Self-Hosted BaaS VPS PocketBase)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    // Modul P14 / Nilai Tambah UAS: Live Tracking Map (OpenStreetMap - tanpa API Key)
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
