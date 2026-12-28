#!/usr/bin/env bash
# All game tests and the pictures of one script, side by side. Usage: bash side.sh SCRIPT
cd "$(dirname "$0")" || exit 1
JAVA_HOME="C:/Users/Admin/AppData/Roaming/PrismLauncher/java/java-runtime-epsilon" GRADLE_USER_HOME="D:/Claude/gradle-home" ./gradlew classes visualTestClasses -q > build/classes.out 2>&1 || { grep -A3 "error" build/classes.out; exit 1; }
bash tests.sh > build/t.out 2>&1 &
GAME_LOCK=/d/Claude/scultech-work/photo.lock bash photo.sh "$1" 200 > build/p.out 2>&1
wait
grep -vE '^\*|^>|Try|Run with|^$|went wrong|FAILURE|Execution failed' build/t.out | tail -30; tail -5 build/p.out
