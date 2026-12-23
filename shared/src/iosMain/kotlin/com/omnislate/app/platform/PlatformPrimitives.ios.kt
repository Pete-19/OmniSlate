@file:OptIn(ExperimentalForeignApi::class)

package com.omnislate.app.platform

import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_DEFAULT_COMPRESSION
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.deflate
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2_
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

actual fun currentEpochMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun randomUuidString(): String = NSUUID().UUIDString.lowercase()

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual fun gzipCompress(data: ByteArray): ByteArray = memScoped {
    val stream = alloc<z_stream>()
    val initResult = deflateInit2_(
        strm = stream.ptr,
        level = Z_DEFAULT_COMPRESSION,
        method = Z_DEFLATED,
        windowBits = 15 + 16,
        memLevel = 8,
        strategy = Z_DEFAULT_STRATEGY,
        version = ZLIB_VERSION,
        stream_size = sizeOf<z_stream>().toInt()
    )
    check(initResult == Z_OK) { "zlib deflateInit2_ failed with code $initResult" }

    val chunk = ByteArray(16 * 1024)
    val output = ArrayList<ByteArray>()
    var totalOut = 0

    try {
        fun drain(pinnedOut: kotlinx.cinterop.Pinned<ByteArray>): Int {
            stream.next_out = pinnedOut.addressOf(0).reinterpret()
            stream.avail_out = chunk.size.toUInt()
            val status = deflate(stream.ptr, Z_FINISH)
            val produced = chunk.size - stream.avail_out.toInt()
            if (produced > 0) {
                output.add(chunk.copyOf(produced))
                totalOut += produced
            }
            return status
        }

        chunk.usePinned { pinnedOut ->
            if (data.isEmpty()) {
                stream.next_in = null
                stream.avail_in = 0u
                var status: Int
                do {
                    status = drain(pinnedOut)
                    check(status == Z_OK || status == Z_STREAM_END) { "zlib deflate failed with code $status" }
                } while (status != Z_STREAM_END)
            } else {
                data.usePinned { pinnedIn ->
                    stream.next_in = pinnedIn.addressOf(0).reinterpret()
                    stream.avail_in = data.size.toUInt()
                    var status: Int
                    do {
                        status = drain(pinnedOut)
                        check(status == Z_OK || status == Z_STREAM_END) { "zlib deflate failed with code $status" }
                    } while (status != Z_STREAM_END)
                }
            }
        }
    } finally {
        deflateEnd(stream.ptr)
    }

    val result = ByteArray(totalOut)
    var pos = 0
    for (part in output) {
        part.copyInto(result, destinationOffset = pos)
        pos += part.size
    }
    result
}

actual fun gzipDecompress(data: ByteArray): ByteArray = memScoped {
    require(data.isNotEmpty()) { "Cannot decompress empty GZIP payload" }
    val stream = alloc<z_stream>()
    val initResult = inflateInit2_(
        strm = stream.ptr,
        windowBits = 15 + 32,
        version = ZLIB_VERSION,
        stream_size = sizeOf<z_stream>().toInt()
    )
    check(initResult == Z_OK) { "zlib inflateInit2_ failed with code $initResult" }

    val chunk = ByteArray(16 * 1024)
    val output = ArrayList<ByteArray>()
    var totalOut = 0

    try {
        data.usePinned { pinnedIn ->
            chunk.usePinned { pinnedOut ->
                stream.next_in = pinnedIn.addressOf(0).reinterpret()
                stream.avail_in = data.size.toUInt()
                var status: Int
                do {
                    stream.next_out = pinnedOut.addressOf(0).reinterpret()
                    stream.avail_out = chunk.size.toUInt()
                    status = inflate(stream.ptr, Z_NO_FLUSH)
                    val produced = chunk.size - stream.avail_out.toInt()
                    if (produced > 0) {
                        output.add(chunk.copyOf(produced))
                        totalOut += produced
                    }
                    check(status == Z_OK || status == Z_STREAM_END) {
                        "zlib inflate failed with code $status"
                    }
                } while (status != Z_STREAM_END && (stream.avail_in > 0u || produced > 0))
            }
        }
    } finally {
        inflateEnd(stream.ptr)
    }

    val result = ByteArray(totalOut)
    var pos = 0
    for (part in output) {
        part.copyInto(result, destinationOffset = pos)
        pos += part.size
    }
    result
}

actual class PlatformLock actual constructor() {
    private val lock = NSRecursiveLock()

    actual fun <T> withLock(block: () -> T): T {
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }
}

actual class PlatformFileStorage actual constructor(rootPath: String) {
    private val normalizedRoot = rootPath.trimEnd('/')
    private val fileManager = NSFileManager.defaultManager

    init {
        fileManager.createDirectoryAtPath(
            path = normalizedRoot,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
    }

    private fun fullPath(relativePath: String): String {
        val clean = relativePath.trimStart('/')
        return if (clean.isEmpty()) normalizedRoot else "$normalizedRoot/$clean"
    }

    actual fun readText(relativePath: String): String? {
        val path = fullPath(relativePath)
        if (!fileManager.fileExistsAtPath(path)) return null
        return NSString.stringWithContentsOfFile(
            path = path,
            encoding = NSUTF8StringEncoding,
            error = null
        )
    }

    actual fun writeText(relativePath: String, content: String) {
        val path = fullPath(relativePath)
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty()) {
            fileManager.createDirectoryAtPath(
                path = parent,
                withIntermediateDirectories = true,
                attributes = null,
                error = null
            )
        }
        @Suppress("CAST_NEVER_SUCCEEDS")
        (content as NSString).writeToFile(
            path = path,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null
        )
    }

    actual fun delete(relativePath: String) {
        val path = fullPath(relativePath)
        if (fileManager.fileExistsAtPath(path)) {
            fileManager.removeItemAtPath(path, error = null)
        }
    }

    actual fun listFileNames(relativeDir: String): List<String> {
        val dirPath = fullPath(relativeDir)
        val entries = fileManager.contentsOfDirectoryAtPath(dirPath, error = null) ?: return emptyList()
        return entries.mapNotNull { entry ->
            val name = entry as? String ?: return@mapNotNull null
            val childPath = "$dirPath/$name"
            val isFile = memScoped {
                val isDir = alloc<BooleanVar>()
                fileManager.fileExistsAtPath(childPath, isDirectory = isDir.ptr) && !isDir.value
            }
            if (isFile) name else null
        }
    }
}

actual fun createTempStorageRoot(prefix: String): String {
    val base = NSTemporaryDirectory().trimEnd('/')
    val path = "$base/${prefix}_${NSUUID().UUIDString}"
    NSFileManager.defaultManager.createDirectoryAtPath(
        path = path,
        withIntermediateDirectories = true,
        attributes = null,
        error = null
    )
    return path
}
