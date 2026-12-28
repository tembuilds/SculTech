#!/usr/bin/env bash
# Paints everything the HUD and the advancement page need. Usage: bash tools/hud_art.sh
cd "$(dirname "$0")/.." && "C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/HudArt.java
