#!/bin/sh
# Stage renders for the Hummer (needs a cube server on $CUBE_SOCKET with the mod's resources as the project).
# Scene coordinates are stage.py's: entity Y 1 stands on the carpet, the ceiling's underside is at entity Y 4,
# so a resting Hummer goes at Y 4 - 0.3125 = 3.6875. Cameras use cube's internal space (floor top 0.5, ceiling 3.5).
set -e
D=$(cd "$(dirname "$0")" && pwd)
S="$D/../tools/stage.py"
PYTHONDONTWRITEBYTECODE=1 python3 "$S" setup \
  "scene entity 2.45 3.35 -5.55 backrooms:hummer --anim hover --time 0.0 --yaw 40" \
  "scene entity 3.55 3.2 -6.45 backrooms:hummer --anim fly --time 0.07 --yaw 200" \
  "scene entity 3.25 3.5 -6.95 backrooms:hummer --anim hover --time 0.5 --yaw 290" \
  "scene entity -2.55 3.4 -1.45 backrooms:hummer --anim hover --time 0.8 --yaw 120" \
  "scene entity -3.45 3.25 -0.6 backrooms:hummer --anim fly --time 0.02 --yaw 300" \
  "scene entity -2 3.6875 -6.2 backrooms:hummer --anim rest --yaw 70" \
  "scene entity 2 3.6875 -0.7 backrooms:hummer --anim rest --yaw 160" \
  "scene entity -1 3.6875 -18 backrooms:hummer --anim rest --yaw 20" \
  | cube batch >/dev/null
python3 "$S" views "$D/stage" lit,side,dim,far | cube batch >/dev/null
cube batch >/dev/null <<EOT
camera pos 1.2 2.12 -3.2
camera lookat 3 3.35 -6.2
render $D/stage-up.png 960 540
camera pos -1.2 2.12 -4.4
camera lookat -2 3.45 -6.2
render $D/stage-rest.png 960 540
camera pos 0 2.12 0
camera lookat 0 2.9 -5
render $D/stage-look.png 960 540
EOT
echo done
