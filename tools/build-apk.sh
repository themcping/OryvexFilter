#!/usr/bin/env bash
# Native Android SDK + Kotlin 2.0.21 build for Linux. Outputs an aligned, unsigned APK for Oryvex Filter.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME to the SDK directory}}"
tools="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"

if [[ -n "${KOTLIN_HOME:-}" && -x "$KOTLIN_HOME/bin/kotlinc" ]]; then
  kotlinc_bin="$KOTLIN_HOME/bin/kotlinc"
  kotlin_stdlib="$KOTLIN_HOME/lib/kotlin-stdlib.jar"
else
  kotlinc_bin="$(command -v kotlinc || true)"
  if [[ -z "$kotlinc_bin" ]]; then
    echo "Error: kotlinc not found. Set KOTLIN_HOME or install Kotlin 2.0.21 CLI compiler." >&2
    exit 1
  fi
  kotlin_root="$(cd "$(dirname "$kotlinc_bin")/.." && pwd)"
  kotlin_stdlib="$kotlin_root/lib/kotlin-stdlib.jar"
fi
test -f "$kotlin_stdlib" || { echo "Error: kotlin-stdlib.jar not found at $kotlin_stdlib" >&2; exit 1; }

src="$PWD/app/src/main"
deps=("$PWD"/libs/*.jar)
classpath=$(printf ":%s" "${deps[@]}")
out="$PWD/build/standalone"
mkdir -p "$out"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex"

# Compile all Kotlin sources targeting JVM 11
mapfile -d '' kt_files < <(find "$src/java" -name '*.kt' -print0)
"$kotlinc_bin" -jvm-target 11 -classpath "$android$classpath" -d "$work/classes" "${kt_files[@]}"

appId=$(awk -F"'" '/applicationId /{print $2}' app/build.gradle)
version=$(awk -F"'" '/versionName /{print $2}' app/build.gradle)
code=$(awk '/versionCode /{print $2}' app/build.gradle)
sed "s@<manifest @<manifest package=\"$appId\" android:versionCode=\"$code\" android:versionName=\"$version\" @" "$src/AndroidManifest.xml" > "$work/AndroidManifest.xml"
"$tools/aapt2" compile --dir "$src/res" -o "$work/res.zip"
"$tools/aapt2" link -A "$src/assets" -o "$work/base.apk" --manifest "$work/AndroidManifest.xml" -I "$android" --min-sdk-version 29 --target-sdk-version 35 "$work/res.zip"

# Dex compiled classes + bundled Shizuku JARs + kotlin-stdlib
find "$work/classes" -name '*.class' -print0 | xargs -0 "$tools/d8" --release --lib "$android" --min-api 29 --output "$work/dex" "$kotlin_stdlib" "${deps[@]}"
zip -qj "$work/base.apk" "$work/dex"/classes*.dex
"$tools/zipalign" -f -p 4 "$work/base.apk" "$out/OryvexFilter-unsigned.apk"
echo "Built $out/OryvexFilter-unsigned.apk (v$version / code $code, Kotlin)"
