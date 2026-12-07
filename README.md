# Backrooms

A Fabric mod for Minecraft 26.3 (Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Java 25).

- `src/main` — common code (mod id `backrooms`, package `com.yeyito.backrooms`).
- `src/client` — client-only code (screens, HUD, rendering); Loom split source sets.
- `design/` — UI design: approved decisions in `design/README.md`, mockups, and the Python tools that render them.
  `design/research/` holds the earlier block and level modelling rounds.

Design images and videos are stored with Git LFS (`git lfs install` before cloning).

MIT licensed (see `LICENSE`).

## Build

```
./gradlew build      # jar in build/libs/
./gradlew runClient  # dev client in run/client
```
