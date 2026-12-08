package com.railtrace.mailimporter.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File

object ExportFileManager {
    fun copy(context: Context, part: XmlExportPart) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(part.fileName, part.content))
    }

    fun writeSingle(context: Context, uri: Uri, part: XmlExportPart) {
        context.contentResolver.openOutputStream(uri, "w")?.use {
            it.write(part.content.toByteArray(Charsets.UTF_8))
        } ?: error("无法写入目标文件")
    }

    fun writeToTree(context: Context, treeUri: Uri, parts: List<XmlExportPart>) {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: error("无法打开目标文件夹")
        parts.forEach { part ->
            tree.findFile(part.fileName)?.delete()
            val file = tree.createFile("application/xml", part.fileName)
                ?: error("无法创建 ${part.fileName}")
            context.contentResolver.openOutputStream(file.uri, "w")?.use {
                it.write(part.content.toByteArray(Charsets.UTF_8))
            } ?: error("无法写入 ${part.fileName}")
        }
    }

    fun share(context: Context, parts: List<XmlExportPart>) {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val uris = ArrayList<Uri>()
        parts.forEach { part ->
            val file = File(directory, part.fileName).apply {
                writeText(part.content, Charsets.UTF_8)
            }
            uris += FileProvider.getUriForFile(
                context,
                "${context.packageName}.files",
                file,
            )
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "application/xml"
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "application/xml"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }.apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享火车旅行足迹 XML"))
    }
}

