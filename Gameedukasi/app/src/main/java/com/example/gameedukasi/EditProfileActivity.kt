package com.example.gameedukasi

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/** Edit Profil Pemain (mockup 16A): ganti avatar, ubah nama, email read-only, ubah password. */
class EditProfileActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var imgFace: ImageView
    private lateinit var btnSave: Button

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) handlePickedImage(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        val user = FirebaseAuth.getInstance().currentUser

        etName = findViewById(R.id.etFullName)
        imgFace = findViewById(R.id.imgEditFace)
        btnSave = findViewById(R.id.btnSaveProfile)

        etName.setText(ProgressManager.displayName())
        findViewById<TextView>(R.id.tvEditEmail).text = user?.email ?: "-"
        AvatarHelper.applyFace(this, imgFace)

        findViewById<ImageButton>(R.id.btnBackEdit).setOnClickListener { cancel() }
        findViewById<Button>(R.id.btnCancelEdit).setOnClickListener { cancel() }

        findViewById<Button>(R.id.btnChangeAvatar).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            AlertDialog.Builder(this)
                .setTitle("Ganti Avatar")
                .setItems(arrayOf("🖼️ Pilih foto dari galeri", "🙂 Pakai avatar bawaan")) { _, which ->
                    if (which == 0) {
                        pickImage.launch("image/*")
                    } else {
                        AvatarHelper.clearCustom(this)
                        AvatarHelper.applyFace(this, imgFace)
                        Toast.makeText(this, "Avatar bawaan dipakai", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Batal", null)
                .showImmersive(this)
        }

        findViewById<View>(R.id.rowChangePassword).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            confirmPasswordReset()
        }

        btnSave.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            saveProfile()
        }
    }

    private fun cancel() {
        SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
        finish()
    }

    private fun handlePickedImage(uri: Uri) {
        try {
            // Baca ukuran dulu agar tidak memakai memori berlebihan
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp: Bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: throw IllegalStateException("gambar tidak terbaca")

            if (AvatarHelper.saveCustom(this, bmp)) {
                AvatarHelper.applyFace(this, imgFace)
                Toast.makeText(this, "Avatar diganti", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Gagal menyimpan avatar", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membuka gambar", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmPasswordReset() {
        val email = FirebaseAuth.getInstance().currentUser?.email
        if (email == null) {
            Toast.makeText(this, "Email tidak ditemukan", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Ubah Password")
            .setMessage("Tautan untuk membuat password baru akan dikirim ke:\n$email")
            .setPositiveButton("Kirim Tautan") { _, _ ->
                FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Tautan ubah password dikirim. Cek email kamu.", Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Gagal mengirim. Periksa koneksi internet.", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Batal", null)
            .showImmersive(this)
    }

    private fun saveProfile() {
        val user = FirebaseAuth.getInstance().currentUser
        val newName = etName.text.toString().trim()
        if (user == null) {
            Toast.makeText(this, "Kamu belum login", Toast.LENGTH_SHORT).show()
            return
        }
        if (newName.length < 2) {
            etName.error = "Nama minimal 2 huruf"
            return
        }

        btnSave.isEnabled = false
        btnSave.text = "Menyimpan..."

        user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(newName).build())
            .addOnSuccessListener {
                // Perbarui nama di database (data pribadi & Leaderboard)
                val db = FirebaseFirestore.getInstance()
                val batch = db.batch()
                batch.set(db.collection("users").document(user.uid), hashMapOf<String, Any>("name" to newName), SetOptions.merge())
                batch.set(db.collection("leaderboard").document(user.uid), hashMapOf<String, Any>("name" to newName), SetOptions.merge())
                batch.commit()
                Toast.makeText(this, "✔ Profil berhasil disimpan", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                btnSave.isEnabled = true
                btnSave.text = "Simpan Perubahan"
                Toast.makeText(this, "Gagal menyimpan. Periksa koneksi internet.", Toast.LENGTH_LONG).show()
            }
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }
}
