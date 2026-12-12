package com.example.gameedukasi

import android.util.Patterns
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object AuthManager {
    const val EMAIL_DOMAIN = "@ukdc.ac.id"                  // dosen & staf
    const val EMAIL_DOMAIN_STUDENT = "@student.ukdc.ac.id"  // mahasiswa

    enum class LoginStatus { SUCCESS, NOT_VERIFIED, ERROR }

    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    fun isValidUkdcEmail(email: String): Boolean {
        val e = email.trim().lowercase()
        return Patterns.EMAIL_ADDRESS.matcher(e).matches() &&
                (e.endsWith(EMAIL_DOMAIN_STUDENT) || e.endsWith(EMAIL_DOMAIN))
    }

    fun isLoggedIn(): Boolean {
        val u = auth.currentUser
        return u != null && u.isEmailVerified
    }

    fun currentEmail(): String? = auth.currentUser?.email
    fun currentName(): String = auth.currentUser?.displayName ?: ""

    /** onResult(null) = sukses, selain itu pesan error */
    fun register(name: String, email: String, password: String, onResult: (String?) -> Unit) {
        val e = email.trim().lowercase()
        auth.createUserWithEmailAndPassword(e, password)
            .addOnSuccessListener { result ->
                val user = result.user ?: return@addOnSuccessListener onResult("Gagal membuat akun.")

                // Simpan profil di database (Firestore)
                db.collection("users").document(user.uid).set(
                    mapOf(
                        "name" to name.trim(),
                        "email" to e,
                        "totalPoints" to 0,
                        "unlockedLevel" to 1,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val profile = UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
                user.updateProfile(profile).addOnCompleteListener {
                    user.sendEmailVerification().addOnCompleteListener { t ->
                        if (t.isSuccessful) onResult(null)
                        else onResult("Akun dibuat, tetapi email verifikasi gagal dikirim. Gunakan tombol Kirim Ulang.")
                    }
                }
            }
            .addOnFailureListener { onResult(mapError(it)) }
    }

    fun login(email: String, password: String, onResult: (LoginStatus, String?) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim().lowercase(), password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    onResult(LoginStatus.ERROR, "Login gagal."); return@addOnSuccessListener
                }
                if (user.isEmailVerified) {
                    ensureUserDoc()
                    onResult(LoginStatus.SUCCESS, null)
                } else {
                    onResult(LoginStatus.NOT_VERIFIED, null)
                }
            }
            .addOnFailureListener { onResult(LoginStatus.ERROR, mapError(it)) }
    }

    /** Muat ulang status dari server, lalu cek apakah email sudah diverifikasi */
    fun checkVerified(onResult: (Boolean) -> Unit) {
        val user = auth.currentUser ?: return onResult(false)
        user.reload().addOnCompleteListener {
            val verified = auth.currentUser?.isEmailVerified == true
            if (verified) ensureUserDoc()
            onResult(verified)
        }
    }

    fun resendVerification(onResult: (String?) -> Unit) {
        val user = auth.currentUser ?: return onResult("Sesi berakhir, silakan login ulang.")
        user.sendEmailVerification()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(mapError(it)) }
    }

    fun sendPasswordReset(email: String, onResult: (String?) -> Unit) {
        auth.sendPasswordResetEmail(email.trim().lowercase())
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(mapError(it)) }
    }

    fun logout() = auth.signOut()

    // Pastikan dokumen profil ada (jaga-jaga jika penulisan saat registrasi gagal)
    private fun ensureUserDoc() {
        val user = auth.currentUser ?: return
        val ref = db.collection("users").document(user.uid)
        ref.get().addOnSuccessListener { snap ->
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "name" to (user.displayName ?: ""),
                        "email" to (user.email ?: ""),
                        "totalPoints" to 0,
                        "unlockedLevel" to 1,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    private fun mapError(e: Exception?): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Password terlalu lemah."
        is FirebaseAuthUserCollisionException -> "Email sudah terdaftar. Silakan login."
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> "Email atau password salah."
        is FirebaseNetworkException -> "Tidak ada koneksi internet."
        is FirebaseTooManyRequestsException -> "Terlalu banyak percobaan. Coba lagi beberapa menit lagi."
        else -> "Terjadi kesalahan: ${e?.localizedMessage ?: "tidak diketahui"}"
    }
}