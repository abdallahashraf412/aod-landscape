#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK_DIR/build-tools/35.0.0"
PLATFORM_JAR="$SDK_DIR/platforms/android-35/android.jar"

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
RES_ZIP="$BUILD_DIR/res.zip"
UNSIGNED_APK="$BUILD_DIR/aod-landscape-unsigned.apk"
ALIGNED_APK="$BUILD_DIR/aod-landscape-aligned.apk"
FINAL_APK="$BUILD_DIR/aod-landscape.apk"
KEYSTORE="$PROJECT_DIR/aod-release.jks"

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "[1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/res" -o "$RES_ZIP"

echo "[2/6] Linking resources and generating R.java..."
ASSETS_ARGS=()
if [ -d "$PROJECT_DIR/assets" ]; then
    ASSETS_ARGS=(-A "$PROJECT_DIR/assets")
fi
"$BUILD_TOOLS/aapt2" link \
    -o "$UNSIGNED_APK" \
    -I "$PLATFORM_JAR" \
    --manifest "$PROJECT_DIR/AndroidManifest.xml" \
    --java "$GEN_DIR" \
    --auto-add-overlay \
    "${ASSETS_ARGS[@]}" \
    "$RES_ZIP"

echo "[3/6] Compiling Java sources..."
mapfile -t JAVA_FILES < <(find "$PROJECT_DIR/src" "$GEN_DIR" -name '*.java' | sort)
javac \
    --release 11 \
    -Xlint:deprecation \
    -cp "$PLATFORM_JAR" \
    -d "$OBJ_DIR" \
    "${JAVA_FILES[@]}"

echo "[4/6] Converting bytecode to DEX with d8..."
mapfile -t CLASS_FILES < <(find "$OBJ_DIR" -name '*.class' | sort)
"$BUILD_TOOLS/d8" \
    --release \
    --min-api 26 \
    --lib "$PLATFORM_JAR" \
    --output "$DEX_DIR" \
    "${CLASS_FILES[@]}"

echo "[5/6] Packaging classes.dex and aligning APK..."
(
    cd "$DEX_DIR"
    zip -q -u "$UNSIGNED_APK" classes.dex
)
"$BUILD_TOOLS/zipalign" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

if [ ! -f "$KEYSTORE" ]; then
    echo "Generating signing keystore..."
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storetype JKS \
        -alias aodlandscape \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass aodlandscape \
        -keypass aodlandscape \
        -dname "CN=AOD Landscape, O=Personal, C=EG" \
        >/dev/null 2>&1
fi

echo "[6/6] Signing and verifying APK..."
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias aodlandscape \
    --ks-pass pass:aodlandscape \
    --key-pass pass:aodlandscape \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$FINAL_APK" \
    "$ALIGNED_APK"

"$BUILD_TOOLS/apksigner" verify --verbose "$FINAL_APK"
ls -lh "$FINAL_APK"
