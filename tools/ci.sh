#!/usr/bin/env bash
# Builds the mod and writes a report into out/ for debugging.
mkdir -p out
./gradlew build --stacktrace > out/build.log 2>&1
status=$?
echo "$status" > out/status.txt
tail -200 out/build.log
if [ -f tools/probe.sh ]; then bash tools/probe.sh > out/probe.log 2>&1 || true; fi
if [ "$status" = 0 ]; then cp build/libs/*.jar out/; fi
exit $status
