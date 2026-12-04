package io.github.danielyatacoblas.volumetra.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Shares exports through the system share sheet (FileProvider; no network permission). */
object Exports {
    /** Writes [content] as CSV into [dir] and shares it. */
    fun share(context: Context, dir: File, fileName: String, content: String) {
        shareFile(context, File(dir, fileName).apply { writeText(content) }, "text/csv")
    }

    /** Shares an existing [file] under the cache `exports/` folder (see res/xml/file_paths.xml). */
    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
