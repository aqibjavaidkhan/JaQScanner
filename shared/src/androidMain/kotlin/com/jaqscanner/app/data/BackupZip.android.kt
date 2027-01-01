package com.jaqscanner.app.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal actual suspend fun writeBackupZip(
    outputPath: String,
    jsonBytes: ByteArray,
    libraryFiles: List<Pair<String, String>>,
) {
    val outFile = File(outputPath)
    outFile.parentFile?.mkdirs()
    ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
        zip.setLevel(Deflater.DEFAULT_COMPRESSION)
        zip.putNextEntry(ZipEntry(BACKUP_JSON_NAME))
        zip.write(jsonBytes)
        zip.closeEntry()

        val buffer = ByteArray(16 * 1024)
        for ((entryName, absPath) in libraryFiles) {
            val file = File(absPath)
            if (!file.isFile) continue
            // JPEGs are already compressed; still write cleanly with standard ZIP entries.
            zip.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    zip.write(buffer, 0, read)
                }
            }
            zip.closeEntry()
        }
    }
}

internal actual suspend fun extractBackupZip(
    zipPath: String,
    libraryRoot: String,
): ByteArray? {
    val rootDir = File(libraryRoot).canonicalFile
    rootDir.mkdirs()
    var jsonBytes: ByteArray? = null
    val buffer = ByteArray(16 * 1024)

    ZipInputStream(BufferedInputStream(FileInputStream(File(zipPath)))).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (entry.isDirectory) {
                zip.closeEntry()
                continue
            }
            val name = entry.name.replace('\\', '/')
            when {
                name == BACKUP_JSON_NAME -> {
                    jsonBytes = zip.readBytes()
                }
                name.startsWith(BACKUP_LIB_PREFIX) -> {
                    val rel = name.removePrefix(BACKUP_LIB_PREFIX)
                    val dest = File(rootDir, rel).canonicalFile
                    // Protect against Zip Slip (path traversal)
                    if (!dest.path.startsWith(rootDir.path + File.separator)) {
                        zip.closeEntry()
                        continue
                    }
                    dest.parentFile?.mkdirs()
                    BufferedOutputStream(FileOutputStream(dest)).use { out ->
                        while (true) {
                            val read = zip.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                }
            }
            zip.closeEntry()
        }
    }
    return jsonBytes
}
