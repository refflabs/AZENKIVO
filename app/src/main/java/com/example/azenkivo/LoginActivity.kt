package com.example.azenkivo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.databinding.ActivityLoginBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }

        binding.btnLogin.setOnClickListener { cobaLogin() }

        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                cobaLogin()
                true
            } else {
                false
            }
        }

        binding.etUsername.doAfterTextChanged { binding.tilUsername.error = null }
        binding.etPassword.doAfterTextChanged { binding.tilPassword.error = null }

        // Tombol Tamu: akses darurat cepat tanpa akun
        binding.btnTamu.setOnClickListener {
            simpanSesiDanMasuk(
                username = getString(R.string.login_guest_name),
                email = "",
                userId = "",
                token = ""
            )
        }

        binding.tvLupaSandi.setOnClickListener {
            tampilkanInfo(R.string.login_forgot, R.string.login_forgot_message)
        }

        // Buka halaman registrasi akun baru
        binding.tvDaftarRelawan.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun cobaLogin() {
        val email = binding.etUsername.text?.toString()?.trim().orEmpty().lowercase()
        val password = binding.etPassword.text?.toString().orEmpty()

        when {
            email.isEmpty() -> {
                tampilkanError(binding.tilUsername, R.string.login_err_username)
                return
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.tilUsername.error = "Masukkan format email yang valid"
                binding.etUsername.requestFocus()
                return
            }
            password.isEmpty() -> {
                tampilkanError(binding.tilPassword, R.string.login_err_password)
                return
            }
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.service.loginUser(
                    mapOf("identity" to email, "password" to password)
                )
                if (res.isSuccessful && res.body() != null) {
                    val auth = res.body()!!
                    val displayName = auth.record.name.ifBlank { email.substringBefore("@") }
                    simpanSesiDanMasuk(
                        username = displayName,
                        email = auth.record.email.ifBlank { email },
                        userId = auth.record.id,
                        token = auth.token
                    )
                } else if (res.code() == 400) {
                    setLoading(false)
                    MaterialAlertDialogBuilder(this@LoginActivity)
                        .setTitle(R.string.login_failed_title)
                        .setMessage(R.string.login_failed_message)
                        .setPositiveButton(R.string.dialog_ok) { dialog, _ ->
                            dialog.dismiss()
                            binding.etPassword.text?.clear()
                            binding.etPassword.requestFocus()
                        }
                        .show()
                } else {
                    setLoading(false)
                    val pesan = if (res.code() >= 500 || res.code() == 429) {
                        getString(R.string.login_server_busy_message)
                    } else {
                        getString(R.string.login_http_error_message, res.code())
                    }
                    MaterialAlertDialogBuilder(this@LoginActivity)
                        .setTitle(R.string.server_busy_title)
                        .setMessage(pesan)
                        .setPositiveButton(R.string.dialog_ok, null)
                        .show()
                }
            } catch (e: Exception) {
                setLoading(false)
                MaterialAlertDialogBuilder(this@LoginActivity)
                    .setTitle("Koneksi Terganggu")
                    .setMessage("Tidak dapat terhubung ke internet. Periksa koneksi Anda atau gunakan Masuk sebagai Tamu.")
                    .setPositiveButton(R.string.dialog_ok, null)
                    .show()
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnTamu.isEnabled = !loading
        binding.tvDaftarRelawan.isEnabled = !loading
        binding.btnLogin.text = if (loading) "Memeriksa..." else getString(R.string.login_submit)
    }

    private fun tampilkanError(kolom: TextInputLayout, @StringRes pesanRes: Int) {
        kolom.error = getString(pesanRes)
        kolom.editText?.requestFocus()
    }

    private fun tampilkanInfo(@StringRes judulRes: Int, @StringRes pesanRes: Int) {
        MaterialAlertDialogBuilder(this)
            .setTitle(judulRes)
            .setMessage(pesanRes)
            .setPositiveButton(R.string.dialog_ok) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun simpanSesiDanMasuk(username: String, email: String, userId: String, token: String) {
        binding.btnLogin.isEnabled = false
        binding.btnTamu.isEnabled = false

        getSharedPreferences("user_pref", MODE_PRIVATE).edit {
            putBoolean("isLogin", true)
            putString("username", username)
            putString("user_email", email)
            putString("user_id", userId)
            putString("auth_token", token)
        }

        Toast.makeText(this, getString(R.string.login_toast_input, username), Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
