#!/usr/bin/env bash
# Two real clients in one game: one opens it to LAN, the other joins as soon as it is open. Usage: bash lan.sh [HOST_SCRIPT GUEST_SCRIPT]
# Pictures of the guest: run-visual-2/screenshots. Logs: build/lan-host.txt, build/lan-guest.txt.
cd "$(dirname "$0")" || exit 1
locks=/d/Claude/scultech-work
bash game.sh visualTestClasses run-visual 200 build/lan-compile.log || exit 1
mkdir -p run-visual-2; cp -r run-visual/mods run-visual/config run-visual-2/; cp run-visual/options.txt run-visual-2/ # the same mods on both sides, else the guest is thrown out
rm -f run-visual/logs/latest.log
GAME_LOCK=$locks/photo.lock bash photo.sh "${1:-lan}" 240 > build/lan-host.txt 2>&1 & host=$!
until grep -q 'Published LAN server' run-visual/logs/latest.log 2>/dev/null; do
  kill -0 $host 2>/dev/null || { tail -5 build/lan-host.txt; exit 1; }
  sleep 1
done
port=$(grep -o 'Published LAN server on port [0-9]*' run-visual/logs/latest.log | grep -o '[0-9]*$')
GAME_LOCK=$locks/photo2.lock VISUAL_DIR=run-visual-2 bash photo.sh "${2:-lanGuest}" 200 -Pplayer=Guest -Pjoin="localhost:$port" > build/lan-guest.txt 2>&1; code=$?
# Without a guest the host would wait for minutes. Only the game started from this folder is stopped.
[ $code = 0 ] || HERE="$(pwd -W | tr / '\\')\\build\\classes" powershell.exe -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -and \$_.CommandLine.Contains(\$env:HERE) -and \$_.CommandLine -like '*devlaunch*' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force }"
wait $host || code=$?
echo "host:"; tail -3 build/lan-host.txt; echo "guest:"; tail -3 build/lan-guest.txt
exit $code
