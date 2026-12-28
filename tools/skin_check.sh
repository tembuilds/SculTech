#!/usr/bin/env bash
# After a photo of a script whose bodies wear the magenta skin (siltPoses): does any of it show? Usage: bash tools/skin_check.sh build/photos/siltPoses
"C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon/bin/java" -Djava.awt.headless=true "$(dirname "$0")/SkinCheck.java" "$1"
