#!/bin/sh
# Downloads the language data Tesseract reads text with (55 MB) into third_party/text-data and verifies it.
# To add a language: add a line here and an entry to TextLanguage.
set -eu

FAST=https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/88169441a5a6de8aa40939d709b3db1ab4270774
BEST=https://raw.githubusercontent.com/tesseract-ocr/tessdata_best/62367fe704461011109aafb29855b0ebb74b6f3d

root=$(cd "$(dirname "$0")/.." && pwd)
# Compose resources: only what is below files/ is packed as it is.
target="$root/third_party/text-data/files/tessdata"
mkdir -p "$target"

fetch() { # language url sha256
    file="$target/$1.traineddata"
    if [ -f "$file" ] && echo "$3  $file" | shasum -a 256 -c - >/dev/null 2>&1; then return; fi
    echo "Downloading the text data for $1"
    curl -fsSL --retry 3 -o "$file.part" "$2/$1.traineddata"
    echo "$3  $file.part" | shasum -a 256 -c - >/dev/null || { rm -f "$file.part"; echo "$1 checksum mismatch, not installed" >&2; exit 1; }
    mv "$file.part" "$file"
}

fetch eng "$FAST" 7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2
# The small Bangla data misreads joined letters noticeably more often than the full one.
fetch ben "$BEST" 1cd0129288d1f74f6661c35e638e487bd146a66bb732ecd9e011e48dcb0df623
fetch ara "$FAST" e3206d3dc87fd50c24a0fb9f01838615911d25168f4e64415244b67d2bb3e729
fetch chi_sim "$FAST" a5fcb6f0db1e1d6d8522f39db4e848f05984669172e584e8d76b6b3141e1f730
fetch fra "$FAST" ced037562e8c80c13122dece28dd477d399af80911a28791a66a63ac1e3445ca
fetch deu "$FAST" 19d219bbb6672c869d20a9636c6816a81eb9a71796cb93ebe0cb1530e2cdb22d
fetch hin "$FAST" 4c73ffc59d497c186b19d1e90f5d721d678ea6b2e277b719bee4e2af12271825
fetch ind "$FAST" 69786901da87ab8766c1ea7fbb10b28f2110c14da3f6c8f2735df131fba95d88
fetch ita "$FAST" b8f89e1e785118dac4d51ae042c029a64edb5c3ee42ef73027a6d412748d8827
fetch jpn "$FAST" 1f5de9236d2e85f5fdf4b3c500f2d4926f8d9449f28f5394472d9e8d83b91b4d
fetch kor "$FAST" 6b85e11d9bbf07863b97b3523b1b112844c43e713df8b66418a081fd1060b3b2
fetch mar "$FAST" 0ba3f2d116972e72fe9e176bc84c38e81dfb6670f4ed1f7f6c8e16a27da7cb61
fetch fas "$FAST" db1c0a91208aff00d3cf1ed2c1d23f76419afd5f024688b4f71adc3f2ce4a505
fetch por "$FAST" c4932b937207a9514b7514d518b931a99938c02a28a5a5a553f8599ed58b7deb
fetch rus "$FAST" e16e5e036cce1d9ec2b00063cf8b54472625b9e14d893a169e2b0dedeb4df225
fetch spa "$FAST" 6f2e04d02774a18f01bed44b1111f2cd7f3ba7ac9dc4373cd3f898a40ea6b464
fetch tam "$FAST" d02fbec24be4b07e32e80d0ccfc3b6b67a3c5d61c9d0a7c8532677990912c6ec
fetch tel "$FAST" d10691fddd5b67802e1c12800ebb321d3b8bcd8d24a2ac3ff206f93188c04ab5
fetch tha "$FAST" 294227cc2d1292b0acb28d61d4115c88252b96d466ca90b417cf4cf0c67bf07c
fetch tur "$FAST" 7393381111e1152420fc4092cb44eef4237580d21b92bf30d7d221aad192c6b7
fetch urd "$FAST" 62e8250ce2a994106e313a82e26a516a39e2cf159d0ce3c5b5008387fd0d555f
fetch vie "$FAST" 79df64caf7bcfb2a27df5042ecb6121e196eada34da774956995747636d5bfa1
