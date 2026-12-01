package com.selios.reend.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** Portapapeles del sistema. */
object ReEndClipboard {
    fun copy(context: Context, label: String = "reend", text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
