#!/usr/bin/env bash
# Compila e corre os testes da lógica pura (pacote core) sem Gradle nem rede.
set -euo pipefail
cd "$(dirname "$0")/.."
LIB=${GRADLE_LIB:-/opt/gradle-8.14.3/lib}
CP="$LIB/gson-2.10.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
OUT=build/core-test
rm -rf "$OUT" && mkdir -p "$OUT"
javac -nowarn -encoding UTF-8 -d "$OUT" -cp "$CP" \
  $(find app/src/main/java/pt/eduardo/painelha/core app/src/test/java -name '*.java')
CLASSES=$(cd "$OUT" && find . -name '*Test.class' | sed 's#^\./##; s#\.class$##; s#/#.#g' | sort)
java -cp "$OUT:$CP" org.junit.runner.JUnitCore $CLASSES
