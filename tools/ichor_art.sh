#!/usr/bin/env bash
# Paints the still and the flowing ichor. Usage: bash tools/ichor_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/IchorArt.java
