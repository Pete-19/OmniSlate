package com.omnislate.app.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

actual fun currentEpochMillis(): Long = System.currentTimeMillis()

actual fun randomUuidString(): String = UUID.randomUUID().toString()

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual fun gzipCompress(data: ByteArray): ByteArray {
    return ByteArrayOutputStream().use { byteOut ->
        GZIPOutputStream(byteOut).use { gzip ->
            gzip.write(data)
        }
        byteOut.toByteArray()
    }
}

actual fun gzipDecompress(data: ByteArray): ByteArray {
    return ByteArrayInputStream(data).use { byteIn ->
        GZIPInputStream(byteIn).use { gzip ->
            gzip.readBytes()
        }
    }
}

actual class PlatformLock actual constructor() {
    actual fun <T> withLock(block: () -> T): T = synchronized(this, block)
}

actual class PlatformFileStorage actual constructor(rootPath: String) {
    private val rootDir = File(rootPath).apply { mkdirs() }

    actual fun readText(relativePath: String): String? {
        val file = File(rootDir, relativePath)
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    actual fun writeText(relativePath: String, content: String) {
        val file = File(rootDir, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
    }

    actual fun delete(relativePath: String) {
        val file = File(rootDir, relativePath)
        if (file.exists()) {
            file.delete()
        }
    }

    actual fun listFileNames(relativeDir: String): List<String> {
        val dir = File(rootDir, relativeDir)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.isFile }?.map { it.name }.orEmpty()
    }
}

actual fun createTempStorageRoot(prefix: String): String {
    return Files.createTempDirectory(prefix).toFile().absolutePath
}
