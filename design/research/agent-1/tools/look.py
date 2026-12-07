#!/usr/bin/env python3
"""look.py NAME EX EY EZ TX TY TZ: spectator eye at E looking at T (block coords; +0.5 for centres), then screenshot."""
import sys, math, subprocess, time, os
name, ex, ey, ez, tx, ty, tz = sys.argv[1], *map(float, sys.argv[2:8])
dx, dy, dz = tx - ex, ty - ey, tz - ez
yaw = math.degrees(math.atan2(-dx, dz))
pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
subprocess.run(["python3", "-I", f"{root}/tools/rcon.py", f"tp Wanderer {ex:.3f} {ey - 1.62:.3f} {ez:.3f} {yaw:.1f} {pitch:.1f}"],
               stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, check=True)
time.sleep(float(os.environ.get("WAIT", "2.5")))
subprocess.run(["dwm", "-e", "br1", "screenshot", "-o", f"{root}/shots/{name}.png"], stdout=subprocess.DEVNULL, check=True)
print(f"shots/{name}.png")
