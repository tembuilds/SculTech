#!/usr/bin/env bash
# Starts the real game by itself, takes the pictures of one script and quits, about 40 s. Usage: bash photo.sh SCRIPT [SECONDS] [gradle arguments]
# SCRIPT rivet = class dev.scultech.visualtest.scripts.Rivet. Pictures: run-visual/screenshots, verdict: run-visual/result.txt.
# VISUAL_DIR=run-visual-2 uses another folder, so that two can run at once (photos.sh does that).
cd "$(dirname "$0")" || exit 1
dir=${VISUAL_DIR:-run-visual} log=build/photo${VISUAL_DIR#run-visual}.log
rm -f "$dir/result.txt"
bash game.sh runVisualTest "$dir" "${2:-150}" "$log" -Pscript="${1:-rivet}" -PvisualDir="$dir" "${@:3}"; code=$?
cat "$dir/result.txt" 2>/dev/null
exit $code
