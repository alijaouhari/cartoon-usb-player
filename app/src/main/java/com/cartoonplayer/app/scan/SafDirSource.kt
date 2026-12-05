package com.cartoonplayer.app.scan

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/** Reads a folder tree picked with the Storage Access Framework (internal, SD card or USB). */
class SafDirSource(private val context: Context, private val treeUri: Uri) : DirSource {

    val rootId: String = DocumentsContract.getTreeDocumentId(treeUri)

    override fun list(dirId: String): List<DirEntry> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val cursor = context.contentResolver.query(children, projection, null, null, null)
            ?: throw java.io.IOException("Storage not available")
        cursor.use { c ->
            val out = ArrayList<DirEntry>(c.count)
            while (c.moveToNext()) {
                val mime = c.getString(2)
                out += DirEntry(
                    id = c.getString(0),
                    name = c.getString(1) ?: continue,
                    isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                    size = if (c.isNull(3)) 0 else c.getLong(3),
                    modified = if (c.isNull(4)) 0 else c.getLong(4),
                )
            }
            return out
        }
    }

    override fun uriOf(id: String): String =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString()
}
