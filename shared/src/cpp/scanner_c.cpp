#include "scanner_c.h"

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <exception>
#include <new>

#include "scan_core.h"
#include "text_reader.h"

namespace {

template <typename F>
int guarded(char* error, int errorSize, F&& body) {
    try {
        body();
        return 1;
    } catch (const std::exception& e) {
        std::snprintf(error, errorSize, "%s", e.what());
    } catch (...) {
        std::snprintf(error, errorSize, "Unknown native error");
    }
    return 0;
}

void copyOut(const scanner::Detection& d, float out[9]) {
    for (int i = 0; i < 4; ++i) {
        out[i * 2] = d.quad[i].x;
        out[i * 2 + 1] = d.quad[i].y;
    }
    out[8] = d.confidence;
}

}  // namespace

int scanner_detect(const char* path, float out[9], char* error, int errorSize) {
    return guarded(error, errorSize, [&] { copyOut(scanner::detectPageFile(path), out); });
}

int scanner_detect_frame(const unsigned char* pixels, int width, int height, int rowBytes, int quarterTurns,
                         int blueFirst, float out[9], char* error, int errorSize) {
    return guarded(error, errorSize, [&] {
        copyOut(scanner::detectPageFrame(pixels, width, height, rowBytes, quarterTurns, blueFirst != 0), out);
    });
}

int scanner_render(const char* in, const char* out, const float quad[8], int quarterTurns, int filter, int brightness,
                   int contrast, int details, int maxSide, int quality, int* width, int* height, char* error, int errorSize) {
    return guarded(error, errorSize, [&] {
        scanner::Edits edits{};
        for (int i = 0; i < 4; ++i) edits.quad[i] = {quad[i * 2], quad[i * 2 + 1]};
        edits.quarterTurns = quarterTurns;
        edits.filter = static_cast<scanner::Filter>(filter);
        edits.brightness = brightness;
        edits.contrast = contrast;
        edits.details = details;
        const cv::Size size = scanner::renderFile(in, out, edits, maxSide, quality);
        *width = size.width;
        *height = size.height;
    });
}

int scanner_clear_paper(const char* in, const char* out, char* error, int errorSize) {
    return guarded(error, errorSize, [&] { scanner::clearPaperFile(in, out); });
}

int scanner_recompress(const char* in, const char* out, int maxSide, int quality, int* width, int* height, char* error,
                       int errorSize) {
    return guarded(error, errorSize, [&] {
        const cv::Size size = scanner::recompressFile(in, out, maxSide, quality);
        *width = size.width;
        *height = size.height;
    });
}

int scanner_read_text(const char* path, const char* dataDir, const char* languages,
                      int (*onProgress)(void* context, int percent), void* context, char** text, char* error, int errorSize) {
    return guarded(error, errorSize, [&] {
        const std::string found =
            scanner::readTextFile(path, dataDir, languages, [&](int percent) { return onProgress(context, percent) != 0; });
        *text = strdup(found.c_str());
        if (*text == nullptr) throw std::bad_alloc();
    });
}

void scanner_free_text(char* text) { std::free(text); }
