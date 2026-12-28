#!/usr/bin/env bash
# Paints the icons of the sculk node and the Resonator. Usage: bash tools/node_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/NodeArt.java
