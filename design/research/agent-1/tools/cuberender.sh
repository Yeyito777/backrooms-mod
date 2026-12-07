#!/bin/bash
# cuberender.sh OUT.png "block STATE..." [yaw pitch dist]  -> renders one view with cube
export CUBE_SOCKET=/tmp/cube-agent1.sock
C=/home/yeyito/Workspace/exocortex/helper-tools/cube/cube
out=$1; shift; spec=$1; shift
$C show $spec >/dev/null || exit 1
$C camera orbit ${1:-35} ${2:--25} ${3:-2.4} >/dev/null
$C render "$out" 400 400 >/dev/null
