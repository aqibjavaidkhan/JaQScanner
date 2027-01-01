#pragma once

#include <functional>
#include <string>

namespace scanner {

// Gets the percentage done so far; returning false stops the reading.
using ReadingProgress = std::function<bool(int percent)>;

// Reads the text in an image with Tesseract. [dataDir] holds <language>.traineddata, [languages] is written like "ben+eng".
// The result has one line of text per line: left, top, right, bottom (fractions of the image), 1 if a paragraph
// starts here or else 0, and the text, all with a tab in between.
// Throws std::runtime_error, also when it was stopped.
std::string readTextFile(const std::string& path, const std::string& dataDir, const std::string& languages,
                         const ReadingProgress& onProgress);

}  // namespace scanner
