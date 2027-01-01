package com.jaqscanner.app.data

import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.buffer
import okio.use

private val CRC32_TABLE: IntArray = IntArray(256) { i ->
    var c = i
    repeat(8) {
        c = if ((c and 1) != 0) -306674912 xor (c ushr 1) else c ushr 1
    }
    c
}

private fun crc32(bytes: ByteArray): Int {
    var crc = -1
    for (b in bytes) {
        crc = CRC32_TABLE[(crc xor b.toInt()) and 0xFF] xor (crc ushr 8)
    }
    return crc xor -1
}

private fun okio.BufferedSink.writeShortLe(value: Int) {
    writeByte(value and 0xFF)
    writeByte((value ushr 8) and 0xFF)
}

private fun okio.BufferedSink.writeIntLe(value: Int) {
    writeByte(value and 0xFF)
    writeByte((value ushr 8) and 0xFF)
    writeByte((value ushr 16) and 0xFF)
    writeByte((value ushr 24) and 0xFF)
}

private fun readShortLe(data: ByteArray, offset: Int): Int =
    (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)

private fun readIntLe(data: ByteArray, offset: Int): Int =
    (data[offset].toInt() and 0xFF) or
        ((data[offset + 1].toInt() and 0xFF) shl 8) or
        ((data[offset + 2].toInt() and 0xFF) shl 16) or
        ((data[offset + 3].toInt() and 0xFF) shl 24)

private class CentralEntry(
    val nameBytes: ByteArray,
    val crc: Int,
    val size: Int,
    val localOffset: Int,
)

/** Pure-Kotlin STORE (uncompressed) ZIP writer — fast for JPEGs and compatible everywhere. */
internal actual suspend fun writeBackupZip(
    outputPath: String,
    jsonBytes: ByteArray,
    libraryFiles: List<Pair<String, String>>,
) {
    val fs = FileSystem.SYSTEM
    val out = outputPath.toPath()
    out.parent?.let { fs.createDirectories(it) }

    val central = mutableListOf<CentralEntry>()
    val items = buildList {
        add(BACKUP_JSON_NAME to jsonBytes)
        for ((entryName, absPath) in libraryFiles) {
            val p = absPath.toPath()
            if (fs.exists(p)) {
                val bytes = fs.read(p) { readByteArray() }
                add(entryName to bytes)
            }
        }
    }

    fs.sink(out).buffer().use { sink ->
        var offset = 0
        for ((name, bytes) in items) {
            val nameBytes = name.encodeToByteArray()
            val crc = crc32(bytes)
            val size = bytes.size
            // Local file header
            sink.writeIntLe(0x04034B50)
            sink.writeShortLe(20) // version needed
            sink.writeShortLe(0x0800) // UTF-8 flag
            sink.writeShortLe(0) // STORE method
            sink.writeShortLe(0) // mod time
            sink.writeShortLe(0) // mod date
            sink.writeIntLe(crc)
            sink.writeIntLe(size)
            sink.writeIntLe(size)
            sink.writeShortLe(nameBytes.size)
            sink.writeShortLe(0) // extra length
            sink.write(nameBytes)
            sink.write(bytes)
            central += CentralEntry(nameBytes, crc, size, offset)
            offset += 30 + nameBytes.size + size
        }

        val centralStart = offset
        for (entry in central) {
            sink.writeIntLe(0x02014B50)
            sink.writeShortLe(20) // version made by
            sink.writeShortLe(20) // version needed
            sink.writeShortLe(0x0800) // UTF-8 flag
            sink.writeShortLe(0) // STORE method
            sink.writeShortLe(0)
            sink.writeShortLe(0)
            sink.writeIntLe(entry.crc)
            sink.writeIntLe(entry.size)
            sink.writeIntLe(entry.size)
            sink.writeShortLe(entry.nameBytes.size)
            sink.writeShortLe(0) // extra
            sink.writeShortLe(0) // comment
            sink.writeShortLe(0) // disk
            sink.writeShortLe(0) // internal attrs
            sink.writeIntLe(0) // external attrs
            sink.writeIntLe(entry.localOffset)
            sink.write(entry.nameBytes)
            offset += 46 + entry.nameBytes.size
        }

        val centralSize = offset - centralStart
        sink.writeIntLe(0x06054B50)
        sink.writeShortLe(0)
        sink.writeShortLe(0)
        sink.writeShortLe(central.size)
        sink.writeShortLe(central.size)
        sink.writeIntLe(centralSize)
        sink.writeIntLe(centralStart)
        sink.writeShortLe(0)
    }
}

/** Pure-Kotlin reader for JaQScanner STORE ZIP backups on iOS. */
internal actual suspend fun extractBackupZip(
    zipPath: String,
    libraryRoot: String,
): ByteArray? {
    val fs = FileSystem.SYSTEM
    val rootPath = libraryRoot.toPath()
    fs.createDirectories(rootPath)
    val data = fs.read(zipPath.toPath()) { readByteArray() }
    var pos = 0
    var jsonBytes: ByteArray? = null

    while (pos + 30 <= data.size) {
        val sig = readIntLe(data, pos)
        if (sig != 0x04034B50) break
        val method = readShortLe(data, pos + 8)
        val compSize = readIntLe(data, pos + 18)
        val nameLen = readShortLe(data, pos + 26)
        val extraLen = readShortLe(data, pos + 28)
        val nameStart = pos + 30
        val dataStart = nameStart + nameLen + extraLen
        val dataEnd = dataStart + compSize
        if (dataEnd > data.size || method != 0) break

        val name = data.decodeToString(nameStart, nameStart + nameLen).replace('\\', '/')
        val entryBytes = data.copyOfRange(dataStart, dataEnd)
        when {
            name == BACKUP_JSON_NAME -> jsonBytes = entryBytes
            name.startsWith(BACKUP_LIB_PREFIX) -> {
                val rel = name.removePrefix(BACKUP_LIB_PREFIX)
                if (!rel.contains("..") && rel.isNotBlank() && !rel.startsWith("/")) {
                    val dest = rootPath / rel
                    dest.parent?.let { fs.createDirectories(it) }
                    fs.write(dest) { write(entryBytes) }
                }
            }
        }
        pos = dataEnd
    }
    return jsonBytes
}
