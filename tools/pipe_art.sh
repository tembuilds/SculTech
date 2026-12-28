#!/usr/bin/env bash
# Writes the models, blockstates and textures of the pipes and of all pipe ends. Usage: bash tools/pipe_art.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true tools/PipeArt.java
