#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
JSON=${1:?Pass absolute path to org.json 20240303 jar}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
P=app/src/main/java/com/muvixo/oryvexfilter
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$JSON" -d "$TMP" "$P/Recovery.java" "$P/RadioCycle.java" "$P/Analysis.java" "$P/Probe.java" tests/*.java tests/android/net/Network.java
java -cp "$JSON:$TMP" com.muvixo.oryvexfilter.AnalysisTest
java -cp "$JSON:$TMP" com.muvixo.oryvexfilter.RadioCycleTest
java -cp "$JSON:$TMP" com.muvixo.oryvexfilter.RecoveryTest
java -cp "$JSON:$TMP" com.muvixo.oryvexfilter.SessionTest "${@:2}"
keytool -genkeypair -alias local -keyalg RSA -keystore "$TMP/server.p12" -storepass localtest -validity 1 -dname CN=localhost -ext SAN=dns:api.ipify.org,dns:api6.ipify.org,dns:example.com,dns:www.wikipedia.org,dns:telegram.org,dns:www.youtube.com,dns:www.instagram.com
java -Djavax.net.ssl.keyStore="$TMP/server.p12" -Djavax.net.ssl.keyStorePassword=localtest -Djavax.net.ssl.trustStore="$TMP/server.p12" -Djavax.net.ssl.trustStorePassword=localtest -cp "$JSON:$TMP" com.muvixo.oryvexfilter.ProbeTest
