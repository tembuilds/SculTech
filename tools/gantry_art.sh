#!/usr/bin/env bash
# Writes models and textures of the gantry pad and its arms; their shapes are in tools/models. Needs a passed "bash check.sh" first. Usage: bash tools/gantry_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true -cp "build/check/classes;$(sed 's/^-cp "//; s/"$//' build/check/cp.txt)" tools/GantryArt.java "$@"
