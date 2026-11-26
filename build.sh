#!/bin/sh
# Compiles the application and the tests (RGU ID 2522837). Requires JDK 17 or newer.
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/main out/test
javac -Xlint:all -d out/main $(find src/main -name '*.java')
javac -Xlint:all -cp "out/main:lib/*" -d out/test $(find src/test -name '*.java')
echo "Build OK"
