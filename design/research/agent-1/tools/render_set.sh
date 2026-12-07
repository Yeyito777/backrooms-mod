#!/bin/bash
# Renders every pipe/fitting configuration from a given view: render_set.sh YAW PITCH DIST SUFFIX
cd "$(dirname "$0")/.."
P="backrooms:pipe"
n(){ echo "north=${1} south=${2} east=${3} west=${4} up=${5} down=${6} fitting=${7}"; }
r(){ tools/cuberender.sh renders/$1_$SUF.png "$2" $Y $PI $D || echo "FAIL $1"; }
Y=$1; PI=$2; D=$3; SUF=$4
r straight "block $P $(n pipe pipe none none none none false)"
r elbow "block $P $(n pipe none pipe none none none true)"
r elbow_up "block $P $(n pipe none none none pipe none true)"
r tee "block $P $(n pipe pipe pipe none none none true)"
r tee_down "block $P $(n pipe pipe none none none pipe true)"
r cross "block $P $(n pipe pipe pipe pipe none none true)"
r six "block $P $(n pipe pipe pipe pipe pipe pipe true)"
r wall_end "block $P $(n wall pipe none none none none false)"
r dead_end "block $P $(n pipe none none none none none true)"
r leak "block backrooms:leaking_pipe $(n none none pipe pipe none none true)"
r valve "block backrooms:valve axis=z facing=up"
r valve_wall "block backrooms:valve axis=x facing=north"
r gauge "block backrooms:pressure_gauge axis=z facing=up"
r gauge_wall "block backrooms:pressure_gauge axis=z facing=east"
r troffer "block backrooms:fluorescent_light"
