#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
APP_DIR="$ROOT_DIR/remote-app"
BUILD_DIR="$APP_DIR/build"
ANDROID_JAR="$ROOT_DIR/.cache/android.jar"
KEYSTORE="$ROOT_DIR/.cache/aisen-remote-debug.jks"

[ -s "$ANDROID_JAR" ] || { echo "Missing $ANDROID_JAR"; exit 1; }
command -v aapt2 javac d8 apksigner keytool python3 >/dev/null

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/res_flat" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

aapt2 compile --dir "$APP_DIR/res" -o "$BUILD_DIR/res_flat/res.zip"
aapt2 link \
  -I "$ANDROID_JAR" \
  --manifest "$APP_DIR/AndroidManifest.xml" \
  --java "$BUILD_DIR/gen" \
  -o "$BUILD_DIR/base.apk" \
  "$BUILD_DIR/res_flat/res.zip"

find "$APP_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
javac --release 8 -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD_DIR/classes" \
  @"$BUILD_DIR/sources.txt"

find "$BUILD_DIR/classes" -name "*.class" -print0 | xargs -0 \
  d8 --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD_DIR/dex"

python3 - "$BUILD_DIR/base.apk" "$BUILD_DIR/dex/classes.dex" "$BUILD_DIR/aligned.apk" <<'PYEOF'
import struct, sys, zipfile

base_apk, dex_path, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]
entries = []
with zipfile.ZipFile(base_apk, "r") as zin:
    for info in zin.infolist():
        data = zin.read(info.filename)
        store = (info.filename == "resources.arsc")
        entries.append((info.filename, data, zipfile.ZIP_STORED if store else zipfile.ZIP_DEFLATED))
with open(dex_path, "rb") as f:
    entries.append(("classes.dex", f.read(), zipfile.ZIP_DEFLATED))

with zipfile.ZipFile(out_apk, "w") as zout:
    for name, data, comp in entries:
        zi = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
        zi.compress_type = comp
        if comp == zipfile.ZIP_STORED:
            cur = zout.fp.tell()
            data_off = cur + 30 + len(name.encode("utf-8"))
            pad = (4 - (data_off % 4)) % 4
            zi.extra = b"\x00" * pad
        zout.writestr(zi, data, compress_type=comp)

with open(out_apk, "rb") as f:
    raw = f.read()
pos = 0
found = False
while pos + 30 <= len(raw) and raw[pos:pos+4] == b"PK\x03\x04":
    comp = struct.unpack_from("<H", raw, pos + 8)[0]
    csize = struct.unpack_from("<I", raw, pos + 18)[0]
    nlen, elen = struct.unpack_from("<HH", raw, pos + 26)
    name = raw[pos+30:pos+30+nlen].decode("utf-8")
    data_off = pos + 30 + nlen + elen
    if name == "resources.arsc":
        assert comp == 0, f"resources.arsc compressed ({comp})"
        assert data_off % 4 == 0, f"resources.arsc misaligned (offset={data_off})"
        print(f"Verified resources.arsc: STORED, data_offset={data_off} (mod4={data_off % 4})")
        found = True
    pos = data_off + csize
assert found, "resources.arsc missing"
PYEOF

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -noprompt \
    -keystore "$KEYSTORE" -storetype PKCS12 \
    -storepass aisenremote -keypass aisenremote \
    -alias aisen -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=AisenRemote,O=Local"
fi

apksigner sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:aisenremote \
  --ks-key-alias aisen \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$BUILD_DIR/aisen-remote.apk" \
  "$BUILD_DIR/aligned.apk"

apksigner verify --verbose "$BUILD_DIR/aisen-remote.apk"
ls -lh "$BUILD_DIR/aisen-remote.apk"
