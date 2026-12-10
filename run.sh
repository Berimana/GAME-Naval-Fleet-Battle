#!/bin/sh
# Compiles and runs the game without Maven (needs JDK 17+).
cd "$(dirname "$0")" || exit 1
rm -rf out && mkdir -p out
javac -d out $(find src/main/java -name "*.java") && java -cp out com.navalbattle.Main
