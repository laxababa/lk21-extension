#!/usr/bin/env bash
# Compiles and tests core/ with the jars bundled in any Gradle distribution (no downloads).
set -euo pipefail
cd "$(dirname "$0")/.."
G=${GRADLE_HOME:-}
if [ -z "$G" ]; then
  command -v gradle >/dev/null || { echo "gradle not found" >&2; exit 1; }
  G=$(dirname "$(dirname "$(readlink -f "$(command -v gradle)")")")
fi
CP=$(find "$G/lib" -name '*.jar' | tr '\n' ':')
OUT=$(mktemp -d)
LIBS=$(find "$G/lib" -name 'jsoup-*.jar' -o -name 'junit-4*.jar' -o -name 'hamcrest-core-*.jar' -o -name 'kotlin-stdlib-[0-9]*.jar' -o -name 'kotlinx-serialization-*.jar' | tr '\n' ':')
java -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -classpath "$LIBS" -d "$OUT" core/src/main/kotlin core/src/test/kotlin
java -cp "$OUT:$LIBS:core/src/test/resources" org.junit.runner.JUnitCore lk21.core.CoreTest
