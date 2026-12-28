#!/usr/bin/env bash
# The pictures of several scripts, three clients side by side. Usage: [LANES=3] bash photos.sh SCRIPT...  Pictures: build/photos/SCRIPT/*.png, verdicts at the end.
cd "$(dirname "$0")" || exit 1
lanes=${LANES:-3} locks=/d/Claude/scultech-work
[ $lanes -gt $# ] && lanes=$#
bash game.sh visualTestClasses run-visual 200 build/photos-compile.log || exit 1
rm -rf build/photos-queue; mkdir -p build/photos build/photos-queue
number=100; for name in "$@"; do echo "$name" > "build/photos-queue/$number"; number=$((number + 1)); done
lane() { # NUMBER: takes the next script that nobody has, until there is none
  local dir=run-visual lock=$locks/photo$1.lock job name code start
  [ $1 -gt 0 ] && dir=run-visual-$(($1 + 1))
  if [ $1 -gt 0 ]; then mkdir -p $dir; cp run-visual/options.txt $dir/; cp -r run-visual/mods run-visual/config $dir/; fi
  for job in build/photos-queue/???; do
    mv "$job" "$job.$1" 2>/dev/null || continue
    name=$(cat "$job.$1") start=$SECONDS
    VISUAL_DIR=$dir GAME_LOCK=$lock bash photo.sh "$name" 240 > "build/photos/$name.txt" 2>&1; code=$?
    rm -rf "build/photos/$name"; cp -r $dir/screenshots "build/photos/$name" 2>/dev/null
    [ $code = 0 ] && echo "$name: passed, $((SECONDS - start)) s" || { echo "$name: FAILED"; tail -8 "build/photos/$name.txt"; }
  done
}
for ((i = 0; i < lanes; i++)); do lane $i & done; wait
