package com.example.gameedukasi

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class VerifyEmailActivity : AppCompatActivity() {

    private var email: String = ""
    private lateinit var tvTitle: TextView
    private lateinit var tvDesc: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnOpenEmail: Button
    private lateinit var btnCheck: Button
    private lateinit var btnResend: Button
    private lateinit var btnLoginNow: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_verify_email)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        email = intent.getStringExtra("EMAIL") ?: AuthManager.currentEmail() ?: ""

        tvTitle = findViewById(R.id.tvVerifyTitle)
        tvDesc = findViewById(R.id.tvVerifyDesc)
        tvStatus = findViewById(R.id.tvVerifyStatus)
        btnOpenEmail = findViewById(R.id.btnOpenEmail)
        btnCheck = findViewById(R.id.btnCheckVerify)
        btnResend = findViewById(R.id.btnResendEmail)
        btnLoginNow = findViewById(R.id.btnLoginNow)

        btnOpenEmail.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            try {
                startActivity(
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "Aplikasi email tidak ditemukan", Toast.LENGTH_SHORT).show()
            }
        }

        btnCheck.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            btnCheck.isEnabled = false
            AuthManager.checkVerified { verified ->
                btnCheck.isEnabled = true
                if (verified) {
                    SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                    renderState(true)
                } else {
                    Toast.makeText(this, "Email belum diverifikasi. Cek inbox/spam kamu.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnResend.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            btnResend.isEnabled = false
            AuthManager.resendVerification { error ->
                btnResend.isEnabled = true
                Toast.makeText(this, error ?: "Email verifikasi dikirim ulang.", Toast.LENGTH_LONG).show()
            }
        }

        btnLoginNow.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            // Keluarkan sesi dulu supaya pemain login manual dengan email & password
            AuthManager.logout()
            startActivity(
                Intent(this, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            finish()
        }

        renderState(false)
    }

    override fun onResume() {
        super.onResume()
        // Cek otomatis saat kembali dari aplikasi email
        AuthManager.checkVerified { verified -> if (verified) renderState(true) }
    }

    private fun renderState(verified: Boolean) {
        if (verified) {
            tvTitle.text = "✅ Verifikasi Email"
            tvDesc.text = "Akun kamu berhasil diverifikasi!\nKamu sekarang dapat login dan mulai bermain."
            tvStatus.text = "Status Akun: ✔ Berhasil Diverifikasi"
            tvStatus.setTextColor(Color.parseColor("#166534"))
            tvStatus.setBackgroundColor(Color.parseColor("#DCFCE7"))
            btnOpenEmail.visibility = View.GONE
            btnCheck.visibility = View.GONE
            btnResend.visibility = View.GONE
            btnLoginNow.visibility = View.VISIBLE
        } else {
            tvTitle.text = "✉️ Verifikasi Email"
            tvDesc.text = "Tautan verifikasi telah dikirim ke\n$email\nSilakan cek inbox/spam dan klik tautan untuk mengaktifkan akun."
            tvStatus.text = "Status Akun: ⏳ Belum Diverifikasi"
            tvStatus.setTextColor(Color.parseColor("#B45309"))
            tvStatus.setBackgroundColor(Color.parseColor("#FEF3C7"))
            btnOpenEmail.visibility = View.VISIBLE
            btnCheck.visibility = View.VISIBLE
            btnResend.visibility = View.VISIBLE
            btnLoginNow.visibility = View.GONE
        }
    }
}