#!/usr/bin/env bash
# Prints the signatures of the classes named in tools/probe-classes.txt (simple names, one per line).
jars=$(find "$HOME/.gradle" .gradle build -name '*.jar' 2>/dev/null | grep -E 'minecraft|fabric' | grep -v sources)
classpath=$(echo "$jars" | tr '\n' ':')
for jar in $jars; do unzip -Z1 "$jar" 2>/dev/null; done | grep '\.class$' | sort -u > /tmp/classes.txt
while read -r name; do
  grep -E "(^|/)$(printf '%s' "$name" | sed 's/\$/\\$/g')\.class$" /tmp/classes.txt | head -3 | sed 's/\.class$//; s#/#.#g' | while read -r full; do
    javap -classpath "$classpath" "$full" | grep -v '^Compiled from' | sed 's/^/API: /'
  done
done < tools/probe-classes.txt
