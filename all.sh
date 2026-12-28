#!/usr/bin/env bash
# Compiles once, then runs all game tests in shares and the pictures of scripts, side by side and without starting Gradle again for each.
# Usage: [TESTS=3] [GAMES=4] bash all.sh [SCRIPT...]     TESTS=0: only pictures. GAMES: how many games run at once at most.
# MODS="FILES": more mods for the pictures, JVM="FLAGS": other settings for java, both for measuring as in a real game (bondFrames).
# Every game runs from a copy of the compiled mod, so the sources may be edited meanwhile. Pictures: build/photos/SCRIPT/*.png, logs: build/play/*.log.
# tools/launch/*.txt: how Gradle starts java. After a change of NeoForge or of a library run tests.sh once and write them anew, see docs/notes/testing.md.
cd "$(dirname "$0")" || exit 1
export JAVA_HOME="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon" GRADLE_USER_HOME="D:/Claude/gradle-home"
tests=${TESTS:-3} games=${GAMES:-4} here=$(pwd -W) lock=/d/Claude/scultech-work/all.lock
mkdir $lock 2>/dev/null || { echo "another all.sh is running ($lock)"; exit 1; }
trap 'rmdir $lock' EXIT
mkdir -p build/photos build/play
./gradlew classes visualTestClasses -q --console=plain > build/play/compile.log 2>&1 || { grep -A4 -E 'error:|wrong' build/play/compile.log; exit 1; }
rm -rf build/play/snap; mkdir -p build/play/snap; cp -r build/classes build/resources build/play/snap/
echo "compiled, $SECONDS s"
sed "s|@SNAP@|$here/build/play/snap|g" tools/launch/tests.txt > build/play/tests.args
sed "s|@SNAP@|$here/build/play/snap|g" tools/launch/visual.txt > build/play/visual.args

share() { # NUMBER
  local dir=build/play/tests-$1 log=$here/build/play/tests-$1.log code
  mkdir -p $dir; rm -rf $dir/crash-reports
  (cd $dir && timeout 200 "$JAVA_HOME/bin/java" -Xmx2G -XX:TieredStopAtLevel=1 -XX:+UseParallelGC "@$here/build/play/tests.args" -Dlog4j2.configurationFile="file:///$here/tools/launch/log4j2.xml" -Dscultech.test.part=$1 -Dscultech.test.parts=$tests \
    net.neoforged.devlaunch.Main net.neoforged.fml.startup.GameTestServer --tests 'scultech:*' --universe "$TEMP/scultech-gametest-$1" > "$log" 2>&1); code=$?
  { grep -oE "[0-9]+ GAME TESTS COMPLETE|LogTestReporter\]: .*failed at.*" $log | cut -c1-400
    grep -q "Test share $1 of $tests," $log || { echo "share $1 did not run"; tail -20 $log; }
    cat $dir/crash-reports/* 2>/dev/null | head -40; } > build/play/tests-$1.out
  return $code
}
photo() { # SCRIPT LANE
  local dir=build/play/visual-$2 log=$here/build/play/photo-$1.log start=$SECONDS code
  mkdir -p $dir; [ -f $dir/options.txt ] || cp run-visual/options.txt $dir/; sed -i s/syncChunkWrites:true/syncChunkWrites:false/ $dir/options.txt; rm -rf $dir/mods; cp -r run-visual/mods src/visualTest/run/. $dir/; [ -z "$MODS" ] || cp $MODS $dir/mods/
  rm -rf $dir/screenshots $dir/result.txt $dir/crash-reports "build/photos/$1"
  (cd $dir && timeout 200 "$JAVA_HOME/bin/java" -Xmx2G ${JVM--XX:TieredStopAtLevel=1 -XX:+UseParallelGC} "@$here/build/play/visual.args" -Dlog4j2.configurationFile="file:///$here/tools/launch/log4j2.xml" -Dscultech.visualtest.minutes=3 -Dscultech.visualtest.script=$1 \
    net.neoforged.devlaunch.Main net.neoforged.fml.startup.Client --version 26.4.1.5-beta --assetIndex 36 --assetsDir D:/Claude/gradle-home/caches/neoformruntime/assets --width 1280 --height 720 --username Dev > "$log" 2>&1); code=$?
  cp -r $dir/screenshots "build/photos/$1" 2>/dev/null
  { [ $code = 0 ] && echo "$1: passed, $((SECONDS - start)) s" || { echo "$1: FAILED ($code)"; cat $dir/result.txt 2>/dev/null || tail -15 $log; cat $dir/crash-reports/* 2>/dev/null | head -40; }; } > build/play/photo-$1.out
  return $code
}
rm -f build/play/*.out; rm -rf build/play/queue; mkdir -p build/play/queue
n=100; add() { echo "$*" > build/play/queue/$n; n=$((n + 1)); }
for s in "$@"; do add photo $s; done; for ((i = 0; i < tests; i++)); do add share $i; done
lane() { local job; for job in build/play/queue/???; do mv $job $job.$1 2>/dev/null || continue; set -- $1 $(cat $job.$1); if [ $2 = share ]; then share $3; else photo $3 $1; fi || echo "$3" >> build/play/failed.out; done; }
pids=(); for ((i = 0; i < games; i++)); do lane $i & pids+=($!); sleep 0.5; done; wait "${pids[@]}"
cat build/play/tests-*.out build/play/photo-*.out 2>/dev/null
bad=0; [ -f build/play/failed.out ] && bad=1
if [ $tests -gt 0 ]; then
  all=$(grep -ho "Test share .* of $tests, [0-9]* tests" build/play/tests-0.log | grep -o '[0-9]* tests' | cut -d' ' -f1)
  sum=0; for ((i = 0; i < tests; i++)); do ran=$(grep -o '[0-9]* GAME TESTS COMPLETE' build/play/tests-$i.log | cut -d' ' -f1); sum=$((sum + ${ran:-0})); done
  echo "$sum of ${all:-?} tests ran"; [ "$sum" = "$all" ] || bad=1
fi
[ $bad = 0 ] && echo "ALL PASSED, $SECONDS s" || echo "FAILED, $SECONDS s"
exit $bad
