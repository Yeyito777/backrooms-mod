# Testing

Two kinds of tests. Anything that doesn't need a picture, a screen or the mouse belongs in the headless tests:
they take seconds and need no display. The in-game QA is for what a player sees and does.

## In-game QA (scripts/qa)

A real Minecraft client runs the walkthrough in `src/gametest` on a nested X display and takes screenshots.

```
scripts/qa codex                     # one mode
scripts/qa custodian,codex,drops     # several in one client
scripts/qa -j 4                      # every mode, 4 clients sharing one queue (the full run)
scripts/qa -j 2 creatures,codex,drops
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

### What to run when

- While working: your own mode(s), e.g. `scripts/qa custodian`.
- Before pushing: your modes plus the modes your change touches, in one run (`scripts/qa custodian,codex,drops`),
  and the headless tests.
- Shared code (Codex, health, items, the QA runner itself): the full run, `scripts/qa -j 4`.
