#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
rm -rf "$DIR/out"
mkdir -p "$DIR/out"
javac -Xlint:all -d "$DIR/out" \
  "$DIR/src/common/"*.java \
  "$DIR/src/srv1/"*.java \
  "$DIR/src/srv2/"*.java \
  "$DIR/src/srv3/"*.java \
  "$DIR/src/client/"*.java
echo "Compiled cleanly into $DIR/out"
