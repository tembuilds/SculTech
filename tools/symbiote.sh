#!/usr/bin/env bash
# Paints the symbiote's textures. Needs a passed "bash check.sh" first. Usage: bash tools/symbiote.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true -cp build/check/classes tools/SymbiotePainter.java "$@"
