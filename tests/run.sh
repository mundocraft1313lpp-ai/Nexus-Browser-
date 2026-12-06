#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
javac -encoding UTF-8 -d "$TMP" app/src/main/java/br/com/nexus/browser/UrlPolicy.java tests/PolicyTest.java
java -cp "$TMP" br.com.nexus.browser.PolicyTest
