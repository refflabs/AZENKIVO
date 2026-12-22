package com.example.azenkivo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.databinding.ActivityRegisterBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }

        binding.etNama.doAfterTextChanged { binding.tilNama.error = null }
        binding.etEmail.doAfterTextChanged { binding.tilEmail.error = null }
        binding.etPassword.doAfterTextChanged { binding.tilPassword.error = null }
        binding.etConfirmPassword.doAfterTextChanged { binding.tilConfirmPassword.error = null }

        binding.btnRegister.setOnClickListener { cobaDaftar() }
        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                cobaDaftar()
                true
            } else {
                false
            }
        }
        binding.tvKeLogin.setOnClickListener { finish() }
    }

    private fun cobaDaftar() {
        val nama = binding.etNama.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim().orEmpty().lowercase()
        val password = binding.etPassword.text?.toString().orEmpty()
        val confirm = binding.etConfirmPassword.text?.toString().orEmpty()

        when {
            nama.length < 2 -> {
                binding.tilNama.error = "Nama lengkap minimal 2 karakter"
                binding.etNama.requestFocus()
                return
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.tilEmail.error = "Masukkan format email yang valid"
                binding.etEmail.requestFocus()
                return
            }
            password.length < 8 -> {
                binding.tilPassword.error = "Kata sandi minimal 8 karakter"
                binding.etPassword.requestFocus()
                return
            }
            password != confirm -> {
                binding.tilConfirmPassword.error = "Konfirmasi kata sandi tidak cocok"
                binding.etConfirmPassword.requestFocus()
                return
            }
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val api = RetrofitClient.service
                val payload = mapOf<String, Any>(
                    "name" to nama,
                    "email" to email,
                    "password" to password,
                    "passwordConfirm" to confirm,
                    "emailVisibility" to true
                )
                val regRes = api.registerUser(payload)
                if (!regRes.isSuccessful) {
                    setLoading(false)
                    if (regRes.code() >= 500 || regRes.code() == 429) {
                        MaterialAlertDialogBuilder(this@RegisterActivity)
                            .setTitle(R.string.server_busy_title)
                            .setMessage(R.string.register_server_busy_message)
                            .setPositiveButton(R.string.dialog_ok, null)
                            .show()
                        return@launch
                    }
                    val errText = runCatching { regRes.errorBody()?.string().orEmpty() }.getOrDefault("")
                    val pesan = if (errText.contains("unique", ignoreCase = true) || errText.contains("email", ignoreCase = true)) {
                        "Email tersebut sudah terdaftar. Silakan masuk atau gunakan email lain."
                    } else {
                        "Pendaftaran tidak dapat diproses. Periksa kembali data yang diisi."
                    }
                    MaterialAlertDialogBuilder(this@RegisterActivity)
                        .setTitle("Pendaftaran Gagal")
                        .setMessage(pesan)
                        .setPositiveButton(R.string.dialog_ok, null)
                        .show()
                    return@launch
                }

                // Auto-login setelah pendaftaran berhasil; jika gagal, arahkan ke halaman Login
                val loginRes = runCatching {
                    api.loginUser(mapOf("identity" to email, "password" to password))
                }.getOrNull()
                val authBody = loginRes?.body()
                if (loginRes == null || !loginRes.isSuccessful || authBody == null || authBody.token.isBlank()) {
                    setLoading(false)
                    MaterialAlertDialogBuilder(this@RegisterActivity)
                        .setTitle(R.string.register_need_login_title)
                        .setMessage(R.string.register_need_login_message)
                        .setPositiveButton(R.string.dialog_ok) { dialog, _ ->
                            dialog.dismiss()
                            finish()
                        }
                        .setCancelable(false)
                        .show()
                    return@launch
                }

                getSharedPreferences("user_pref", MODE_PRIVATE).edit {
                    putBoolean("isLogin", true)
                    putString("username", nama)
                    putString("user_email", email)
                    putString("user_id", authBody.record.id)
                    putString("auth_token", authBody.token)
                }

                Toast.makeText(this@RegisterActivity, "Pendaftaran berhasil! Selamat datang, $nama", Toast.LENGTH_SHORT).show()
                val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            } catch (e: Exception) {
                setLoading(false)
                MaterialAlertDialogBuilder(this@RegisterActivity)
                    .setTitle("Koneksi Terganggu")
                    .setMessage("Tidak dapat terhubung ke internet. Periksa koneksi Anda lalu coba lagi.")
                    .setPositiveButton(R.string.dialog_ok, null)
                    .show()
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnRegister.isEnabled = !loading
        binding.tvKeLogin.isEnabled = !loading
        binding.btnRegister.text = if (loading) "Mendaftarkan..." else "Daftar Akun"
    }
}
