#pragma once

#include <array>
#include <string>
#include <opencv2/core.hpp>

// Platform-neutral document scanning core. No JNI or Android headers belong here.
namespace scanner {

// Corners in normalised [0,1] coordinates, clockwise from top-left.
using Quad = std::array<cv::Point2f, 4>;

struct Detection {
    Quad quad;
    float confidence;  // 0 = nothing found, quad covers the full image
};

// Values are persisted and mirrored in Kotlin's ScanFilter. Never renumber.
enum class Filter {
    Original = 0, Magic = 1, NoShadow = 2, Lighten = 3, Grayscale = 4, BlackWhite = 5, Eco = 6, Invert = 7,
    MagicPro = 8, NoWatermark = 9, NoHandwriting = 10
};

struct Edits {
    Quad quad;
    int quarterTurns;  // clockwise
    Filter filter;
    int brightness;  // -100..100
    int contrast;    // -100..100
    int details;     // -100..100, from soft to sharp
};

Detection detectPage(const cv::Mat& bgr);
cv::Mat flatten(const cv::Mat& bgr, const Quad& quad);
cv::Mat applyFilter(const cv::Mat& bgr, Filter filter);
cv::Mat adjustDetails(const cv::Mat& img, int details);
cv::Mat adjustTone(const cv::Mat& img, int brightness, int contrast);

// File based entry points. They throw std::runtime_error or cv::Exception on failure.
// Raw camera pixels, 4 bytes each. The corners belong to the image after `quarterTurns` clockwise turns.
Detection detectPageFrame(const unsigned char* pixels, int width, int height, int rowBytes, int quarterTurns,
                          bool blueFirst);

Detection detectPageFile(const std::string& path);
cv::Size renderFile(const std::string& in, const std::string& out, const Edits& edits, int maxSide, int quality);
// Writes a small picture of the paper alone, without what is written on it.
void clearPaperFile(const std::string& in, const std::string& out);
// The page in gray with shadows evened out, which reading its text needs. [maxSide] caps the long edge.
cv::Mat evenlyLitGray(const std::string& path, int maxSide);
cv::Size recompressFile(const std::string& in, const std::string& out, int maxSide, int quality);

}  // namespace scanner
