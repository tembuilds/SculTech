#!/usr/bin/env bash
# Paints the textures that are made by code. Needs a passed "bash check.sh" first. Usage: bash tools/art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true -cp "build/check/classes;$(sed 's/^-cp "//; s/"$//' build/check/cp.txt)" tools/ArtMaker.java "$@"
