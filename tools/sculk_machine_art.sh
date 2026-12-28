#!/usr/bin/env bash
# Writes models, block states, textures and screens of the Symbiote Generator and the ichor crystallarium. Usage: bash tools/sculk_machine_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/SculkMachineArt.java
