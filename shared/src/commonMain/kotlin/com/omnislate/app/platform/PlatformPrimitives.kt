package com.omnislate.app.platform

import kotlinx.coroutines.CoroutineDispatcher

expect fun currentEpochMillis(): Long

expect fun randomUuidString(): String

expect val ioDispatcher: CoroutineDispatcher

expect fun gzipCompress(data: ByteArray): ByteArray

expect fun gzipDecompress(data: ByteArray): ByteArray

expect class PlatformLock() {
    fun <T> withLock(block: () -> T): T
}

expect class PlatformFileStorage(rootPath: String) {
    fun readText(relativePath: String): String?
    fun writeText(relativePath: String, content: String)
    fun delete(relativePath: String)
    fun listFileNames(relativeDir: String): List<String>
}

expect fun createTempStorageRoot(prefix: String): String
