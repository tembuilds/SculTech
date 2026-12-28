#!/usr/bin/env bash
# Finds faces of the suits that would flicker. Needs a passed "bash check.sh" first. Usage: bash tools/flat_check.sh
cd "$(dirname "$0")/.." || exit 1
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -cp "build/check/classes;$(sed 's/^-cp "//; s/"$//' build/check/cp.txt)" tools/FlatCheck.java
