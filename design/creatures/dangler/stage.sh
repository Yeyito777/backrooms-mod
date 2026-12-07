#!/bin/sh
# Dangler stage renders: tools/stage.py room + a missing ceiling tile above each Dangler.
#   stage.sh OUTDIR [ANIM [TIME]]      (CUBE_SOCKET set, cube on PATH)
# Lit spot 0 1 -5 (under the lights), dim spot -3 1 -10 (back of the room), far spot 0 1 -18 (unlit corridor).
set -e
D=$(cd "$(dirname "$0")" && pwd)
OUT=${1:-/tmp/dangler}
ANIM=${2:-idle}
T=${3:-0}
S="$D/../tools/stage.py"
{
  python3 "$S" setup "scene entity 0 1 -5 backrooms:dangler --anim $ANIM --time $T" \
                     "scene entity -3 1 -10 backrooms:dangler --anim $ANIM --time $T"
  echo "scene add 0 4 -5 model backrooms:block/broken_ceiling_tile_missing"
  echo "scene add -3 4 -10 model backrooms:block/broken_ceiling_tile_missing"
  python3 "$S" views "$OUT/stage" lit,dim,side
  # walking toward the lit one: 2.5 blocks short of it
  echo "camera pos 0.3 2.12 -2.5"; echo "camera lookat 0 1.9 -5"; echo "render $OUT/stage-lit-near.png 960 540"
  # the dim one from the middle of the room
  echo "camera pos -1 2.12 -6"; echo "camera lookat -3 1.8 -10"; echo "render $OUT/stage-dim-near.png 960 540"
  # standing just in front of it, looking straight up into the hole
  echo "camera pos 0 2.12 -4.3"; echo "camera lookat 0 4 -5.05"; echo "render $OUT/stage-up.png 960 540"
  echo "camera pos -3 2.12 -9.3"; echo "camera lookat -3 4 -10.05"; echo "render $OUT/stage-up-dim.png 960 540"
  # in the unlit corridor, met down the dark
  python3 "$S" setup "scene entity 0 1 -18 backrooms:dangler --anim $ANIM --time $T"
  echo "scene add 0 4 -18 model backrooms:block/broken_ceiling_tile_missing"
  python3 "$S" views "$OUT/stage" far
  echo "camera pos 0 2.12 -11"; echo "camera lookat 0 1.9 -18"; echo "render $OUT/stage-far-near.png 960 540"
  # caught: the reach's end pose seen by the player it grabs
  python3 "$S" setup "scene entity 0 1 -5 backrooms:dangler --anim reach --time 1.0"
  echo "scene add 0 4 -5 model backrooms:block/broken_ceiling_tile_missing"
  echo "camera pos 0.4 2.12 -1.6"; echo "camera lookat 0 2.5 -5"; echo "render $OUT/stage-grab.png 960 540"
} | cube batch
