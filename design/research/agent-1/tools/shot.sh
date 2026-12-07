#!/bin/bash
# shot.sh NAME X Y Z YAW PITCH  -> teleports the spectator camera and screenshots into shots/NAME.png
cd "$(dirname "$0")/.."
python3 -I tools/rcon.py "tp Wanderer $2 $3 $4 $5 $6" </dev/null >/dev/null
sleep ${WAIT:-3}
dwm -e br1 screenshot -o shots/$1.png >/dev/null && echo shots/$1.png
