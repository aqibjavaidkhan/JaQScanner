cmake_minimum_required(VERSION 3.22.1)
project(scanner_core CXX)

find_package(OpenCV REQUIRED CONFIG)
# Built by scripts/build-tesseract.sh before CMake runs.
set(TESSERACT ${CMAKE_CURRENT_SOURCE_DIR}/../../../third_party/tesseract/${ANDROID_ABI})

add_library(scanner_core SHARED scan_core.cpp text_reader.cpp jni_bridge.cpp)
target_compile_options(scanner_core PRIVATE -Wall -Wextra -O2)
target_include_directories(scanner_core PRIVATE ${TESSERACT}/include)
target_link_libraries(scanner_core PRIVATE OpenCV::opencv_java4 ${TESSERACT}/lib/libtesseract.a ${TESSERACT}/lib/libleptonica.a log)
# Without this the library would export every function of the two static ones.
target_link_options(scanner_core PRIVATE -Wl,--exclude-libs,ALL -Wl,--gc-sections)
