package de.bananiboii.studienplaner.ui.coach

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Datei-Export „Notizen als Markdown“ wie `exportModuleNotes` der Web-App:
 * schreibt `studienplaner-<slug>-notizen.md` und teilt oder speichert die Datei.
 * Die Zwischenablage wird dafür nicht mehr verwendet.
 */
object MarkdownExport {

    /** Schreibt die Datei in den App-Cache und liefert die teilbare FileProvider-Uri. */
    fun writeForShare(context: Context, moduleName: String, markdown: String): Uri? = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, CoachLogic.moduleMarkdownFileName(moduleName))
        file.writeText(markdown, Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()

    /** Öffnet die Android-Teilen-Auswahl mit der `.md`-Datei als Anhang. */
    fun share(context: Context, moduleName: String, markdown: String): Boolean {
        val uri = writeForShare(context, moduleName, markdown) ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, CoachLogic.moduleMarkdownFileName(moduleName))
            clipData = ClipData.newRawUri(CoachLogic.moduleMarkdownFileName(moduleName), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(send, null))
        }.isSuccess
    }

    /** Schreibt den Markdown-Text in eine vom Nutzer gewählte Datei (`ACTION_CREATE_DOCUMENT`). */
    fun writeToUri(context: Context, uri: Uri, markdown: String): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(markdown.toByteArray(Charsets.UTF_8))
        } ?: return false
        true
    }.getOrDefault(false)
}
