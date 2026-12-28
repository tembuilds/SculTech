#!/usr/bin/env bash
# Runs all game tests in one headless server, about 45 s. Usage: bash tests.sh
# Not split over several servers: their Gradle runs overwrite each other's build/moddev/gameTestServerRunVmArgs.txt, so two of them could
# get the same share and a third share would silently never run.
cd "$(dirname "$0")" || exit 1
GAME_LOCK=/d/Claude/scultech-work/tests0.lock bash game.sh runGameTestServer run-tests 300 build/tests.log; code=$?
grep -E 'GAME TESTS COMPLETE|required tests|failed!|passed|LogTestReporter' build/tests.log | cut -c1-400 | tail -60
exit $code
