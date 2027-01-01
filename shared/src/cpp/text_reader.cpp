#include "text_reader.h"

#include <algorithm>
#include <memory>
#include <sstream>
#include <stdexcept>

#include <tesseract/baseapi.h>
#include <tesseract/ocrclass.h>

#include "scan_core.h"

namespace scanner {
namespace {

constexpr int kLongestSide = 3000;
constexpr double kPaperInches = 11.7;  // The long side of A4, for Tesseract's idea of the size of letters.
constexpr float kLeastConfidence = 35;  // Below this it is a picture or a stain, not text.

struct Watch {
    tesseract::ETEXT_DESC monitor;
    const ReadingProgress& onProgress;
    bool stopped = false;

    explicit Watch(const ReadingProgress& report) : onProgress(report) {
        monitor.cancel_this = this;
        monitor.cancel = [](void* self, int) {
            auto* watch = static_cast<Watch*>(self);
            watch->stopped = watch->stopped || !watch->onProgress(watch->monitor.progress);
            return watch->stopped;
        };
    }
};

std::string withoutBreaks(const char* text) {
    std::string out(text);
    std::replace_if(out.begin(), out.end(), [](char c) { return c == '\n' || c == '\t'; }, ' ');
    out.erase(out.find_last_not_of(' ') + 1);
    return out;
}

}  // namespace

std::string readTextFile(const std::string& path, const std::string& dataDir, const std::string& languages,
                         const ReadingProgress& onProgress) {
    const cv::Mat page = evenlyLitGray(path, kLongestSide);
    tesseract::TessBaseAPI reader;
    if (reader.Init(dataDir.c_str(), languages.c_str(), tesseract::OEM_LSTM_ONLY) != 0) {
        throw std::runtime_error("Could not load the language data");
    }
    reader.SetPageSegMode(tesseract::PSM_AUTO);
    reader.SetImage(page.data, page.cols, page.rows, 1, static_cast<int>(page.step));
    reader.SetSourceResolution(static_cast<int>(std::max(page.cols, page.rows) / kPaperInches));

    Watch watch(onProgress);
    const bool failed = reader.Recognize(&watch.monitor) != 0;
    if (watch.stopped) throw std::runtime_error("Reading was stopped");
    if (failed) throw std::runtime_error("Could not read the text");

    std::ostringstream out;
    out.imbue(std::locale::classic());
    const std::unique_ptr<tesseract::ResultIterator> line(reader.GetIterator());
    if (line == nullptr) return {};
    constexpr auto level = tesseract::RIL_TEXTLINE;
    bool paragraphStarts = false;  // Also carries the start of a paragraph over lines that are left out.
    do {
        paragraphStarts = paragraphStarts || line->IsAtBeginningOf(tesseract::RIL_PARA);
        if (line->Empty(level) || line->Confidence(level) < kLeastConfidence) continue;
        const std::unique_ptr<const char[]> raw(line->GetUTF8Text(level));
        const std::string text = raw ? withoutBreaks(raw.get()) : "";
        int left, top, right, bottom;
        if (text.empty() || !line->BoundingBox(level, &left, &top, &right, &bottom)) continue;
        const auto x = [&](int v) { return static_cast<float>(v) / page.cols; };
        const auto y = [&](int v) { return static_cast<float>(v) / page.rows; };
        out << x(left) << '\t' << y(top) << '\t' << x(right) << '\t' << y(bottom) << '\t' << (paragraphStarts ? 1 : 0) << '\t'
            << text << '\n';
        paragraphStarts = false;
    } while (line->Next(level));
    return out.str();
}

}  // namespace scanner
