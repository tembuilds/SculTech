#!/usr/bin/env bash
# Paints the icons of the suit modules and node upgrades. Usage: bash tools/upgrade_art.sh
cd "$(dirname "$0")/.." || exit 1
J="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin"
"$J/javac" -d build/upgrade_art tools/ComponentArt.java tools/UpgradeArt.java && "$J/java" -Djava.awt.headless=true -cp build/upgrade_art UpgradeArt
