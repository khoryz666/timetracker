#!/usr/bin/env bash
# Builds Waypoint without Gradle. Run inside `nix develop`, which sets the paths below.
#   ./build.sh test      run the core tests
#   ./build.sh shots     draw every screen to out/shots
#   ./build.sh apk       build out/waypoint-unsigned.apk
#   ./build.sh sign      sign it as out/Waypoint-<version>.apk
#   ./build.sh install   build, sign and install on the connected phone
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?run this inside nix develop}" "${BUILD_TOOLS:?}" "${KOTLIN_LIB:?}"

version=$(<VERSION)
IFS=. read -r major minor patch <<<"$version"
code=$((major * 1000000 + minor * 1000 + patch))
kt=(kotlinc -nowarn -jvm-target 11)

core() {
  [ -n "${core_done:-}" ] && return
  core_done=1
  rm -rf out/core && mkdir -p out/core
  "${kt[@]}" -module-name core -d out/core src/core
}

tests() {
  core
  rm -rf out/test && mkdir -p out/test
  "${kt[@]}" -cp out/core -d out/test test
}

run() { java -Djava.awt.headless=true -cp "out/test:out/core:$KOTLIN_LIB/kotlin-stdlib.jar" "$@"; }

apk() {
  core
  rm -rf out/apk && mkdir -p out/apk/{gen,classes,dex}
  "$BUILD_TOOLS/aapt2" compile --dir res -o out/apk/res.zip
  "$BUILD_TOOLS/aapt2" link out/apk/res.zip -I "$ANDROID_JAR" -A assets \
    --manifest AndroidManifest.xml --java out/apk/gen \
    --min-sdk-version 29 --target-sdk-version 35 \
    --version-code "$code" --version-name "$version" -o out/apk/base.apk
  "${kt[@]}" -module-name app -no-jdk -cp "out/core:$ANDROID_JAR" -d out/apk/classes src/app out/apk/gen
  javac -nowarn --release 11 -cp "$ANDROID_JAR" -d out/apk/classes $(find out/apk/gen -name '*.java')
  jar cf out/apk/app.jar -C out/core . -C out/apk/classes .
  # R8 ships inside the build tools, next to D8.
  java -cp "$BUILD_TOOLS/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 29 \
    --lib "$ANDROID_JAR" --pg-conf shrink.pro --output out/apk/dex \
    out/apk/app.jar "$KOTLIN_LIB/kotlin-stdlib.jar"
  cp out/apk/base.apk out/apk/full.apk
  (cd out/apk/dex && zip -qj ../full.apk classes.dex)
  "$BUILD_TOOLS/zipalign" -f 4 out/apk/full.apk out/waypoint-unsigned.apk
  ls -lh out/waypoint-unsigned.apk
}

# Uses WAYPOINT_KEYSTORE* (see site/signing.md), or a throwaway debug key.
sign() {
  local store=${WAYPOINT_KEYSTORE:-out/debug.keystore}
  local alias=${WAYPOINT_KEY_ALIAS:-debug}
  export WP_STORE=${WAYPOINT_KEYSTORE_PASSWORD:-android} WP_KEY=${WAYPOINT_KEY_PASSWORD:-android}
  [ -f "$store" ] || [ -n "${WAYPOINT_KEYSTORE:-}" ] || keytool -genkeypair -keystore "$store" -alias debug \
    -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Debug 2>/dev/null
  "$BUILD_TOOLS/apksigner" sign --ks "$store" --ks-key-alias "$alias" \
    --ks-pass env:WP_STORE --key-pass env:WP_KEY --out "out/Waypoint-$version.apk" out/waypoint-unsigned.apk
  ls -lh "out/Waypoint-$version.apk"
}

for task in "${@:-apk}"; do
  case $task in
    test) tests && run TestsKt ;;
    shots) tests && run ShotsKt out/shots ;;
    apk) apk ;;
    sign) sign ;;
    install) apk && sign && adb install -r "out/Waypoint-$version.apk" ;;
    *) sed -n '2,8p' "$0" && exit 1 ;;
  esac
done
