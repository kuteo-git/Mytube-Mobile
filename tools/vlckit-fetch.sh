#!/bin/sh
# Put MobileVLCKit where the Xcode project looks for it: iosApp/Vendor/.
#
#   tools/vlckit-fetch.sh
#
# VLC plays a video while the equaliser or the room is on (changelog, "The
# equaliser plays through VLC on iOS"). The framework is 233 MB packed and a
# binary, so it is not in the repository: it is downloaded once to Data2,
# checked against the checksum below, and linked into iosApp/Vendor/
# (gitignored). Run by the build scripts; idempotent.
#
# **Pinned to 3.7.5 on purpose.** The room reaches libVLC's internals
# (iosApp/iosApp/VlcInternals.m), measured against this binary. Another
# version is measured again before this line changes.
set -eu

version=3.7.5
archive=MobileVLCKit-3.7.5-a213fd11-6de05adc.tar.xz
sha256=a76f7a6cfcde4209b56f943e6e18400659d8a7a93ff482f8b1d059468d11e6be
url=https://download.videolan.org/pub/cocoapods/prod/$archive

here=$(cd "$(dirname "$0")/.." && pwd)
store=/Volumes/Data2/dev/vlckit
unpacked=$store/$version/MobileVLCKit-binary/MobileVLCKit.xcframework
link=$here/iosApp/Vendor/MobileVLCKit.xcframework

if [ ! -d "$unpacked" ]; then
    mkdir -p "$store/$version"
    if [ ! -f "$store/$archive" ]; then
        echo "vlckit: downloading $archive"
        curl -fL --retry 3 -o "$store/$archive.part" "$url"
        mv "$store/$archive.part" "$store/$archive"
    fi
    actual=$(shasum -a 256 "$store/$archive" | cut -d' ' -f1)
    if [ "$actual" != "$sha256" ]; then
        echo "vlckit: checksum mismatch for $archive ($actual)" >&2
        exit 1
    fi
    tar -xJf "$store/$archive" -C "$store/$version"
fi

mkdir -p "$(dirname "$link")"
if [ "$(readlink "$link" 2>/dev/null || true)" != "$unpacked" ]; then
    rm -f "$link"
    ln -s "$unpacked" "$link"
fi
echo "vlckit: $version at $link"
