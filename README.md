<p align="center">
  <img src="assets/icon.png" alt="JaQScanner icon" width="96" height="96">
</p>

<h1 align="center">JaQScanner</h1>

<p align="center">
  A free, open-source document scanner for Android and iOS.<br>
  No account. No ads. Your scans stay on your phone.
</p>

<p align="center">
  <a href="https://github.com/aqibjavaidkhan/JaQScanner/releases/latest"><strong>Download Latest APK / IPA</strong></a>
</p>

## Features

- **Scan** papers, ID cards, and books with automatic edge detection and perspective correction
- **Import** photos and PDF files from your device
- **Clean up** pages with 11 filters including Magic Pro, No Shadow, B&W, and Grayscale
- **Copy text (OCR)** offline in 22 languages (English, Hindi, Bangla, Arabic, Chinese, and more)
- **Convert to Word (`.docx`)** for easy editing
- **Edit** pages: sign, draw, erase, add or edit text, and watermark
- **Manage PDFs**: merge, compress, reorder, extract pages, and convert PDFs to images
- **Organise** with folders, tags, search, and sorting
- **Share** as PDF, Word, images, or one long image, or save to your gallery
- **In-app Updates**: check GitHub Releases directly from **Settings → Updates**
- **Deep Forest & Emerald theme** with full light and dark modes

## Privacy

- Scanning, filters, PDF generation, and OCR all run locally on your device
- No account, no ads, and no tracking
- Internet access is used only when you manually check for app updates in Settings

## Build

The first build downloads OpenCV and compiles Tesseract, so it takes a few minutes.

### Android

Runs on Android 7.0 (API 24) and newer.

1. Install JDK 21 and Android Studio.
2. In the SDK Manager, install NDK `28.2.13676358` and CMake `3.22.1`.
3. Build:

   ```bash
   ./gradlew :androidApp:assembleDebug
   ```

### iOS

Runs on iOS 18.2 and newer (requires macOS + Xcode).

1. Install JDK 21, Xcode, and the Android SDK.
2. Open `iosApp/iosApp.xcodeproj` in Xcode.
3. Under Signing & Capabilities, select your Apple team.
4. Choose your iPhone or iPad and press Run (or use the GitHub Actions Release workflow to generate an unsigned `.ipa`).

## Releases (Android APK + iOS IPA)

Every run of the **Release** GitHub Actions workflow (`.github/workflows/release.yml`) builds both:
- `JaQScanner-<version>.apk` (Android, signed)
- `JaQScanner-<version>.ipa` (iOS, unsigned — sideload with AltStore, SideStore, Sideloadly, or Xcode)

## Built with

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) and [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)
- [OpenCV](https://opencv.org) for page detection and filters
- [Tesseract](https://github.com/tesseract-ocr/tesseract) for offline OCR

## License

Released under the [GPL-3.0 License](LICENSE). Source originally derived from open-source GPL-3.0 work (see git history and `LICENSE`).
