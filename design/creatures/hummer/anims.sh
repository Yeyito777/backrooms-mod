#!/bin/sh
# Animation renders for the Hummer: a ticks sheet and a GIF per animation (cube server on $CUBE_SOCKET).
# fly and hover: the model alone, seen from below and behind as a player under it would; rest: on a ceiling tile
# beside a light, seen from below (the rest pose is upside down).
D=$(cd "$(dirname "$0")" && pwd)
cube batch <<EOT
scene clear
scene entity clear
show entity backrooms:hummer --anim fly
grid off
light off
bg #c8c4b8
camera fov 70
camera orbit 150 -25 0.95
anim pause
render ticks $D/anim-fly-ticks.png --from 0 --to 4 --step 0.5 --cell 300x240 --cols 9
render gif $D/anim-fly.gif 400 320 --from 0 --to 4 --step 0.25
show entity backrooms:hummer --anim hover
camera orbit 150 -25 0.95
render ticks $D/anim-hover-ticks.png --from 0 --to 24 --step 2 --cell 300x240 --cols 7
render gif $D/anim-hover.gif 400 320 --from 0 --to 24 --step 0.5
scene fill -1 4 -1 1 4 1 block backrooms:ceiling_tile
scene add 1 4 0 block backrooms:fluorescent_light --light 15
scene entity 0 3.6875 0 backrooms:hummer --anim rest --yaw 200
show scene
light on
light sky 0
light gamma 0.5
bg #000000
camera fov 50
camera pos 0.7 2.35 1.0
camera lookat 0 3.5 0
render ticks $D/anim-rest-ticks.png --from 58 --to 70 --step 2 --cell 300x240 --cols 7
render ticks $D/anim-rest-ticks-wings.png --from 128 --to 140 --step 2 --cell 300x240 --cols 7
render gif $D/anim-rest.gif 400 320 --from 0 --to 160 --step 1
EOT
