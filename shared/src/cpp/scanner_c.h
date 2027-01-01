#pragma once

// C surface of scan_core for Kotlin/Native. Every call returns 1 on success; on failure it returns 0
// and writes a message to `error`. No C++ exception leaves these functions.
#ifdef __cplusplus
extern "C" {
#endif

// out: x,y for four corners clockwise from top-left, then the confidence.
int scanner_detect(const char* path, float out[9], char* error, int errorSize);

int scanner_detect_frame(const unsigned char* pixels, int width, int height, int rowBytes, int quarterTurns,
                         int blueFirst, float out[9], char* error, int errorSize);

int scanner_render(const char* in, const char* out, const float quad[8], int quarterTurns, int filter, int brightness,
                   int contrast, int details, int maxSide, int quality, int* width, int* height, char* error, int errorSize);

int scanner_clear_paper(const char* in, const char* out, char* error, int errorSize);

int scanner_recompress(const char* in, const char* out, int maxSide, int quality, int* width, int* height, char* error,
                       int errorSize);

// Text of an image as described in text_reader.h, to be given back to scanner_free_text. onProgress returns 0 to stop.
int scanner_read_text(const char* path, const char* dataDir, const char* languages,
                      int (*onProgress)(void* context, int percent), void* context, char** text, char* error, int errorSize);

void scanner_free_text(char* text);

#ifdef __cplusplus
}
#endif
