#!/usr/bin/env bash
# Writes the glass, models, block states and items of the two tanks. Usage: bash tools/tank_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/TankArt.java
