# Testing

Two kinds of tests. Anything that doesn't need a picture, a screen or the mouse belongs in the headless tests:
they take seconds and need no display. The in-game QA is for what a player sees and does.

## In-game QA (scripts/qa)

A real Minecraft client runs the walkthrough in `src/gametest` on a nested X display and takes screenshots.

```
scripts/qa codex                     # one mode
scripts/qa custodian,codex,loop     # several in one client
scripts/qa -j 4                      # every mode, 4 clients sharing one queue (the full run)
scripts/qa -j 2 creatures,codex,loop
```

- It builds with Gradle (`qaLaunch`, about a second when nothing changed), then starts the client JVM directly,
  one game directory (`build/run/qaN`) and one nested display (`dwm` env `qa-<worktree>-N`) per client. It starts
  and stops those displays itself; `scripts/qa :5 codex` uses an existing display for a single client.
- Slots: at most `QA_SLOTS` (4) clients run on the machine at once, across every worktree and agent
  (`/tmp/backrooms-qa-slotN.lock`). A client waits for a free slot; with `-j N` the queue keeps moving with
  however many slots are free.
- Output: `build/qa/*.png`, `build/qa-log.txt` (all clients' logs; per client in `build/qa-logs/`), and a summary:
  each mode's time and result (`ok`, `FAIL n`, `CRASH ...`), failed checks, `QA OK` / `QA FAILED` and the exit code.
  A mode that crashes is reported and the client goes on with the next one.
- Times per mode are kept in `~/.cache/backrooms-qa-times`; a full run starts the slowest modes first.
- Never run a client on the host display, never `gradlew --stop` (other agents' builds share the daemon), never
  build in the main checkout when other agents are working (use a worktree).

### Modes

`BackroomsQa.MODES` is the list; `BackroomsQa.ALL` is what a full run covers. Each mode is self-contained and
must pass in any order after any other mode: saved worlds are cleared before each one, title-screen modes open
the worlds they need, world modes get a fresh world. Anything else a mode relies on (a server entry, an option,
the Codex file) it sets up itself. Parts of bigger modes are modes too (`items`, `moodles`, `knocker`). Each
creature id (`tenant`, `custodian`, ...) is a mode, and a full run runs them one by one (plus `lineup`) so the
clients share them; `creatures` runs them all in one world.

Adding one: write `FooQa.run(ctx, world)` with `ClickQa.check(cond, "foo: what")` lines, then one line in
`MODES` (`world("foo", FooQa::run);`) and its name in `ALL`. A new creature adds one line to
`CreaturesQa.EACH` instead; its id is then a mode and it runs inside `creatures`. Code that needs to know the
current mode reads `Qa.mode()` (null in a full run), not the environment.

Writing checks: poll with a timeout instead of waiting a fixed number of ticks; failing checks must fail fast,
never hang. Hide the HUD for clean screenshots and look at them.

### A real server (`remote`)

`BACKROOMS_QA_SERVER=127.0.0.1:25599 scripts/qa remote` (not in a full run) joins a dedicated server over the network:
wakes in Level 0, walks, opens a chest and a filing cabinet, every doll tab, then takes the nearest exit into Level 1.
`scripts/qa -j 2 remote,remote` is two players at once. Run the server yourself: the Fabric server launcher
(meta.fabricmc.net) in its own directory, `build/libs/backrooms-*.jar` and the fabric-api jar from the Gradle cache in
`mods/`, `online-mode=false` and `white-list=false` (26.3 servers start whitelisted) in server.properties, and
`op @a` on its console once the client has joined (the mode waits for op). Co-op rules with stand-in players are
headless: `scripts/test coop`. `scripts/qa -j 2 remotesleep,remotesleep` (same server, `difficulty=peaceful`) is two
real clients sleeping: alone at the normal pace, together in seconds.

### What to run when

- While working: your own mode(s), e.g. `scripts/qa custodian`.
- Before pushing: your modes plus the modes your change touches, in one run (`scripts/qa custodian,codex,loop`),
  and the headless tests.
- Shared code (Codex, health, items, the QA runner itself): the full run, `scripts/qa -j 4`.

## Headless tests (scripts/test)

Server game tests in `src/gametest/java/com/yeyito/backrooms/gametest/server`: a dedicated test server with the mod
and its dimensions, no client, no display, no QA slot. The whole suite takes about 40 s (build included) and can run
alongside anything, any number of worktrees at once.

```
scripts/test                 # everything
scripts/test drops           # tests whose name contains "drops" (spawn, natural, codex, shapes, level0, ...)
scripts/test --seed 12345    # another world seed (default 0); --random-seed picks one and prints it
```

- Prints `PASS|FAIL <check>` for every check and `PASS|FAIL <test>` per test, then `all passed in Ns` or
  `FAILED in Ns`; exits non-zero on any failure (2 when the filter matches nothing). Full log: `build/test-log.txt`.
- Under the hood: `./gradlew runGameTest -PtestFilter=backrooms-gametest:*<filter>* [-PtestSeed=N]`. Every run gets
  a fresh world (`build/run/gameTest/world` is deleted first) and exits without saving it. `build`/`check` don't run
  them.
- The test server is a flat overworld plus Level 0, 1 and 2 (`server/mixin/GameTestServerMixin` gives it the mod's
  dimensions); the tests work in the levels directly. One run per worktree at a time (they share `build/run/gameTest`).
- `Headless` makes the test server behave like a real one where the vanilla test server doesn't: it runs the levels'
  queued chunk tasks after every tick (the test server runs ticks back to back and would never run them, so chunks
  never finished becoming entity-ticking), and a stand-in player says it has loaded (else it can't be hurt) and takes
  its chunk tickets along wherever it goes (a client's movement packets would). `SpawnTests.freshChunks` guards the
  harness itself.
- Seeds: run `scripts/test --seed N` for a few seeds after changing generation or spawning; seeds 0-7 pass.
- The Level 1 play-through, `scripts/test playthrough` (a few minutes; skipped unless named): 12 scripted first-timers
  play from the arrival to the freight lift; run it on a few seeds after changing Level 1's loot, spawning, light or
  layout. Timelines in `build/playthrough/`; what it measures and the tuning so far in
  `design/levels/level1/PLAYTHROUGH.md`. `scripts/qa playthrough` plays one in a real client with screenshots.

### Hitbox audit (shapes vs models)

Blocks must stop a player where they are drawn. `scripts/test hitbox` (HitboxDumpTests) writes `build/shapes.jsonl`:
every registered block state, vanilla and ours, with its collision and outline boxes in pixels, taken for a survival
player standing in the block (what a player bumps into), and whether the block is tagged `backrooms:walk_through` or
`backrooms:solid_by_design`.
cube compares them with the models (run your own server, `cube -s SOCK serve --headless --project src/main/resources`):

```
scripts/test hitbox
cube -s SOCK shapes build/shapes.jsonl backrooms     # or: cube check backrooms --shapes build/shapes.jsonl
```

Target: 0 warnings. "walk into" is a part 4+ px thick with no collision: give the block a collision shape built from
its model's boxes, or, if it is meant to be passable (Level 0's thin walls, lamps out of reach), add it to
`data/backrooms/tags/block/walk_through.json` and say why in the commit. "invisible wall" (collision where nothing is
drawn) and the outline notes ask for shapes fitted to the model; a block that must stay solid anyway (rack cells: the
shelf crawler walks the rack tops) goes in `solid_by_design.json`, with the reason in the commit. `--thick 3` lists thinner wall-hugging parts (gauges, call buttons) for a judgement
call. Vanilla is clean (`cube ... shapes build/shapes.jsonl minecraft`); its deliberate cases are listed in cube.c.

### What belongs where

No picture, screen, mouse or key needed: headless. Generation against the layout (shapes, landmarks, loot,
censuses), spawn rules and their gates, natural spawning left to run, drop rates, loot tables, recipes and item
sources, the Codex's lists and logic, block behaviour a server can see (a keycard opens a door, the door shuts
again), creature behaviour read off server state. Screenshots, screens, HUD, sounds heard, client sync, input: the
in-game QA. Long waits (natural spawns, timers) are the best things to move: the test server runs ticks flat out.
When a check sits between two screenshots, move the check and keep in the client only the steps the pictures need
(TenantQa keeps two pictures; TenantTests checks the behaviour).

### Adding a test

1. A public class in `gametest/server` with public, non-static `void name(GameTestHelper helper)` methods annotated
   `@GameTest` (`net.fabricmc.fabric.api.gametest.v1.GameTest`). The test id is `backrooms-gametest:<class>_<method>`
   in snake case (`DropsTests.creatures` → `drops_tests_creatures`), which is what the filter matches.
2. Add the class to the `fabric-gametest` entrypoint list in `src/gametest/resources/fabric.mod.json`.
3. In the method: `Checks c = new Checks(helper);`, then `c.check(ok, "area: what")` for each check (all run; the
   test fails listing the failed ones) and `c.done()` at the end. `Headless` has the helpers: `level0(helper)`,
   `seed(helper)`, `playerAtSpawn(helper)` / `player0(helper, x, z, r)` (a survival player joined over an in-memory
   connection, ticked like a client's player; `Headless.leave(p)` when done), `loadChunks(level, x, z, r)`,
   `command(helper, "...")`. `Sites` holds layout searches shared with the client QA's.
4. Tests run in the same tick by default (no ticks pass): fine for anything you can call directly. For a test that
   needs ticks, give it `maxTicks` and drive it with `Steps` (`waitFor(maxTicks, condition, then)`, `idle(n)`,
   `then(...)`, `run(cleanup)`). Tests in one environment run side by side; one that changes game rules or needs
   the world to itself gets its own environment (`@GameTest(environment = "backrooms-gametest:foo")` with
   `src/gametest/resources/data/backrooms-gametest/test_environment/foo.json`, like `hummer_spawning.json`), and
   environments run one after another. Creature behaviour (a creature that reacts to whoever looks at it or is near)
   goes in `creature_behaviour`, so no other test's player wanders into it. Chunks you spawn into must be
   entity-ticking first: `waitFor` `level.isPositionEntityTicking(pos)` (TenantTests does).
5. Moving a check from the in-game QA: keep the assertion and its text, delete it from the client file with a one-line
   comment saying where it went, and run both.
