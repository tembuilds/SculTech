#!/usr/bin/env bash
# Paints the textures and writes the block and item models of the cradle. Usage: bash tools/cradle_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/CradleArt.java "$@"
