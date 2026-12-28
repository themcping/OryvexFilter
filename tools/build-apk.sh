#!/usr/bin/env bash
# Native Android SDK build for Linux. Outputs an aligned, unsigned APK for Oryvex Filter.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME to the SDK directory}}"
tools="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"
src="$PWD/app/src/main"
deps=("$PWD"/libs/*.jar)
classpath=$(printf ":%s" "${deps[@]}")
out="$PWD/build/standalone"
mkdir -p "$out"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex"
find "$src/java" -name '*.java' -print0 | xargs -0 java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 11 -target 11 -cp "$android$classpath" -d "$work/classes"
appId=$(awk -F"'" '/applicationId /{print $2}' app/build.gradle)
version=$(awk -F"'" '/versionName /{print $2}' app/build.gradle)
code=$(awk '/versionCode /{print $2}' app/build.gradle)
sed "s@<manifest @<manifest package=\"$appId\" android:versionCode=\"$code\" android:versionName=\"$version\" @" "$src/AndroidManifest.xml" > "$work/AndroidManifest.xml"
"$tools/aapt2" compile --dir "$src/res" -o "$work/res.zip"
"$tools/aapt2" link -A "$src/assets" -o "$work/base.apk" --manifest "$work/AndroidManifest.xml" -I "$android" --min-sdk-version 29 --target-sdk-version 35 "$work/res.zip"
find "$work/classes" -name '*.class' -print0 | xargs -0 "$tools/d8" --lib "$android" --min-api 29 --output "$work/dex" "${deps[@]}"
zip -qj "$work/base.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f -p 4 "$work/base.apk" "$out/OryvexFilter-unsigned.apk"
echo "Built $out/OryvexFilter-unsigned.apk (v$version / code $code)"
