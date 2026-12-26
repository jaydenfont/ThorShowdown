package com.example.thorshowdown

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Matches the provider's authority in the manifest, `${applicationId}.logs`. */
private const val AUTHORITY_SUFFIX = ".logs"
private const val LOG_MIME_TYPE = "text/plain"

/** Opens Android's share sheet for [log]. The app the player picks may read that one file, and nothing else of ours. */
fun Context.shareLog(log: File) {
    val uri = FileProvider.getUriForFile(this, packageName + AUTHORITY_SUFFIX, log)
    val title = getString(R.string.share_log_sheet_title)
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = LOG_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    startActivity(Intent.createChooser(send, title))
}
