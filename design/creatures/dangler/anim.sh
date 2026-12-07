#!/bin/sh
# Dangler animation renders in the lit room: a `render ticks` sheet and a `render gif` per animation.
#   anim.sh OUTDIR       (CUBE_SOCKET set, cube on PATH)
# idle: from the front, walking toward it; reach, retract_grab, retract and lower: three-quarter side view, so the
# lurch toward the player and the moves through the hole show.
set -e
D=$(cd "$(dirname "$0")" && pwd)
OUT=${1:-/tmp/dangler}
S="$D/../tools/stage.py"
one() {  # ANIM CAMPOS LOOKAT FROM TO STEP
  python3 "$S" setup "scene entity 0 1 -5 backrooms:dangler --anim $1"
  echo "scene add 0 4 -5 block backrooms:missing_ceiling_tile"
  echo "camera pos $2"; echo "camera lookat $3"
  echo "render ticks $OUT/anim-$1-ticks.png --from $4 --to $5 --step $6 --cell 320x400 --cols 6"
  echo "render gif $OUT/anim-$1.gif 480 540 --from $4 --to $5 --step 1"
}
{
  one idle "0 2.12 -1.5" "0 2.0 -5" 0 80 8
  one reach "-2.6 2.12 -2.2" "0 1.9 -5" 0 22 2
  one retract_grab "-2.6 2.12 -2.2" "0 2.2 -5" 0 26 2
  one retract "-2.6 2.12 -2.2" "0 2.2 -5" 0 26 2
  one lower "-2.6 2.12 -2.2" "0 2.2 -5" 0 32 2
} | cube batch
