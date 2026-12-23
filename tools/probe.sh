#!/usr/bin/env bash
# Records API signatures of the game classes the mod uses.
jars=$(find . "$HOME/.gradle/caches/fabric-loom" -name '*.jar' 2>/dev/null | grep -E '/minecraft[^/]*\.jar$' | grep -v sources | sort -u)
echo "$jars" > out/jars.txt
cp_=$(echo "$jars" | tr '\n' ':')
for j in $jars; do unzip -Z1 "$j" | grep '\.class$'; done | sed 's/\.class$//' | sort -u > out/classes.txt
: > out/api.txt
for name in $(cat tools/probe-classes.txt); do
  fq=$(grep -E "^(net|com/mojang)/(.*/)?$(printf '%s' "$name" | sed 's/\$/\\$/g')\$" out/classes.txt | head -3)
  if [ -z "$fq" ]; then echo "### MISSING $name" >> out/api.txt; continue; fi
  for c in $fq; do echo "### $c" >> out/api.txt; javap -protected -classpath "$cp_" "${c//\//.}" >> out/api.txt 2>&1; done
done
mkdir -p out/samples
for f in data/minecraft/recipe/crossbow.json data/minecraft/loot_table/chests/simple_dungeon.json data/minecraft/worldgen/structure/pillager_outpost.json data/minecraft/worldgen/structure_set/pillager_outposts.json data/minecraft/worldgen/template_pool/pillager_outpost/base_plates.json data/minecraft/damage_type/arrow.json assets/minecraft/items/bow.json assets/minecraft/items/crossbow.json assets/minecraft/equipment/iron.json assets/minecraft/particles/smoke.json version.json; do
  for j in $jars; do unzip -p "$j" "$f" > "out/samples/$(echo $f | tr / _)" 2>/dev/null && break; done
done
for j in $jars; do unzip -Z1 "$j" | grep -E '^(assets/minecraft/textures/entity/(equipment|player/wide)|data/minecraft/loot_table/chests)/'; done | sort -u > out/files.txt
: > out/private.txt
for name in $(cat tools/probe-private.txt); do
  for c in $(grep -E "^(net|com/mojang)/(.*/)?$name\$" out/classes.txt | head -3); do
    echo "### $c" >> out/private.txt; javap -p -s -classpath "$cp_" "${c//\//.}" >> out/private.txt 2>&1
  done
done
