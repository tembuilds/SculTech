#!/usr/bin/env bash
# Paints the textures and writes the models of the sculk researcher, the vial and the sample. Needs the painter of the cradle. Usage: bash tools/research_art.sh
cd "$(dirname "$0")/.." || exit 1
java="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin"
"$java/javac" -d build/tools tools/CradleArt.java tools/ResearcherArt.java && "$java/java" -Djava.awt.headless=true -cp build/tools ResearcherArt
