#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
java tests/Compile.java
java -cp build/core CoreTest
