package com.example.gameedukasi

import android.app.Activity
import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.TextView

/**
 * Pop up pilihan bergaya Detail Misi (biru tua, judul kuning), pengganti AlertDialog yang putih.
 * [onSelect] menerima urutan pilihan yang ditekan, mulai dari 0.
 * [onBack] dijalankan saat tombol back (panah di pop up atau back HP) ditekan, untuk membuka lagi
 * pop up sebelumnya. Tombol Batal/Tutup dan ketukan di luar pop up selalu menutup semuanya.
 */
fun Activity.showNavigationDialog(
    title: String,
    options: Array<String>,
    message: String? = null,
    closeText: String = "Batal",
    onBack: (() -> Unit)? = null,
    onSelect: (Int) -> Unit
) {
    val content = layoutInflater.inflate(R.layout.dialog_navigation, null)
    val dialog = object : Dialog(this) {
        @Deprecated("Deprecated in Java")
        override fun onBackPressed() {
            if (isShowing) {
                dismiss()
                onBack?.invoke()
            }
        }
    }
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setContentView(
        content,
        ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    )
    dialog.setCanceledOnTouchOutside(true)
    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

    content.findViewById<TextView>(R.id.tvNavTitle).text = title
    if (message != null) {
        content.findViewById<TextView>(R.id.tvNavMessage).apply {
            text = message
            visibility = View.VISIBLE
        }
    }

    val container = content.findViewById<ViewGroup>(R.id.navOptionsContainer)
    options.forEachIndexed { index, label ->
        val row = layoutInflater.inflate(R.layout.item_nav_option, container, false) as TextView
        row.text = label
        row.setOnClickListener {
            // Abaikan ketukan kedua agar pemain tidak berpindah area dua kali
            if (dialog.isShowing) {
                dialog.dismiss()
                onSelect(index)
            }
        }
        container.addView(row)
    }

    content.findViewById<View>(R.id.btnNavBack).setOnClickListener {
        @Suppress("DEPRECATION")
        dialog.onBackPressed()
    }
    content.findViewById<TextView>(R.id.btnNavClose).apply {
        text = closeText
        setOnClickListener { dialog.dismiss() }
    }

    dialog.showImmersive(this)
    dialog.fitToScreen(this, 540)
}
