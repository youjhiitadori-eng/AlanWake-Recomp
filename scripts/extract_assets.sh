#!/usr/bin/env bash
set -euo pipefail
src="${1:?Provide legal game directory}"
dst="${2:?Provide export directory}"
test -d "$src"
mkdir -p "$dst"
echo 'Asset import not implemented. No files copied.'
