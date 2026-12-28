#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JSON=${1:?Pass absolute path to org.json 20240303 jar}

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

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
P="$PWD/app/src/main/java/com/muvixo/oryvexfilter"
"$kotlinc_bin" -jvm-target 11 -classpath "$JSON" -d "$TMP" \
  "$P/Recovery.kt" "$P/RadioCycle.kt" "$P/Analysis.kt" "$P/Probe.kt" \
  "$PWD"/tests/*.kt "$PWD/tests/android/net/Network.kt"

CP="$JSON:$kotlin_stdlib:$TMP"
java -cp "$CP" com.muvixo.oryvexfilter.AnalysisTest
java -cp "$CP" com.muvixo.oryvexfilter.RadioCycleTest
java -cp "$CP" com.muvixo.oryvexfilter.RecoveryTest
java -cp "$CP" com.muvixo.oryvexfilter.SessionTest "${@:2}"
keytool -genkeypair -alias local -keyalg RSA -keystore "$TMP/server.p12" -storepass localtest -validity 1 -dname CN=localhost -ext SAN=dns:api.ipify.org,dns:api6.ipify.org,dns:example.com,dns:www.wikipedia.org,dns:telegram.org,dns:www.youtube.com,dns:www.instagram.com
java -Djavax.net.ssl.keyStore="$TMP/server.p12" -Djavax.net.ssl.keyStorePassword=localtest -Djavax.net.ssl.trustStore="$TMP/server.p12" -Djavax.net.ssl.trustStorePassword=localtest -cp "$CP" com.muvixo.oryvexfilter.ProbeTest
