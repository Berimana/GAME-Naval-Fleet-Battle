#!/bin/sh
# Compiles and runs the game without Maven (needs JDK 17+).
# The ship pictures live in src/main/resources, so that folder goes on the classpath too.
cd "$(dirname "$0")" || exit 1
rm -rf out && mkdir -p out
javac -d out $(find src/main/java -name "*.java") && java -cp out:src/main/resources com.navalbattle.Main
