#!/bin/sh
# Rebuilds the ShelfCrawler from scratch: model + animations, box-UV layout, skin and spawn egg, then the
# Java model classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
python3 model.py | cube entity set backrooms:shelf_crawler >/dev/null
cube entity uvpack backrooms:shelf_crawler >/dev/null
python3 paint.py
cube entity export backrooms:shelf_crawler --package com.yeyito.backrooms.client.entity.shelf_crawler --dir "$(cd ../../.. && pwd)/src/client/java"
