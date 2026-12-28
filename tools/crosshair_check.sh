#!/usr/bin/env bash
# Measures the pictures of "bash all.sh crosshair": are the marks around the crosshair in its middle? Usage: bash tools/crosshair_check.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" tools/CrosshairCheck.java build/photos/crosshair
