#!/usr/bin/env bash
cd "$(dirname "$0")/.." && "C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true -Ddir="${DIR:-run-visual/screenshots}" tools/Sheet.java "$@"
