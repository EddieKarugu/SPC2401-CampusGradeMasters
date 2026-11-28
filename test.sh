#!/bin/sh
set -eu
cd "$(dirname "$0")"
./build.sh
java -cp build/classes kyu.campusgrade.GradeStoreTest
java -cp build/classes kyu.campusgrade.GradeServiceBehaviorTest
java -cp build/classes kyu.campusgrade.IntegrationProcessTest
