#!/usr/bin/env bash
# Force-pushes out/ to the ci-report branch.
src=$(git rev-parse HEAD)
cd out || exit 0
echo "$src" > commit.txt
git init -q
git config user.name ci
git config user.email ci@users.noreply.github.com
git checkout -q -b ci-report
git add -A
git commit -qm "report for $src"
git push -qf "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" ci-report
