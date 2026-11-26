package com.phaseshift.app.data.persistence

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BackupFolderInfo(
    val displayPath: String,
    val isCustomLinkedFolder: Boolean,
    val treeUri: Uri? = null
)

data class RestoredDeckFile(
    val fileName: String,
    val content: String,
    val coverCardName: String? = null,
    val coverCardImageUri: String? = null
)

/**
 * Mirrors saved decks to user-accessible storage so decks survive app uninstalls and
 * debug reinstalls across different development machines:
 *
 * 1. Zero-config default (Android 10 / API 29+): automatically writes each deck to
 *    `Documents/PhaseShift/Decks/` via [MediaStore] (falling back to `Downloads/PhaseShift/Decks/`
 *    if needed) without requiring runtime storage permissions.
 * 2. Optional linked folder (SAF `OpenDocumentTree`): when the user selects a folder (such as
 *    `Documents/PhaseShift/Decks` after a reinstall), persists read/write access so the app can
 *    both restore all deck files from that folder and keep every edit synced in place.
 */
class UserDeckBackupManager(
    private val context: Context,
    private val rootFilesDir: File = context.filesDir
) {
    private val backupConfigFile: File
        get() = File(File(rootFilesDir, "decks").apply { mkdirs() }, "user_backup_tree_uri.txt")

    fun getBackupFolderInfo(): BackupFolderInfo {
        val linkedUri = getLinkedTreeUri()
        if (linkedUri != null) {
            return BackupFolderInfo(
                displayPath = formatTreeUriDisplayPath(linkedUri),
                isCustomLinkedFolder = true,
                treeUri = linkedUri
            )
        }
        return BackupFolderInfo(
            displayPath = DEFAULT_DOCUMENTS_SUBPATH,
            isCustomLinkedFolder = false,
            treeUri = null
        )
    }

    fun getLinkedTreeUri(): Uri? {
        if (!backupConfigFile.exists()) return null
        val raw = runCatching { backupConfigFile.readText(Charsets.UTF_8).trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val hasPermission = context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isReadPermission && perm.isWritePermission
        }
        return if (hasPermission) uri else null
    }

    fun setLinkedTreeUri(treeUri: Uri?): BackupFolderInfo {
        if (treeUri == null) {
            if (backupConfigFile.exists()) {
                backupConfigFile.delete()
            }
            return getBackupFolderInfo()
        }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }.onFailure { err ->
            Log.w(TAG, "Could not persist SAF permission for $treeUri: ${err.message}")
        }
        runCatching {
            backupConfigFile.writeText(treeUri.toString(), Charsets.UTF_8)
        }
        return getBackupFolderInfo()
    }

    suspend fun backupDeck(deck: SavedDeck): Boolean = withContext(Dispatchers.IO) {
        val fileName = buildDeckFileName(deck.name, deck.rawContent)
        val content = prepareBackupContent(deck)
        val mimeType = mimeTypeForFileName(fileName)

        val linkedTree = getLinkedTreeUri()
        if (linkedTree != null) {
            val wroteToTree = writeToDocumentTree(linkedTree, fileName, mimeType, content)
            if (wroteToTree) return@withContext true
        }

        writeToSharedMediaStore(fileName, mimeType, content)
    }

    suspend fun syncAllDecks(decks: List<SavedDeck>): Int = withContext(Dispatchers.IO) {
        var successCount = 0
        for (deck in decks) {
            if (backupDeck(deck)) {
                successCount++
            }
        }
        successCount
    }

    suspend fun renameDeckBackup(oldDeck: SavedDeck, renamedDeck: SavedDeck): Boolean = withContext(Dispatchers.IO) {
        val oldFileName = buildDeckFileName(oldDeck.name, oldDeck.rawContent)
        val newFileName = buildDeckFileName(renamedDeck.name, renamedDeck.rawContent)
        if (!oldFileName.equals(newFileName, ignoreCase = true)) {
            deleteDeckBackupByFileName(oldFileName)
        }
        backupDeck(renamedDeck)
    }

    suspend fun deleteDeckBackup(deck: SavedDeck) = withContext(Dispatchers.IO) {
        val fileName = buildDeckFileName(deck.name, deck.rawContent)
        deleteDeckBackupByFileName(fileName)
    }

    suspend fun readDecksFromTreeUri(treeUri: Uri): List<RestoredDeckFile> = withContext(Dispatchers.IO) {
        val results = mutableListOf<RestoredDeckFile>()
        runCatching {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (!isSupportedDeckFileName(displayName)) continue

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val content = runCatching {
                        resolver.openInputStream(docUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()?.trim()

                    if (!content.isNullOrBlank()) {
                        val (coverName, coverUri) = extractCoverCardMetadata(content)
                        results.add(
                            RestoredDeckFile(
                                fileName = displayName,
                                content = content,
                                coverCardName = coverName,
                                coverCardImageUri = coverUri
                            )
                        )
                    }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed scanning backup folder $treeUri: ${err.message}")
        }
        results
    }

    private fun deleteDeckBackupByFileName(fileName: String) {
        val linkedTree = getLinkedTreeUri()
        if (linkedTree != null) {
            deleteFromDocumentTree(linkedTree, fileName)
        }
        deleteFromSharedMediaStore(fileName)
    }

    private fun writeToDocumentTree(
        treeUri: Uri,
        fileName: String,
        mimeType: String,
        content: String
    ): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val existingUri = findChildDocumentInTree(treeUri, rootDocId, fileName)
            val targetUri = existingUri ?: run {
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
                DocumentsContract.createDocument(resolver, parentUri, mimeType, fileName)
            } ?: return@runCatching false

            resolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        }.onFailure { err ->
            Log.w(TAG, "Failed writing $fileName to SAF folder: ${err.message}")
        }.getOrDefault(false)
    }

    private fun deleteFromDocumentTree(treeUri: Uri, fileName: String) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val existingUri = findChildDocumentInTree(treeUri, rootDocId, fileName) ?: return@runCatching
            DocumentsContract.deleteDocument(context.contentResolver, existingUri)
        }.onFailure { err ->
            Log.w(TAG, "Failed deleting $fileName from SAF folder: ${err.message}")
        }
    }

    private fun findChildDocumentInTree(treeUri: Uri, parentDocId: String, targetName: String): Uri? {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                if (displayName != null && displayName.equals(targetName, ignoreCase = true)) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    if (docId != null) {
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
            }
        }
        return null
    }

    private fun writeToSharedMediaStore(
        fileName: String,
        mimeType: String,
        content: String
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // 1. Primary: Documents/PhaseShift/Decks/
            val docsCollection = MediaStore.Files.getContentUri("external")
            val docsRelPath = "${Environment.DIRECTORY_DOCUMENTS}/$BACKUP_SUBFOLDER/"
            if (upsertMediaStoreFile(docsCollection, docsRelPath, fileName, mimeType, content)) {
                return true
            }
            // 2. Fallback: Downloads/PhaseShift/Decks/
            val downloadsCollection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val downloadsRelPath = "${Environment.DIRECTORY_DOWNLOADS}/$BACKUP_SUBFOLDER/"
            return upsertMediaStoreFile(downloadsCollection, downloadsRelPath, fileName, mimeType, content)
        } else {
            // Pre-Android 10 fallback: app external documents directory
            return runCatching {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: rootFilesDir,
                    BACKUP_SUBFOLDER
                ).apply { mkdirs() }
                File(dir, fileName).writeText(content, Charsets.UTF_8)
                true
            }.getOrDefault(false)
        }
    }

    private fun upsertMediaStoreFile(
        collectionUri: Uri,
        relativePath: String,
        fileName: String,
        mimeType: String,
        content: String
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver

        // Try updating an existing entry owned by this installation first
        val existingUri = queryMediaStoreEntry(collectionUri, relativePath, fileName)
        if (existingUri != null) {
            val updated = runCatching {
                resolver.openOutputStream(existingUri, "wt")?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } != null
            }.getOrDefault(false)
            if (updated) return true
        }

        // Insert a new entry (atomic via IS_PENDING)
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val insertedUri = resolver.insert(collectionUri, values) ?: return@runCatching false
            val writeOk = runCatching {
                resolver.openOutputStream(insertedUri, "wt")?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } != null
            }.getOrDefault(false)

            if (writeOk) {
                val publish = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(insertedUri, publish, null, null)
                true
            } else {
                runCatching { resolver.delete(insertedUri, null, null) }
                false
            }
        }.onFailure { err ->
            Log.w(TAG, "MediaStore backup failed for $relativePath$fileName: ${err.message}")
        }.getOrDefault(false)
    }

    private fun deleteFromSharedMediaStore(fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val targets = listOf(
                MediaStore.Files.getContentUri("external") to "${Environment.DIRECTORY_DOCUMENTS}/$BACKUP_SUBFOLDER/",
                MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$BACKUP_SUBFOLDER/"
            )
            for ((collection, relPath) in targets) {
                val uri = queryMediaStoreEntry(collection, relPath, fileName) ?: continue
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        } else {
            runCatching {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: rootFilesDir,
                    BACKUP_SUBFOLDER
                )
                val target = File(dir, fileName)
                if (target.exists()) target.delete()
            }
        }
    }

    private fun queryMediaStoreEntry(
        collectionUri: Uri,
        relativePath: String,
        fileName: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val projection = arrayOf(MediaStore.MediaColumns._ID)
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            val relNoTrailing = relativePath.trimEnd('/')
            val args = arrayOf(fileName, "$relNoTrailing%")
            context.contentResolver.query(collectionUri, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    ContentUris.withAppendedId(collectionUri, id)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun formatTreeUriDisplayPath(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (!docId.isNullOrBlank()) {
            val clean = docId.substringAfter(':', docId).trim('/')
            if (clean.isNotEmpty()) return clean
        }
        return treeUri.lastPathSegment?.substringAfter(':')?.trim('/')?.ifEmpty { "Linked Folder" }
            ?: "Linked Folder"
    }

    companion object {
        private const val TAG = "UserDeckBackupManager"
        const val BACKUP_SUBFOLDER = "PhaseShift/Decks"
        const val DEFAULT_DOCUMENTS_SUBPATH = "Documents/$BACKUP_SUBFOLDER"

        private val SUPPORTED_EXTENSIONS = setOf("txt", "cod", "dek", "dec", "mwdeck", "json", "csv")

        fun isSupportedDeckFileName(fileName: String): Boolean {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return ext in SUPPORTED_EXTENSIONS
        }

        fun sanitizeDeckFileName(deckName: String): String {
            val cleaned = deckName
                .trim()
                .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
                .replace(Regex("""\s+"""), " ")
                .trim('.', ' ')
                .take(80)
            return cleaned.ifEmpty { "Custom Deck" }
        }

        fun detectExtensionForContent(rawContent: String): String {
            val trimmed = rawContent.trimStart()
            return when {
                trimmed.startsWith("<") && trimmed.contains("<cockatrice_deck", ignoreCase = true) -> "cod"
                trimmed.startsWith("<") && trimmed.contains("<Deck", ignoreCase = true) -> "dek"
                (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                    (trimmed.startsWith("[") && trimmed.endsWith("]")) -> "json"
                else -> "txt"
            }
        }

        fun buildDeckFileName(deckName: String, rawContent: String): String {
            val base = sanitizeDeckFileName(deckName)
            val ext = detectExtensionForContent(rawContent)
            return "$base.$ext"
        }

        fun mimeTypeForFileName(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "cod", "dek", "xml" -> "application/xml"
                "json" -> "application/json"
                "csv" -> "text/csv"
                else -> "text/plain"
            }
        }

        fun prepareBackupContent(deck: SavedDeck): String {
            val ext = detectExtensionForContent(deck.rawContent)
            if (ext != "txt") return deck.rawContent
            return appendOrReplaceCoverMetadata(
                rawContent = deck.rawContent,
                coverCardName = deck.coverCardName,
                coverCardImageUri = deck.coverCardImageUri
            )
        }

        fun appendOrReplaceCoverMetadata(
            rawContent: String,
            coverCardName: String?,
            coverCardImageUri: String?
        ): String {
            val withoutOldCover = rawContent
                .lineSequence()
                .filterNot { it.trim().startsWith("# @COVER:", ignoreCase = true) }
                .joinToString("\n")
                .trimEnd()

            val cleanUri = coverCardImageUri?.trim()?.takeIf { it.isNotEmpty() } ?: return withoutOldCover
            val cleanName = coverCardName?.trim()?.replace("|", "/").orEmpty()
            val safeUri = cleanUri.replace("|", "")
            return "$withoutOldCover\n# @COVER: $cleanName|$safeUri"
        }

        fun extractCoverCardMetadata(rawContent: String): Pair<String?, String?> {
            val coverLine = rawContent
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("# @COVER:", ignoreCase = true) }
                ?: return null to null
            val payload = coverLine.substringAfter(":").trim()
            val parts = payload.split("|")
            val name = parts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() }
            val uri = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
            return name to uri
        }
    }
}
