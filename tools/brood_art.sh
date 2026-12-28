#!/usr/bin/env bash
# Paints the skins of the Brood's creatures. Usage: bash tools/brood_art.sh
cd "$(dirname "$0")/.." || exit 1
java="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin"
"$java/java" -Djava.awt.headless=true tools/BroodArt.java
