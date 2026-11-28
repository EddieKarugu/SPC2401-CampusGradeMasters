#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build/classes build
find contributions tests -name '*.java' -print | sort > build/sources.txt
javac --release 17 -encoding UTF-8 -d build/classes @build/sources.txt
printf 'Build complete. Runtime: '
java -version 2>&1 | sed -n '1p'
