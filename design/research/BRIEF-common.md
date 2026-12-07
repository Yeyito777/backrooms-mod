## Environment notes (identical for both agents in this experiment)

- Machine: whale (Linux, busy: load ~40, be patient with builds/launches). Minecraft Java 26.3 assets/jars are cached
  under ~/.gradle/caches/fabric-loom/26.3/ (client jar, merged jar); Fabric loom works offline-ish there.
  Mojang JRE: ~/.cache/lc5/mojang-jre/jre. System java is 26.
- How you get your blocks into the game is your call (resource pack overriding vanilla blocks, a small Fabric mod
  adding new blocks, etc.). A reference Fabric 26.3 dev setup that launches a client with `./gradlew runClient`
  exists at ~/Workspace/active-development/little-chemistry — READ ONLY, do not build, edit or run it; copy what
  you need into your own directory.
- Run every GUI program in your own nested X environment: `dwm start <your-env-name>` then `dwm -e <name> ...`
  (`dwm -h`). Never on the host display. `dwm -e NAME screenshot -o FILE` takes screenshots.
  In-game input: `dwm -e NAME key ...`/`type`; for in-world clicks with a captured mouse use
  `DISPLAY=:N xdotool click 3` (dwm click moves the pointer and spins the camera).
  A single-player creative world (or a local offline server you start yourself, on a port nobody else uses) is fine.
- Do NOT touch: the public Little Chemistry server/unit, ports 25565-25584, the owner's Mac, or other agents' dirs.
- Kill only processes you started (record PIDs). Stop your dwm env when done.
