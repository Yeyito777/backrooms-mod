#!/bin/bash
# usage: cmd.sh "command without slash" ...  — runs each chat command in env br2
for c in "$@"; do
  dwm -e br2 key slash >/dev/null; sleep 1.2
  printf '%s' "$c" | dwm -e br2 type >/dev/null; sleep 0.3
  dwm -e br2 key Return >/dev/null; sleep 1.5
done
