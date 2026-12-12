package com.example.gameedukasi

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        val tilName = findViewById<TextInputLayout>(R.id.tilRegName)
        val tilEmail = findViewById<TextInputLayout>(R.id.tilRegEmail)
        val tilPass = findViewById<TextInputLayout>(R.id.tilRegPassword)
        val tilConfirm = findViewById<TextInputLayout>(R.id.tilRegConfirm)
        val etName = findViewById<TextInputEditText>(R.id.etRegName)
        val etEmail = findViewById<TextInputEditText>(R.id.etRegEmail)
        val etPass = findViewById<TextInputEditText>(R.id.etRegPassword)
        val etConfirm = findViewById<TextInputEditText>(R.id.etRegConfirm)
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        btnRegister.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            listOf(tilName, tilEmail, tilPass, tilConfirm).forEach { it.error = null }

            val name = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val pass = etPass.text.toString()
            val confirm = etConfirm.text.toString()

            var valid = true
            if (name.length < 3) { tilName.error = "Nama lengkap minimal 3 karakter"; valid = false }
            if (!AuthManager.isValidUkdcEmail(email)) {
                tilEmail.error = "Gunakan email UKDC (${AuthManager.EMAIL_DOMAIN_STUDENT} atau ${AuthManager.EMAIL_DOMAIN})"
                valid = false
            }
            if (pass.length < 8) { tilPass.error = "Password minimal 8 karakter"; valid = false }
            if (confirm != pass) { tilConfirm.error = "Konfirmasi password tidak sama"; valid = false }
            if (!valid) return@setOnClickListener

            btnRegister.isEnabled = false
            btnRegister.text = "Membuat akun..."

            AuthManager.register(name, email, pass) { error ->
                btnRegister.isEnabled = true
                btnRegister.text = "Registrasi"
                if (error == null) {
                    startActivity(Intent(this, VerifyEmailActivity::class.java).putExtra("EMAIL", email))
                    finish()
                } else {
                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                }
            }
        }

        findViewById<TextView>(R.id.tvGoLogin).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }
    }
}