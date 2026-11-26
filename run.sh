#!/bin/sh
# Starts the console application (builds first if needed).
cd "$(dirname "$0")"
[ -d out/main/rescue ] || ./build.sh || exit 1
exec java -cp out/main rescue.Main "$@"
