#!/usr/bin/env bash
# Paints the fusion chamber, its icons and its screen. Needs a passed "bash check.sh" first. Usage: bash tools/chamber_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true -cp "build/check/classes;$(sed 's/^-cp "//; s/"$//' build/check/cp.txt)" tools/ChamberArt.java "$@"
