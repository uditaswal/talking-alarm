#!/usr/bin/env bash
# Builds on this machine, for when GitHub Actions is unavailable. Sized for 4 GB of RAM.
#
#   scripts/build-local.sh                     debug APK
#   scripts/build-local.sh :core:test lintDebug
#
# Needs JAVA_HOME (JDK 17), ANDROID_HOME, and Gradle 9.9.4 as `gradle` or $GRADLE.
# Set SIGNING_KEYSTORE_PATH and SIGNING_PASSWORD to sign with the fixed key.
set -euo pipefail
cd "$(dirname "$0")/.."
[ $# -gt 0 ] || set -- :app:assembleDebug
exec nice "${GRADLE:-gradle}" "$@" --continue --no-parallel --max-workers=2 --console=plain \
    -Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8" -Pkotlin.compiler.execution.strategy=in-process
