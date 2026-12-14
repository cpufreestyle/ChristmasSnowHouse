"""Verify the selected build has the expected model overlay and preview scope."""
from pathlib import Path
from zipfile import ZipFile
import argparse

parser = argparse.ArgumentParser()
parser.add_argument("mode", choices=["routes", "demo"])
parser.add_argument("--apk", default="app/build/outputs/apk/debug/app-debug.apk")
args = parser.parse_args()
main = Path("app/src/main/assets")
overlay = Path("app/src/starDemo/assets")
demo = args.mode == "demo"
with ZipFile(args.apk) as apk:
    for model in overlay.iterdir():
        path = "assets/" + model.name
        expected = model if demo else main / model.name
        if not expected.exists():
            if path in apk.namelist():
                raise SystemExit(f"Unexpected demo asset {path}")
        elif apk.read(path) != expected.read_bytes():
            raise SystemExit(f"Incorrect asset {path}")
    manifest = apk.read("AndroidManifest.xml")
    preview = any("PreviewReceiver".encode(enc) in manifest for enc in ("utf-8", "utf-16le"))
    if preview != demo:
        raise SystemExit("Unexpected debug receiver configuration")
print(f"{args.mode} debug APK matches the selected assets and manifest")
