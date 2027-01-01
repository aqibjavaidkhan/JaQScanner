package com.jaqscanner.app.engine.nativelib

import com.jaqscanner.app.engine.ReadingProgress

/** Thin JNI surface over scan_core.cpp. Calls block and throw RuntimeException on failure. */
object NativeScanCore {
    init {
        System.loadLibrary("scanner_core")
    }

    /** x,y for four corners clockwise from top-left, then the confidence. */
    external fun detect(path: String): FloatArray

    /** Same result as [detect], for 4-byte camera pixels. */
    external fun detectFrame(pixels: ByteArray, width: Int, height: Int, rowBytes: Int, quarterTurns: Int, blueFirst: Boolean): FloatArray

    /** Returns width in the high 32 bits and height in the low 32 bits. */
    external fun render(
        input: String,
        output: String,
        quad: FloatArray,
        quarterTurns: Int,
        filter: Int,
        brightness: Int,
        contrast: Int,
        details: Int,
        maxSide: Int,
        quality: Int,
    ): Long

    /** UTF-8 text as described in text_reader.h. */
    external fun readText(input: String, dataFolder: String, languages: String, progress: ReadingProgress): ByteArray

    external fun clearPaper(input: String, output: String)

    external fun recompress(input: String, output: String, maxSide: Int, quality: Int): Long
}
