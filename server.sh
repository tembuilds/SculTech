#!/usr/bin/env bash
# A real dedicated server and a real client that joins it. Usage: bash server.sh SCRIPT LANE [WORLD]   LANE 0 or 1, two can run side by side.
# WORLD: folder of a singleplayer world. A copy is served, and the client plays with the data of the one player in it. Without it: a new flat world.
# Pictures: run-visual[-2]/screenshots. Logs: build/server-LANE.log, build/server-client-LANE.txt. The script ends with the command "stop".
cd "$(dirname "$0")" || exit 1
script=$1 lane=${2:-0} world=$3 locks=/d/Claude/scultech-work
dir=run-server client=run-visual lock=photo.lock port=$((25610 + lane))
[ "$lane" = 0 ] || { dir=run-server-2; client=run-visual-2; lock=photo2.lock; mkdir -p $client; cp -r run-visual/mods run-visual/config $client/; cp run-visual/options.txt $client/; }
guest=$(perl -MDigest::MD5=md5_hex -e '$h=md5_hex("OfflinePlayer:Guest"); substr($h,12,1)="3"; substr($h,16,1)=sprintf("%x",hex(substr($h,16,1))&3|8); $h=~s/^(.{8})(.{4})(.{4})(.{4})/$1-$2-$3-$4-/; print $h')
rm -rf "$dir"; mkdir -p $dir # only ever holds copies
if [ -n "$world" ]; then
  cp -r "$world" $dir/world; rm -f $dir/world/session.lock
  own=$(ls $dir/world/players/data/*.dat | head -1); cp "$own" "$dir/world/players/data/$guest.dat"
fi
printf 'online-mode=false\nserver-ip=127.0.0.1\nserver-port=%s\nlevel-type=minecraft\\:flat\ngamemode=creative\nspawn-protection=0\nenforce-secure-profile=false\nview-distance=8\nspawn-monsters=false\n' $port > $dir/server.properties
echo "[{\"uuid\": \"$guest\", \"name\": \"Guest\", \"level\": 4, \"bypassesPlayerLimit\": true}]" > $dir/ops.json
log=build/server-$lane.log; rm -f $log
GAME_LOCK=$locks/server$lane.lock bash game.sh runServer $dir 280 $log -PserverDir=$dir > build/server-$lane.txt 2>&1 & server=$!
until grep -q 'Done (' $log 2>/dev/null; do
  kill -0 $server 2>/dev/null || { cat build/server-$lane.txt; exit 1; }
  sleep 1
done
echo "server: $(grep -o 'Done (.*' $log | head -1)"
GAME_LOCK=$locks/$lock VISUAL_DIR=$client bash photo.sh $script 200 -Pplayer=Guest -Pjoin="127.0.0.1:$port" > build/server-client-$lane.txt 2>&1; code=$?
echo "client:"; tail -n 12 build/server-client-$lane.txt
# Nobody told the server to stop: end the one that listens on our port.
[ $code = 0 ] || PORT=$port powershell.exe -NoProfile -Command "Get-NetTCPConnection -LocalPort \$env:PORT -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id \$_.OwningProcess -Force }"
wait $server; echo "server ended with $?"
echo "server log, warnings and errors:"; grep -E '/(WARN|ERROR|FATAL)\]' $log | grep -iE 'scultech|exception|failed|unknown|missing|error' | cut -c1-300 | sort | uniq -c | sort -rn | head -20
exit $code
