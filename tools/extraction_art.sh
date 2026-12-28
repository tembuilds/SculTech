#!/usr/bin/env bash
# Paints the screen of the spawner game. Needs the painter of the cradle. Usage: bash tools/extraction_art.sh
cd "$(dirname "$0")/.." || exit 1
java="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin"
"$java/javac" -d build/tools tools/CradleArt.java tools/ExtractionArt.java && "$java/java" -Djava.awt.headless=true -cp build/tools ExtractionArt
