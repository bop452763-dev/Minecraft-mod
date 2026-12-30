#!/usr/bin/env bash
# Builds the mod, runs the in-game test and writes a report into out/.
mkdir -p out
# The test sources are compiled here too, so that their mistakes show up in a minute and not after the slow part.
./gradlew build compileGametestJava --stacktrace > out/build.log 2>&1
status=$?
echo "$status" > out/status.txt
tail -100 out/build.log
[ "$status" = 0 ] || grep -E -A4 "\.java:[0-9]+: error" out/build.log | head -60
# TEMPORARY: look at signatures even when the build fails.
if [ -f tools/probe-classes.txt ]; then bash tools/probe.sh; exit "$status"; fi
[ "$status" = 0 ] || exit "$status"
cp build/libs/*.jar out/

# A look at the game's own classes, only when asked for.
if [ -f tools/probe-classes.txt ]; then
  bash tools/probe.sh
  exit 0
fi

# Fast geometry checks catch sealed rooms, obstructed spawns and invalid worldgen limits.
python3 -m pip install -q --break-system-packages numpy pillow > out/python-deps.log 2>&1 || {
  cat out/python-deps.log
  exit 1
}
python3 -m unittest discover -s tools -p 'test_*.py' -v > out/structure-unit.log 2>&1
unit_status=$?
cat out/structure-unit.log
[ "$unit_status" = 0 ] || exit "$unit_status"

# Software OpenGL/Vulkan so the game can open a window without a graphics card.
{
  sudo apt-get update -qq
  sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 mesa-vulkan-drivers libvulkan1 mesa-utils
} > out/apt.log 2>&1
xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX" glxinfo -B > out/glxinfo.log 2>&1

env -u WARFARE_MODEL_GALLERY_ONLY -u WARFARE_MODEL_BENCHMARK_ONLY timeout 2100 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX" ./gradlew runClientGameTest --stacktrace > out/gametest.log 2>&1
test_status=$?
echo "$test_status" > out/gametest-status.txt
# Failures and measurements first: the thousands of passed checks are only counted, so they cannot push these out.
echo "game test status $test_status, passed checks: $(grep -cE '\] PASS ' out/gametest.log)"
grep -E "\] FAIL|warfare-test\] ore |does not exist|Missing (textures|model)|Unable to load model" out/gametest.log | head -60
grep -E "Exception|ERROR|WARN.*warfare|Unable to play" out/gametest.log | grep -vE "flite|OpenAL|Realms|GLX" | head -40
[ "$test_status" = 0 ] || { grep -E -m1 -A25 "AssertionError|FormattedException|What went wrong" out/gametest.log; tail -15 out/gametest.log; }
mkdir -p out/shots
find build/run -path '*screenshots*' -name '*.png' -exec cp {} out/shots/ \;
# A small overview of the animation frames, printed into the log so it can be read without downloading files.
python3 tools/sheet.py out/shots anim_ > out/sheet.txt 2>&1
cat out/sheet.txt
python3 tools/sheet.py out/shots new_ PICS: > out/pics.txt 2>&1
cat out/pics.txt
python3 tools/sheet.py out/shots new_ore OREIMG: 640 > out/ores.txt 2>&1
cat out/ores.txt
python3 tools/sheet.py out/shots new_dev DEVIMG: 480 > out/devices.txt 2>&1
cat out/devices.txt
exit $test_status
