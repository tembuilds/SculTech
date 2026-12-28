#!/usr/bin/env bash
# Shared by photo.sh and tests.sh: runs one Gradle task that starts the game, one at a time over all workspaces, and never hangs.
# Usage: bash game.sh TASK CRASH_DIR SECONDS LOG [gradle arguments]
export JAVA_HOME="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon" GRADLE_USER_HOME="D:/Claude/gradle-home"
cd "$(dirname "$0")" || exit 1
task=$1 dir=$2 limit=$3 log=$4; shift 4
lock=${GAME_LOCK:-/d/Claude/scultech-work/game.lock}
waited=$SECONDS
until mkdir $lock 2>/dev/null; do sleep 2; done
trap 'rmdir $lock' EXIT
[ $((SECONDS - waited)) -gt 5 ] && echo "waited $((SECONDS - waited)) s for another run"
mkdir -p "$dir/crash-reports" build; before=$(ls "$dir/crash-reports" | wc -l); crashed=0; start=$SECONDS
# Runs of one project write their settings into the same files in build/moddev, so the next one may start only when this game has read them.
starting=build/starting.lock; mkdir -p build; : > "$log"
until mkdir $starting 2>/dev/null; do [ -n "$(find $starting -maxdepth 0 -mmin +3 2>/dev/null)" ] && rmdir $starting 2>/dev/null; sleep 1; done
trap 'rmdir $lock; [ -n "$starting" ] && rmdir $starting' EXIT
./gradlew "$task" "$@" --console=plain > "$log" 2>&1 &
gradle=$!
while kill -0 $gradle 2>/dev/null; do
  sleep 1
  [ -n "$starting" ] && grep -q "Starting FancyModLoader" "$log" && { rmdir $starting; starting=; }
  [ "$(ls "$dir/crash-reports" | wc -l)" -gt "$before" ] && crashed=1
  if [ $crashed = 1 ] || [ $((SECONDS - start)) -gt "$limit" ]; then
    if [ $crashed = 1 ]; then sleep 3; echo "CRASHED"; else echo "TOO SLOW, stopped after $limit s"; fi
    # Only the game started from this very folder.
    here="$(pwd -W | tr / '\\')\\build\\classes"
    HERE="$here" powershell.exe -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -and \$_.CommandLine.Contains(\$env:HERE) -and \$_.CommandLine -like '*devlaunch*' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force }"
    break
  fi
done
wait $gradle; code=$?
echo "exit $code, $((SECONDS - start)) s"
[ $crashed = 1 ] && sed -n 1,40p "$dir/crash-reports/$(ls -t "$dir/crash-reports" | head -1)"
grep -m 12 -E 'error:|FAILURE|went wrong' -A 6 "$log"
exit $code
