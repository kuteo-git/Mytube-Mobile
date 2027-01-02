#!/usr/bin/env python3
"""Write latest.json and altstore.json, which the installed apps update from.

    tools/release-manifest.py <folder> --en "What is new." --vi "Có gì mới."

<folder> is dist/vX.Y.Z, holding Mytube-X.Y.Z.apk and Mytube-X.Y.Z.ipa. The
APK's compile profiles are copied there from the release build that made it,
so run this straight after that build.

Every file in the folder is attached to the GitHub release. The apps offer a
release the moment it is the latest one, so create it as a draft, attach
everything, and publish last:

    gh release create vX.Y.Z --draft ... dist/vX.Y.Z/*
    gh release edit vX.Y.Z --draft=false --latest

The app reads latest.json in AppReleaseDto.kt. altstore.json is AltStore's own
source format (faq.altstore.io, "Make a source").
"""

import argparse
import datetime
import hashlib
import json
import pathlib
import plistlib
import re
import shutil
import sys
import zipfile

REPO = "https://github.com/kuteo-git/Mytube-Mobile"
SOURCE = f"{REPO}/releases/latest/download/altstore.json"
ICON = "https://raw.githubusercontent.com/kuteo-git/Mytube-Mobile/main/iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon_1024.png"
ROOT = pathlib.Path(__file__).resolve().parent.parent
BUILT = ROOT / "composeApp/build/outputs/apk/release"


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def info_plist(ipa):
    with zipfile.ZipFile(ipa) as z:
        name = next(n for n in z.namelist() if re.fullmatch(r"Payload/[^/]+\.app/Info\.plist", n))
        return plistlib.loads(z.read(name))


def copied_profiles(folder, version, built):
    """The build's profiles, beside the APK under names of their own."""
    for profile in built["baselineProfiles"]:
        source = BUILT / profile["baselineProfiles"][0]
        target = folder / f"Mytube-{version}-api{profile['minApi']}.dm"
        shutil.copyfile(source, target)
        yield profile, target


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("folder", type=pathlib.Path)
    ap.add_argument("--en", required=True, help="what is new, 2-4 lines, in English")
    ap.add_argument("--vi", required=True, help="the same in Vietnamese")
    ap.add_argument("--base", help="where the files are served from; GitHub's release unless trying an update at home")
    args = ap.parse_args()

    metadata = json.loads((BUILT / "output-metadata.json").read_text())
    built = metadata["elements"][0]
    version, code = built["versionName"], built["versionCode"]
    apk = args.folder / f"Mytube-{version}.apk"
    ipa = args.folder / f"Mytube-{version}.ipa"
    if not apk.is_file():
        sys.exit(f"no {apk}: the last release build is {version}")
    # A profile of another build is refused or useless: it names the APK's dex by checksum.
    if sha256(apk) != sha256(BUILT / built["outputFile"]):
        sys.exit(f"{apk} is not the APK in {BUILT}: build again, then copy it")
    base = args.base or f"{REPO}/releases/download/v{version}"

    def served(path):
        return {"url": f"{base}/{path.name}", "sha256": sha256(path), "size": path.stat().st_size}

    latest = {
        "version": version,
        "versionCode": code,
        "notes": {"en": args.en, "vi": args.vi},
        "android": served(apk) | {
            "profiles": [
                {"minApi": p["minApi"], "maxApi": p["maxApi"]} | served(path)
                for p, path in copied_profiles(args.folder, version, metadata)
            ],
        },
    }
    if ipa.is_file():
        info = info_plist(ipa)
        if (info["CFBundleShortVersionString"], info["CFBundleVersion"]) != (version, str(code)):
            sys.exit(f"{ipa} says {info['CFBundleShortVersionString']} ({info['CFBundleVersion']}), the APK {version} ({code})")
        latest["ios"] = {"source": SOURCE if not args.base else f"{base}/altstore.json", "ipa": f"{base}/{ipa.name}"}
        (args.folder / "altstore.json").write_text(json.dumps(altstore(ipa, info, base, args.en), indent=2, ensure_ascii=False) + "\n")
    else:
        print(f"no {ipa}: no iPhone will be offered {version}", file=sys.stderr)
    (args.folder / "latest.json").write_text(json.dumps(latest, indent=2, ensure_ascii=False) + "\n")
    print(f"{version} ({code}): " + ", ".join(sorted(p.name for p in args.folder.iterdir())))


def altstore(ipa, info, base, notes):
    return {
        "name": "Mytube",
        "identifier": "com.mytube.source",
        "iconURL": ICON,
        "apps": [{
            "name": "Mytube",
            "bundleIdentifier": info["CFBundleIdentifier"],
            "developerName": "kuteo-git",
            "localizedDescription": "The household's video library, on its own wifi.",
            "iconURL": ICON,
            "versions": [{
                "version": info["CFBundleShortVersionString"],
                "buildVersion": info["CFBundleVersion"],
                "date": datetime.date.today().isoformat(),
                "localizedDescription": notes,
                "downloadURL": f"{base}/{ipa.name}",
                "size": ipa.stat().st_size,
                "minOSVersion": info["MinimumOSVersion"],
            }],
            # AltStore compares these with the IPA and warns about one left out.
            "appPermissions": {
                "entitlements": [],
                "privacy": {k: v for k, v in sorted(info.items()) if re.fullmatch(r"NS\w*UsageDescription", k)},
            },
        }],
        "news": [],
    }


if __name__ == "__main__":
    main()
