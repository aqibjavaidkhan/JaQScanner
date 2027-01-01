#!/bin/sh
# Downloads the prebuilt OpenCV for iOS (200 MB), verifies it and keeps only the iPhone and simulator parts.
# Usage: fetch-opencv-ios.sh [already-downloaded.zip]
# Keep VERSION equal to `opencv` in gradle/libs.versions.toml so both platforms run the same OpenCV.
set -eu

VERSION=4.13.0
SHA256=41fc3bf0f2af1660e24694a3e05d5c56e5869a133cea7084a7e262d54dd5b675
URL="https://github.com/yeatse/opencv-spm/releases/download/$VERSION/opencv2.xcframework.zip"

root=$(cd "$(dirname "$0")/.." && pwd)
target="$root/third_party/opencv-ios"
if [ "$(cat "$target/VERSION" 2>/dev/null || true)" = "$VERSION" ]; then exit 0; fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
if [ $# -gt 0 ]; then
    zip=$1
else
    zip="$work/opencv2.xcframework.zip"
    echo "Downloading OpenCV $VERSION for iOS (200 MB)"
    curl -fsSL --retry 3 -o "$zip" "$URL"
fi
echo "$SHA256  $zip" | shasum -a 256 -c - >/dev/null || { echo "OpenCV checksum mismatch, nothing installed" >&2; exit 1; }

base=build/opencv2.xcframework
unzip -q "$zip" "$base/ios-arm64/*" "$base/ios-arm64_x86_64-simulator/*" -d "$work/x"
mkdir -p "$target"
rm -rf "$target/iphoneos" "$target/iphonesimulator"
mv "$work/x/$base/ios-arm64" "$target/iphoneos"
mv "$work/x/$base/ios-arm64_x86_64-simulator" "$target/iphonesimulator"
echo "$VERSION" > "$target/VERSION"
