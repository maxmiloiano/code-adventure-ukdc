package com.example.gameedukasi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.google.firebase.auth.FirebaseAuth
import java.io.File

/**
 * Avatar pemain berbentuk lingkaran. Memakai foto wajah bawaan (R.drawable.player_face),
 * atau foto pilihan pemain (disimpan di penyimpanan aplikasi) bila sudah pernah "Ganti Avatar".
 */
object AvatarHelper {
    private var cachedFace: Bitmap? = null
    private var cachedKey: String? = null

    private fun customFile(ctx: Context): File? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        return File(ctx.filesDir, "avatar_$uid.png")
    }

    private fun faceBitmap(ctx: Context): Bitmap? {
        val f = customFile(ctx)
        val key = if (f != null && f.exists()) "${f.path}:${f.lastModified()}" else "default"
        if (key == cachedKey) cachedFace?.let { return it }

        val bmp = if (f != null && f.exists()) {
            BitmapFactory.decodeFile(f.path)
        } else null
        val result = bmp ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.player_face)
        cachedFace = result
        cachedKey = if (bmp != null) key else "default"
        return result
    }

    /** Simpan foto pilihan pemain (dipotong persegi dari tengah, 256 px). */
    fun saveCustom(ctx: Context, source: Bitmap): Boolean {
        val f = customFile(ctx) ?: return false
        return try {
            val side = minOf(source.width, source.height)
            val sq = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(sq, 256, 256, true)
            f.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            cachedKey = null
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Kembali ke avatar bawaan. */
    fun clearCustom(ctx: Context) {
        customFile(ctx)?.delete()
        cachedKey = null
    }

    fun applyFace(ctx: Context, view: ImageView) {
        val bmp = faceBitmap(ctx)
        if (bmp == null) {
            view.setImageResource(R.drawable.player_face)
            return
        }
        val round = RoundedBitmapDrawableFactory.create(ctx.resources, bmp)
        round.isCircular = true
        view.setImageDrawable(round)
    }
}
