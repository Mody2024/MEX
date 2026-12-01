#!/bin/bash
# Trigger the MEX CI build for the current branch and print result + errors.
set -u
cd "$(dirname "$0")/.."
BRANCH=$(git rev-parse --abbrev-ref HEAD)
gh workflow run build.yml --ref "$BRANCH" >/dev/null 2>&1 || { echo "dispatch failed"; exit 1; }
sleep 8
RID=$(gh run list --limit 1 --branch "$BRANCH" --json databaseId --jq '.[0].databaseId')
echo "run: $RID"
for i in $(seq 1 120); do
  ST=$(gh run view "$RID" --json status,conclusion --jq '.status')
  [ "$ST" = "completed" ] && break
  sleep 10
done
CONC=$(gh run view "$RID" --json conclusion --jq '.conclusion')
echo "conclusion: $CONC"
if [ "$CONC" != "success" ]; then
  gh run view "$RID" --log 2>/dev/null | grep -E "error:|error;|warning: \[deprecation\]|FAILURE:|Caused by|What went wrong|> Task .* FAILED" | grep -v "^$" | head -60
fi
