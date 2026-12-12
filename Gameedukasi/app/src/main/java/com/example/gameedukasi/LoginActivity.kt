package com.example.gameedukasi

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setiap game dibuka, pemain wajib login ulang.
        // savedInstanceState == null berarti ini peluncuran baru (bukan sekadar layar berputar/diatur ulang).
        if (savedInstanceState == null) {
            AuthManager.logout()
        }

        setContentView(R.layout.activity_login)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        val tilEmail = findViewById<TextInputLayout>(R.id.tilLoginEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilLoginPassword)
        val etEmail = findViewById<TextInputEditText>(R.id.etLoginEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etLoginPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)

        btnLogin.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            tilEmail.error = null
            tilPassword.error = null

            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            if (email.isEmpty()) { tilEmail.error = "Email wajib diisi"; return@setOnClickListener }
            if (!AuthManager.isValidUkdcEmail(email)) {
                tilEmail.error = "Gunakan email UKDC (${AuthManager.EMAIL_DOMAIN_STUDENT} atau ${AuthManager.EMAIL_DOMAIN})"
                return@setOnClickListener
            }
            if (password.isEmpty()) { tilPassword.error = "Password wajib diisi"; return@setOnClickListener }

            btnLogin.isEnabled = false
            btnLogin.text = "Memproses..."

            AuthManager.login(email, password) { status, error ->
                btnLogin.isEnabled = true
                btnLogin.text = "Login"
                when (status) {
                    AuthManager.LoginStatus.SUCCESS -> {
                        btnLogin.isEnabled = false
                        btnLogin.text = "Memuat progres..."
                        ProgressManager.syncDown(this) { goToMainMenu() }
                    }
                    AuthManager.LoginStatus.NOT_VERIFIED -> {
                        Toast.makeText(this, "Akun belum diverifikasi.", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, VerifyEmailActivity::class.java).putExtra("EMAIL", email))
                    }
                    AuthManager.LoginStatus.ERROR -> tilPassword.error = error
                }
            }
        }

        findViewById<TextView>(R.id.tvForgotPassword).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            showForgotPasswordDialog()
        }

        findViewById<TextView>(R.id.tvGoRegister).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun showForgotPasswordDialog() {
        val input = EditText(this).apply {
            hint = "Email UKDC"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Lupa Password")
            .setMessage("Masukkan email UKDC kamu untuk menerima tautan reset password.")
            .setView(input)
            .setPositiveButton("Kirim") { _, _ ->
                val email = input.text.toString().trim()
                if (!AuthManager.isValidUkdcEmail(email)) {
                    Toast.makeText(this, "Email UKDC tidak valid", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                AuthManager.sendPasswordReset(email) { error ->
                    val msg = error ?: "Jika email terdaftar, tautan reset password telah dikirim."
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun goToMainMenu() {
        startActivity(Intent(this, MainMenuActivity::class.java))
        finish()
    }
}