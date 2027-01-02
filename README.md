<p align="center">
  <img src="assets/icon.png" alt="JaQScanner icon" width="104" height="104">
</p>

<h1 align="center">JaQScanner</h1>

<p align="center">
  <strong>Scan documents and create clean PDFs for free — no ads, no watermarks, no paid scanner apps needed.</strong>
</p>

<p align="center">
  <a href="https://github.com/aqibjavaidkhan/JaQScanner/releases/latest">
    <img src="https://img.shields.io/github/v/release/aqibjavaidkhan/JaQScanner?style=flat-square&color=059669&label=Latest%20Release" alt="Latest Release">
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-10B981?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/iOS-18.2%2B-071F18?style=flat-square&logo=apple&logoColor=white" alt="iOS 18.2+">
  <img src="https://img.shields.io/badge/Ads-None-059669?style=flat-square" alt="No Ads">
  <img src="https://img.shields.io/badge/Watermarks-None-059669?style=flat-square" alt="No Watermarks">
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPL--3.0-1B4D3E?style=flat-square" alt="GPL-3.0 License">
  </a>
</p>

<p align="center">
  <a href="https://aqibjavaidkhan.github.io/JaQScanner/"><strong>🌐 Open Live Web App (iPhone &amp; Android — No PC!)</strong></a>
  &nbsp;&bull;&nbsp;
  <a href="https://github.com/aqibjavaidkhan/JaQScanner/releases/latest"><strong>⬇️ Download APK &amp; IPA</strong></a>
  &nbsp;&bull;&nbsp;
  <a href="#screenshots">Screenshots</a>
  &nbsp;&bull;&nbsp;
  <a href="#features">Features</a>
  &nbsp;&bull;&nbsp;
  <a href="#privacy">Privacy</a>
  &nbsp;&bull;&nbsp;
  <a href="#build-from-source">Build</a>
</p>

---

## Screenshots

<p align="center">
  <img src="assets/screenshots/home.jpg" alt="JaQScanner Home screen" width="23%">&nbsp;
  <img src="assets/screenshots/crop.jpg" alt="Auto Edge Detection & Border Adjustment" width="23%">&nbsp;
  <img src="assets/screenshots/export.jpg" alt="Export PDF, Word, OCR & Backup" width="23%">&nbsp;
  <img src="assets/screenshots/settings.jpg" alt="Backup, Restore & Online Updates" width="23%">
</p>

---

## Why JaQScanner Exists

Most document scanner apps lock basic features behind subscriptions, stamp ugly watermarks on your PDFs, flood your screen with ads, or force you to create an account and upload private documents to someone else's cloud.

**JaQScanner solves that completely.** Its purpose is simple: **let anyone turn paper documents, notes, receipts, ID cards, and books into sharp, professional PDFs for free — right on their own phone, without relying on any paid third-party scanner app.**

- **100% Free Forever** — no subscriptions, no paywalls, no trial limits
- **Zero Watermarks** — your PDFs and images stay completely clean
- **Zero Ads & No Account** — open the app, scan, and export immediately
- **Offline-First** — scanning, edge detection, filters, PDF tools, and OCR all run locally on your device

---

## Download / Use Instantly

Grab the latest builds from [GitHub Releases](https://github.com/aqibjavaidkhan/JaQScanner/releases/latest) — or open the **zero-install Web App (PWA)** straight in your browser:

| Platform | File / Link | How to Install |
| --- | --- | --- |
| **Web App (iPhone & Android)** | **[Open JaQScanner Web](https://aqibjavaidkhan.github.io/JaQScanner/)** | **No PC, no signing, no 7-day expiry!** Open in Safari/Chrome → **Share → Add to Home Screen** (native full-screen app powered by **Rust/WASM + Svelte 5**). |
| **Android** (7.0+) | `JaQScanner-<version>.apk` | Download and tap to install (enable *Install unknown apps* if prompted). |
| **iOS** (18.2+) | `JaQScanner-<version>.ipa` | Unsigned IPA — sideload with AltStore, SideStore, Sideloadly, or Xcode using your Apple ID. |

### Staying Up to Date

JaQScanner includes a built-in **online update checker**:

1. Open **Settings → Updates → Check for updates**
2. If a newer version is available on GitHub Releases, you'll see the version change and release notes
3. Tap **Download** to grab the latest APK or IPA directly

---

## Features

| Category | What You Can Do |
| --- | --- |
| **Smart Scanning** | Scan documents, ID cards, and books with automatic page edge detection, perspective straightening, and auto-capture |
| **Import** | Turn existing gallery photos and PDF files into editable scans |
| **11 Cleanup Filters** | Magic Pro, No Shadow, B&W, Grayscale, and tone adjustments for crisp, readable pages |
| **PDF Creation & Tools** | Export clean multi-page PDFs, merge PDFs, compress size, reorder or extract pages, and convert PDFs to images |
| **Offline OCR (22 Languages)** | Copy text straight from scanned pages — supports English, Hindi, Bangla, Arabic, Chinese, Urdu, Tamil, Telugu, Marathi, and more |
| **Convert to Word** | Export scans as editable `.docx` files |
| **Page Editing & Markup** | Sign documents, draw, erase, add/edit text, and apply custom watermarks |
| **Backup & Restore** | Export and restore all scans, folders, tags, and settings as a `.zip` backup to **local storage or Google Drive / iCloud Drive** |
| **Organization** | Keep files neat with folders, tags, search, and sorting |
| **Flexible Export** | Share as PDF, Word, individual images, or one stitched long image — or save directly to your gallery |
| **Modern Design** | Deep Forest & Emerald theme with full **Light** and **Dark** mode support |

---

## Privacy

- All **scanning, cropping, filtering, OCR, PDF creation, and storage** happen 100% locally on your phone
- **No account**, **no cloud upload**, **no ads**, and **no analytics or tracking**
- Internet permission is used **only** when you manually tap **Settings → Check for updates** to check GitHub Releases for a newer version

---

## Build from Source

The first build downloads OpenCV and compiles Tesseract from source, so it takes a few minutes. Subsequent builds are much faster.

### Prerequisites

- **JDK 21**
- **Android Studio** (or Android SDK) with **NDK `28.2.13676358`** and **CMake `3.22.1`**
- For iOS: **macOS** and **Xcode**

### Android

```bash
git clone https://github.com/aqibjavaidkhan/JaQScanner.git
cd JaQScanner
./gradlew :androidApp:assembleDebug
```

### iOS

1. Open `iosApp/iosApp.xcodeproj` in Xcode.
2. Under **Signing & Capabilities**, choose your Apple Developer team.
3. Select your iPhone or iPad and press **Run**.

### Automated Releases (APK + IPA)

The repository includes a GitHub Actions workflow (`.github/workflows/release.yml`) that builds both the signed Android APK (`JaQScanner-<version>.apk`) and the unsigned iOS IPA (`JaQScanner-<version>.ipa`) and publishes them together to GitHub Releases.

To publish a new version:
1. Go to **Actions → Release → Run workflow**
2. Enter the new version number (e.g., `1.0.1`) and release notes
3. Users can then download it immediately via **Settings → Check for updates**

---

## Tech Stack

- **[Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)** & **[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)** — shared Android & iOS app architecture
- **[OpenCV](https://opencv.org)** — document edge detection, straightening, and enhancement filters
- **[Tesseract OCR](https://github.com/tesseract-ocr/tesseract)** — offline multi-language text recognition

---

## License

JaQScanner is free software released under the [GPL-3.0 License](LICENSE).
