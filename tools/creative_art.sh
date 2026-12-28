#!/usr/bin/env bash
# Writes the textures of the creative sources and of the creative tab. Usage: bash tools/creative_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/CreativeArt.java
