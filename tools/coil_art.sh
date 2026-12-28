#!/usr/bin/env bash
# Writes the textures of the Sculk Coil, with its models. Usage: bash tools/coil_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/CoilArt.java
