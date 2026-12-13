#!/usr/bin/env bash
# Prints the version of the next publication: 2.0.0 first, then one patch above
# the highest published tag. Needs the repository tags (full checkout).

set -euo pipefail

FIRST_VERSION="2.0.0"

latest="$(git tag --list 'v*' |
    sed -nE 's/^v([0-9]+\.[0-9]+\.[0-9]+)$/\1/p' |
    sort -V |
    tail -n1)"

if [[ -z "$latest" || "$(printf '%s\n%s\n' "$latest" "$FIRST_VERSION" | sort -V | tail -n1)" != "$latest" ]]; then
    echo "$FIRST_VERSION"
else
    IFS='.' read -r major minor patch <<<"$latest"
    echo "$major.$minor.$((patch + 1))"
fi
