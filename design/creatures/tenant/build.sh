#!/bin/sh
# Rebuilds the Tenant from scratch: model + animations, box-UV layout, skin and eye glow, then every render.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-tenant.sock cube serve --headless --project <repo>/src/main/resources
#   sh build.sh [OUT_DIR]      (renders go to OUT_DIR, default this directory)
set -e
cd "$(dirname "$0")"
python3 model.py | cube entity set backrooms:tenant >/dev/null
cube entity uvpack backrooms:tenant >/dev/null
python3 paint.py
python3 renders.py "${1:-.}" | cube batch | grep -v '^ok' || true
