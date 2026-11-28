#!/bin/sh
set -eu
cd "$(dirname "$0")"
./build.sh
java -cp build/classes kyu.campusgrade.PerformanceTest evidence/performance.csv
python3 scripts/plot-performance.py evidence/performance.csv evidence/performance.png
