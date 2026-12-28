#!/usr/bin/env bash
# Builds the mod and puts it into the Prism instance "SculTech". Close that game first. Usage: bash install.sh
cd "$(dirname "$0")" || exit 1
mods="/d/PrismLauncher/instances/SculTech/.minecraft/mods"
bash game.sh jar build 200 build/jar.log || exit 1
jar=$(ls -t build/libs/scultech-*.jar | head -1)
rm -f "$mods"/scultech-*.jar && cp "$jar" "$mods/" && echo "installed $(basename "$jar")"
