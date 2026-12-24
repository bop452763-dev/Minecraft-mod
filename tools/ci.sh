#!/usr/bin/env bash
# Builds the mod, runs the in-game test and writes a report into out/.
mkdir -p out
./gradlew build --stacktrace > out/build.log 2>&1
status=$?
echo "$status" > out/status.txt
tail -100 out/build.log
if [ -f tools/probe.sh ]; then bash tools/probe.sh > out/probe.log 2>&1 || true; fi
[ "$status" = 0 ] || exit "$status"
cp build/libs/*.jar out/

# Software OpenGL/Vulkan so the game can open a window without a graphics card.
{
  sudo apt-get update -qq
  sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 mesa-vulkan-drivers libvulkan1 mesa-utils
} > out/apt.log 2>&1
xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX" glxinfo -B > out/glxinfo.log 2>&1

timeout 900 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX" ./gradlew runClientGameTest --stacktrace > out/gametest.log 2>&1
test_status=$?
echo "$test_status" > out/gametest-status.txt
grep -E "warfare-test|FAIL|Exception|ERROR|WARN.*warfare" out/gametest.log | head -100
mkdir -p out/shots
find build/run -path '*screenshots*' -name '*.png' -exec cp {} out/shots/ \;
exit $test_status
