package com.jaqscanner.app.domain.word

import okio.Buffer

private const val LOCAL_HEADER = 0x04034b50
private const val CENTRAL_HEADER = 0x02014b50
private const val END_OF_CENTRAL = 0x06054b50
private const val VERSION = 20
private const val NEW_YEAR_1980 = 0x21

/** Minimal ZIP writer for small files: nothing is compressed. */
internal class ZipWriter {
    private val files = Buffer()
    private val directory = Buffer()
    private var count = 0

    fun add(name: String, content: ByteArray) {
        val offset = files.size.toInt()
        val facts = Buffer().apply {
            writeShortLe(VERSION)
            writeShortLe(0) // flags
            writeShortLe(0) // stored
            writeShortLe(0) // time
            writeShortLe(NEW_YEAR_1980)
            writeIntLe(crc32(content))
            writeIntLe(content.size)
            writeIntLe(content.size)
            writeShortLe(name.length)
            writeShortLe(0) // extra field
        }.readByteArray()

        files.writeIntLe(LOCAL_HEADER).write(facts).writeUtf8(name).write(content)
        directory.writeIntLe(CENTRAL_HEADER).writeShortLe(VERSION).write(facts)
            .writeShortLe(0) // comment
            .writeShortLe(0) // disk
            .writeShortLe(0).writeIntLe(0) // attributes
            .writeIntLe(offset).writeUtf8(name)
        count++
    }

    fun finish(): ByteArray {
        val start = files.size.toInt()
        val size = directory.size.toInt()
        files.writeAll(directory)
        files.writeIntLe(END_OF_CENTRAL).writeShortLe(0).writeShortLe(0).writeShortLe(count).writeShortLe(count)
            .writeIntLe(size).writeIntLe(start).writeShortLe(0)
        return files.readByteArray()
    }
}

private val CrcTable = IntArray(256) { index ->
    (0 until 8).fold(index) { crc, _ -> if (crc and 1 != 0) (crc ushr 1) xor 0xEDB88320.toInt() else crc ushr 1 }
}

internal fun crc32(bytes: ByteArray): Int =
    bytes.fold(-1) { crc, byte -> CrcTable[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8) }.inv()
