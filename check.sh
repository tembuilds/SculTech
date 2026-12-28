#!/usr/bin/env bash
# Quick compile check of all sources, in about 3 seconds. Usage: bash check.sh
export JAVA_HOME="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon"
S=tools # tools/cp.txt: the class path, written down once
cd "$(dirname "$0")" || exit 1
out="build/check"; rm -rf "$out"; mkdir -p "$out"
find src/main/java src/visualTest/java -name '*.java' 2>/dev/null | sed "s|^|$(pwd -W)/|" > "$out/files.txt"
sed "s|\"$|;$(pwd -W)/$(ls libs/jei*.jar)\"|" "$S/cp.txt" > "$out/cp.txt"
"$JAVA_HOME/bin/javac" @"$out/cp.txt" -proc:none -d "$out/classes" @"$out/files.txt"
