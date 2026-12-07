#!/bin/sh
# Regenerate every batch-D sprite, then sheet.png and hotbar.png.
cd "$(dirname "$0")" && python3 tools.py && python3 round.py && python3 metal.py && python3 flat.py && python3 sheet.py
