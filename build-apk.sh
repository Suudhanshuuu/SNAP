#!/usr/bin/env bash
# Build SNAP! as a native Android APK with the Android SDK tools only.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK="${ANDROID_SDK:-C:/Users/${USERNAME}/AppData/Local/Android/Sdk}"
BT="$SDK/build-tools/36.0.0"
ANDROID_JAR="$SDK/platforms/android-37.0/android.jar"
JAVA_HOME_DIR="${JAVA_HOME:-D:/Android Studio/jbr}"
KOTLIN_LIB="${KOTLIN_LIB:-D:/Android Studio/plugins/Kotlin/kotlinc/lib}"
JAVA="$JAVA_HOME_DIR/bin/java.exe"

export JAVA_HOME="$JAVA_HOME_DIR"
PATH="$JAVA_HOME_DIR/bin:$PATH"

if [ -z "${SNAP_KEYSTORE_PASS:-}" ]; then
  echo "Missing keystore password. Run this first: export SNAP_KEYSTORE_PASS='your-password'" >&2
  exit 1
fi

cd "$ROOT"
rm -rf build
mkdir -p build/res build/gen build/classes build/dex keystore

echo "[1/8] aapt2 compile"
"$BT/aapt2.exe" compile --dir app/src/main/res -o build/res.zip

echo "[2/8] aapt2 link"
"$BT/aapt2.exe" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  -A app/src/main/assets \
  --java build/gen \
  --min-sdk-version 26 \
  --target-sdk-version 37 \
  --version-code 1 \
  --version-name 1.0 \
  build/res.zip

echo "[3/8] javac R.java"
"$JAVA_HOME_DIR/bin/javac.exe" --release 11 -d build/classes build/gen/com/snap/memories/R.java
"$JAVA_HOME_DIR/bin/jar.exe" cf build/r.jar -C build/classes .

echo "[4/8] kotlinc"
"$JAVA" -Xmx2g -cp "$KOTLIN_LIB/kotlin-compiler.jar" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -jvm-target 11 -classpath "$ANDROID_JAR;build/classes" -include-runtime -d build/snap.jar \
  app/src/main/java/com/snap/memories/*.kt

echo "[5/8] d8"
"$JAVA" -Xmx2g -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --min-api 26 --output build/dex build/snap.jar build/r.jar

echo "[6/8] add classes.dex"
python - <<'PY'
import zipfile, shutil, os
src = "build/unsigned.apk"
dst = "build/withdex.apk"
with zipfile.ZipFile(src, "r") as zin, zipfile.ZipFile(dst, "w") as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        if item.filename.startswith("META-INF/"):
            continue
        zout.writestr(item, data)
    dex_files = sorted(f for f in os.listdir("build/dex") if f.endswith(".dex"))
    for f in dex_files:
        zout.write(os.path.join("build/dex", f), f)
PY
cp build/withdex.apk build/unsigned-withdex.apk

echo "[7/8] zipalign"
"$BT/zipalign.exe" -f 4 build/unsigned-withdex.apk build/aligned.apk

echo "[8/8] keystore + sign"
if [ ! -f keystore/snap.keystore ]; then
  "$JAVA_HOME_DIR/bin/keytool.exe" -genkeypair -keystore keystore/snap.keystore -alias snap \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass:env SNAP_KEYSTORE_PASS -keypass:env SNAP_KEYSTORE_PASS \
    -dname "CN=SNAP, OU=Memories, O=SNAP, L=Home, S=Home, C=US"
fi
"$JAVA" -jar "$BT/lib/apksigner.jar" sign --ks keystore/snap.keystore --ks-pass env:SNAP_KEYSTORE_PASS --key-pass env:SNAP_KEYSTORE_PASS --ks-key-alias snap \
  --out SNAP.apk build/aligned.apk

echo "verify:"
"$JAVA" -jar "$BT/lib/apksigner.jar" verify --verbose SNAP.apk
"$BT/aapt2.exe" dump badging SNAP.apk | head -n 5
ls -l SNAP.apk
