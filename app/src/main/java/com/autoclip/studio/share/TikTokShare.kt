package com.autoclip.studio.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object TikTokShare {

    private const val TIKTOK_MAIN = "com.zhiliaoapp.musically"
    private const val TIKTOK_ALT = "com.ss.android.ugc.trill"

    fun isTikTokInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return listOf(TIKTOK_MAIN, TIKTOK_ALT).any { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    /** Opens TikTok's import flow with [file]. Copies [caption] to the clipboard so the user
     *  can paste it in the TikTok editor. Falls back to the chooser if TikTok is absent. */
    fun shareToTikTok(context: Context, file: File, caption: String?) {
        if (!file.exists()) {
            Toast.makeText(context, "Clip file is missing. Re-export it.", Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        if (!caption.isNullOrBlank()) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("AutoClip caption", caption))
            }
        }

        val base = Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!caption.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val installed = listOf(TIKTOK_MAIN, TIKTOK_ALT)
            .firstOrNull { pkg -> runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess }

        val intent = if (installed != null) {
            Intent(base).apply { setPackage(installed) }
        } else {
            Intent.createChooser(base, "Share clip to…")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching { context.startActivity(intent) }
            .onFailure {
                val chooser = Intent.createChooser(base, "Share clip to…")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
                if (!caption.isNullOrBlank()) {
                    Toast.makeText(context, "Caption copied — paste it in TikTok.", Toast.LENGTH_SHORT).show()
                }
            }
        if (!caption.isNullOrBlank()) {
            Toast.makeText(context, "Caption copied to clipboard.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(context: Context, file: File) = shareToTikTok(context, file, null)
}
