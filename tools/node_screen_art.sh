#!/usr/bin/env bash
# Paints the textures of the screen of the sculk node. Usage: bash tools/node_screen_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/NodeScreenArt.java "$@"
