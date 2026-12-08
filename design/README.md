# Backrooms mod — UI design

Mockups render in-game-accurate Minecraft GUI (vanilla 26.3 font, slots, tooltip frame, GUI scale 3) from `tools/`.
`research/` holds the earlier block/level modelling rounds (briefs, agent builds, screenshots); some mockups use its
screenshots as backgrounds.

## Decisions
- **Item rarity: A "Loot Tint"** (chosen Dec 7 2026) — `rarity/rarity-A-loot-tint.png`.
  Tiers common → uncommon → rare → epic → legendary → mythical; colours #FFFFFF/#5ED84E/#459CFF/#B25BFF/#FF9B1C/#FF366A.
  Common = vanilla (no slot tint, white name, plain tooltip; the plain tooltip has the dark panel frame since the UI finish). Others: slot fills with the tier colour from the bottom,
  tooltip frame in the tier colour, "<Tier> Item" line under the name, divider; legendary+ add corner studs.
  Rejected alternatives in `rarity/alternatives/`.
- **World rarity (Dec 8 2026)** — `rarity/WORLD.md`: the same six tiers for generated features, by how far apart they
  generate (one per N blocks); places show in the Codex with the creatures' sightings words, never loot colours.

- **Inventory UI: Paper Doll v2 — APPROVED as the inventory design (Dec 7 2026)** — `inventory/paper-doll/` (v1 in `paper-doll/v1/`).
  **Lighting states (Dec 7 2026, approved):** one design whose colours follow the light where the player stands.
  Regular light = `paper-doll/*.png` (warm spot on the doll, world visible behind). Low light =
  `paper-doll/low-light/*.png`: world nearly black like the title screen, one soft overhead light on the doll fading
  toward the feet, panel/slots/tabs pure black, gold and text dimmed. Palettes in `LIGHTS` in `tools/pdoll.py`.
  Player model stands in the world on the left with gear slots around it (armor left; offhand, light, backpack, charm
  right). No crafting grid, no recipe book. Right side is one dark Diablo / Path of Exile panel (near-black, no brown
  tint, gold accents only) with icon tabs. Rule from v2: keep tabs sparse, no headers / counters / meta lines.
  - bundle = Inventory: main inventory 13 x 3 (39 slots, fills the panel width); hotbar stays 9, centred below.
  - clock = Health: Blood and Sanity orbs with heart / pressure / oxygen / consciousness between, hunger / thirst /
    fatigue / warmth bars, then free space. Injuries are shown on the doll, not in text (Casualties: Unknown style):
    big icons over the hurt limb (broken bone, bleeding, rot) and a dire-looking limb (soaked, sagging out of its
    socket, dripping into a pool) without spelling out details.
  - compass = Level: level number + name, explored map, exits.
  - book = Codex: Items / Entities / Places / Levels / Notes, found grid, selected entry (portrait, name, danger, description;
    places show an in-game picture of the place, 5:3, and their sightings line).
  Rejected layouts in `inventory/alternatives/`.
- **Title screen UI: APPROVED (Dec 7 2026)** — `titlescreen/menus/`. Last Light without a title: black screen, one
  fluorescent-lit room on the right that flickers and cuts out once per loop, Minecraft pixel font, no logo, no
  splash, no tagline. Main menu is a text list; Singleplayer / Multiplayer / Options drill down to the right as text
  columns (parent column dims, picked item stays lit, hovered item gets the dash); room dimmed behind Options.
  Rule behind it: one idea and one moving thing per screen, mostly black.
  Worlds and servers keep their sub-line's space even when not hovered (Dec 7, mouse fix): expanding only the
  hovered row moved the rows below it out from under the cursor. The sub-line text still shows on hover only.
  Backdrop (owner Dec 7: replaced the smooth-shaded room, no deep vignette, not so dim): a Level 0 maze chunk in the
  cube-made blocks (`research/agent-3`), rendered by cube with in-game block light; menu corner on the left a bit
  darker, a light falloff at the left edge only. `tools/gen_title_room.py` rebuilds it.
  - Screen 0, first-launch brightness calibration: REMOVED (owner Dec 7 2026: drop the whole screen; brightness stays
    in Options > Video). The design (pixel Burning Ship, 14 notches) is archived in `titlescreen/menus/0-brightness`
    and `titlescreen/menus/brightness/`.
  Earlier rounds: `titlescreen/round1/` (did too much), round 2 concepts D-G in `titlescreen/`.
- **HUD: B "Dark hotbar" — APPROVED (Dec 7 2026)** — `hud/B-dark-hotbar.png`. Vanilla layout, sizes, hearts and hunger
  sprites (hearts always in the hardcore look, owner Dec 7: one life); the hotbar takes the inventory panel style (black, gold border, gold selection with corner studs) and shows
  the Loot Tint rarity in its slots; sanity is a thin purple bar in the XP bar's place (no XP); a thirst row of water
  drops sits over hunger (where air bubbles go). Rejected A (vanilla + thirst, sanity as a view effect) and C (blood
  drops, rows hide while full) are in `hud/alternatives/` with the side-by-side strip.
- **Pause menu: P1 "Dim" overlay — APPROVED (Dec 7 2026)** — `pause/` (`1-pause.png`, `2-options.png`, `pause.mp4`).
  Works like vanilla's: an overlay on whatever is happening (world keeps running underneath in multiplayer, HUD stays
  under it). The overlay drains colour and darkens the frame to the title screen's level, a bit more behind the list,
  and goes deeper when Options opens. Title-screen text list (Back to Game, Options, Open to LAN, gap, Save and Quit)
  at the main menu's spot; Options drills down to the right with the same columns as the title screen.
  Rejected framings (frozen-frame P1, P2 Last light, P3 Still) in `pause/alternatives/`.
- **Death screen — APPROVED (Dec 7 2026)** — `death/death.mp4` + `death/death.png` (key frames). No respawning
  in this mod. The camera does not move (a drop/roll needed a zoom that looked goofy); the whole view dims while the ceiling light flickers, into full
  black; then the cause of death ("You bled out.", 2x pixel font), then Spectate / Title Screen as the title-screen
  text list. First round (D1 Cut, D2 red overlay, D3 Last light, all with Respawn) in `death/alternatives/`.
- **Loading between the menus and the game (owner Dec 7: no vanilla loading screens, look like the mod)**: Reading
  world data / Saving world / the disconnect progress screen are plain black (`BlackScreen`); joining a world or a
  server uses L3 Waking from black (no smear); connecting to a server stays black, and after 1 s the status and a
  Cancel text item fade in at the menu's spot; Failed to connect / kicked is the title-screen text style
  (heading, reason, Back to Server List).
- **Create World (owner Dec 7: restyle it)**: the title screen's text column over the dimmed room. World Name (typed
  into at once, all selected), Game Mode, Difficulty, Allow Commands as label / value rows (click or Enter cycles),
  then World (Seed, World Type, Customize, Generate Structures, Bonus Chest) and More (Game Rules, Data Packs,
  Experiments) drilling to the right, then Create New World / Cancel. It is still vanilla's `CreateWorldScreen`
  (restyled by `CreateWorldScreenMixin`; its widgets are built but never drawn), so its creation flow and sub-screens
  are unchanged.
- **System dialogs (Dec 7, UI finish)**: every vanilla pop-up (confirms incl. delete / quit / link / resource pack /
  friends list, alerts, backup prompt, world recovery and load failures, experimental features + details, accessibility
  onboarding, multiplayer safety / code of conduct, out of memory, telemetry, restrictions, waiting / reconfiguring,
  server-sent dialogs) is drawn like Failed to connect: the heading and the message as plain text at the menu's spot,
  then its buttons as a text column (checkboxes and cycle buttons are label / value rows, text inputs are text rows).
  Dimmed room behind it outside a world, the pause dim inside one. Vanilla's screen stays the live one (callbacks
  unchanged), restyled in place by `client/menu/DialogStyle`; Esc does what vanilla's Esc did. A long message scrolls.
  Screens with a control we can't show as text (sliders, multi-line boxes in server dialogs) keep vanilla's look.
  F3+F4 game mode switcher: the four mode slots on the inventory's dark panel with the hotbar's gold selection, name
  above, no "F4 Next" hint. Which lane styles every vanilla screen: `screens.md`.
- **Options sub-screens (Dec 7, owner: "fully finish")**: every options screen is a text column in the Options
  drill-down (title screen, pause menu): Video and Sound keep their approved columns, their More... drills to Display /
  Quality & Performance / Preferences and to device, subtitles and music; Controls (toggles, Mouse, Key Binds), Key
  Binds as category columns of name / key rows (click or Enter, then press a key or mouse button; Escape unbinds,
  clashing keys amber, Reset at the row's end once changed, Backspace resets, Reset All Keys), Language (the list, the
  current one marked, typing filters it, picking applies at once; Font drills right), Chat, Skin, Accessibility,
  Online, and the F3 + F6 debug options (profiles, categories of Off / In Overlay / Always rows). Long columns rise
  above the menu line to use the screen, then scroll (wheel, or the keyboard keeps the row in view); option columns
  widen for long labels; deep drill-downs slide the first columns off to the left so the deepest always fits.
  Vanilla's options screens opened from anywhere else become `OptionsHostScreen` with the same column (GuiMixin).
  Only Resource Packs opens a screen of its own (world-setup lane).
- **Create World's sub-screens, packs and game rules (Dec 7, world-setup lane)**: the same text column over the dimmed
  room (in a world, the pause menu's dim), the screen's title above it at the menu's spot, the hovered row's
  description in gray along the bottom. All stay vanilla's screens restyled in place (`GameRulesScreenMixin`,
  `ExperimentsScreenMixin`, `PackSelectionScreenMixin`, `CreateFlatWorldScreenMixin`, `PresetFlatWorldScreenMixin`,
  `CreateBuffetWorldScreenMixin`, sharing `client/menu/MenuHost`), so applying / cancelling work as in vanilla.
  Game Rules (Create World and in a world): Search, the categories drilling right into their rules (on/off values;
  numbers typed in place), Done / Cancel; typing anywhere searches and the matches open as a column. Packs (resource
  and data): Selected (top wins) then Available; clicking a pack moves it across, the hovered selected pack shows
  up / down arrows (or Shift+Up/Down). Experiments: On/Off rows. Superflat: layers as block / height rows, a layer
  drills to Remove Layer, then Presets (the preset code as a text row, presets applied with one click). Single Biome:
  Biome drilling to Search and every biome.
- **Worlds, servers, LAN, credits (Dec 7, UI finish)**: no vanilla list or edit screen is left. Picking a world in
  Singleplayer drills to its column: Play, Name (a text row; Enter or clicking away renames), Back Up, Open Folder,
  Optimize (drills to Back Up and Optimize / Optimize Only / Erase Cached Data / Cancel; the progress is the
  disconnect screen's layout: heading, stage, a thin line with the percentage, Cancel), Re-Create (the restyled
  Create World), then Delete, which asks in a two-item column (Delete Forever / Cancel). Double-clicking a world plays
  it. Servers work the same way: Join, Name, Address, Resource Packs, Remove (confirm column); Add Server and Direct
  Connect are text-row columns typed into at once (Enter moves Name -> Address -> add/connect). Vanilla's world and
  server lists, when the game asks for them (leaving a server, Back to Server List), open the title screen at
  Singleplayer / Multiplayer. When the deepest column would run off the right edge (GUI scale 4), the leftmost
  columns slide off instead. Open to LAN (vanilla's World Options) is the pause overlay with every setting as a text
  row read off vanilla's widgets (General / Multiplayer split by a gap, then Apply Changes / Cancel). Credits is the
  title list over the dimmed room (Credits / Attribution / Licenses / Back); the credits roll is plain black with no
  logo, vignette or ==== rules, in the menu's colours.
- **Entering a new level: L3 Waking — APPROVED (Dec 7 2026)** — `level-entry/L3-waking.mp4` + `.png` (key frames).
  You slip through (the view smears toward the floor for two frames), cut to plain black while it loads (no bar, no
  words), then your eyes open on the new level: soft lids part from the middle and the blur clears; the HUD returns
  once awake. The level's name is never shown on screen, only in the Level tab. Rejected L1 Corner line and L2 Name
  card in `level-entry/alternatives/`.
- **Containers: K1 In the free space — APPROVED (Dec 7 2026)** — `containers/K1-free-space.png`. Opening a crate
  shows the normal inventory screen (doll, tabs, your 13x3 + hotbar); the container's grid (13 wide) fills the
  Inventory tab's free space right above your grid, split by a divider. No container name. Rejected K2 Beside you
  (own panel left of the inventory) and K3 Quick loot (centred panel) in `containers/alternatives/`.
- **Crafting: C1 Workbench v2 — APPROVED (Dec 7 2026)** — `crafting/C1v2-a-hover.png`, `C1v2-b-search.png`.
  A table in the world; using it fills the Inventory tab's free space. Left: a search bar (finds any recipe, vanilla
  or Backrooms) over the mod's recipes split into General and the current level's. Right: the 3x3 grid with a Craft
  button under it, no result slot. Hovering a recipe ghosts it into the grid, but you move the items in yourself and
  press Craft. First round (C1 with arrow + result, C2 Known recipes, C3 Combine) in `crafting/alternatives/`.

- **Status effects: E1 Corner row moodles — APPROVED (Dec 7 2026)** — `effects/E1-corner-row.png`,
  `effects/E1-inventory-hover.png`, set in `effects/moodles.png`. Vanilla's effect boxes (top-right in game, beside the
  inventory) are replaced by Casualties: Unknown-style moodles in a row in the bottom-left corner, level with the
  hotbar, worst first. Bad = circle with a light ring, fill black -> dark red -> red -> bright red with severity (4
  levels, a name per level); good = green rounded square (2 levels). Same pictogram at every level. Timed effects drain
  the ring. In game: icons only, no text (owner Dec 7: no pop-up name when one appears). With the inventory open the
  row stays in the corner, low-importance moodles (the mildest bad level, hidden in game) join it, and hovering one shows its
  name and one line to the right of the row, no box. Moodle ids/pictograms in `tools/effects.py` are shared with the
  health system design. Rejected E2 By the hotbar, E3 Right column, and moodles in the Health tab in
  `effects/alternatives/`.
  In the mod (Dec 7): `client/moodle/` (Moodles collects, MoodleRender draws); every moodle is also a mob effect
  `backrooms:<id>` (amplifier = level, no behaviour yet); vanilla effects fold into the matching moodle (poison ->
  Infected, slowness -> Tired, blindness -> In the Dark ...) or show as a generic one with vanilla's icon; hunger,
  thirst, sanity, wet, cold and darkness are read off the player. Textures from `python3 tools/effects.py export`.
  Vitals wired (Dec 7, player/Vitals.java): thirst loses a half drop per 2.5 min, +1 per 30 s sprinting, and hurts
  like starvation at 0 (backrooms:thirst death); sanity drains only in Level 0 (2 h lit, 10 min at light <= 5) and
  recovers over 10 min elsewhere; under 0.12 a cave sound behind you and a hidden Darkness pulse every 1-2 min.
  Food and drink (item/Provisions.java, vanilla consume components + backrooms:vitals consume effect): bottled water
  +8 thirst, almond water +6 and +0.3 sanity, dirty water +5 with 40% Hunger (Nauseous), energy drink +4 and 30 s
  Speed, canned food 6 food, energy bar 4, moth jelly 3 and +0.15 sanity (always edible), thermos 3 sips of +5.
  Bottles and cans leave empties; an empty bottle fills with dirty water at a puddle or soaked carpet; plain water
  is refused at full thirst. QA: BACKROOMS_QA=vitals.
- **Health system (Casualties: Unknown style) — APPROVED (Dec 7 2026)** — `health/HEALTH.md` + `health/*.png`. Six body
  parts (the MC model) with skin / muscle / bone and injuries shown as big icons on the doll; organs inside the head
  and torso cards; hearts show blood above the lethal 2.5 L (0.25 L per heart). Picking a part on the doll fills the
  Health tab's free space with its card (injury tiles, Skin/Muscle, your medical items to drag on). Hand treatments
  (wrap, stitch, set a joint, pull a shard, amputate with a sword) open as a minigame window in the middle of the
  dimmed screen, like Casualties: Unknown. New items: Tweezers, Blood Bag. **In the game since Dec 7** (see "In the
  game" in HEALTH.md); QA: BACKROOMS_QA=health.
- Hits and bad moodles (owner Dec 8): `health/AFFLICTIONS.md`. Hit edges by part, blood on the screen, crack/pop/ring,
  heartbeat; tired/hungry/thirsty/cold/feverish slow you, nausea retches; body sounds from `tools/bodysounds/gen.py`.
- Sleep and fatigue (owner Dec 8): `health/SLEEP.md`. Health tab Sleep button with a quality preview (surface, warmth,
  light, pain, needs, nerves, threats), Casualties: Unknown-style sleep with "n/m hours", jolts; QA: BACKROOMS_QA=sleep.

- **UI sounds (Dec 7 2026, lane "sounds")**: the menus and panels make quiet office sounds instead of vanilla's click,
  made from scratch by `tools/uisounds/gen.py` (python + numpy, ffmpeg libvorbis; `check DIR` writes a waveform /
  spectrogram sheet and prints levels next to vanilla's click). Hover = a faint fingernail tick on a switch plate;
  action = a small plastic push switch; drill-down = a sheet of paper slid forward; Back (and closing columns) = the
  sheet drawn back and set down; value rows that cycle = a rocker light switch; typing = keyboard keys (3 keys, pitch
  variants); inventory tabs = a page turned; picking a stack up / setting it down in any container = a rustle / a
  soft thud on cloth. All play like vanilla's click (UI category, volume 0.25), 3 to 18 dB under it; vanilla's
  `ui.button.click` is replaced with the push switch, so leftover vanilla widgets match. No subtitles on UI sounds.
  Menus (no world loaded) have no vanilla menu music; instead the title room's fluorescent tubes hum (Ambient
  category, a 24 s loop with a distant ballast buzz and air in the vents, a little under vanilla's menu music), dip
  when the room's light cuts out, and fade out into the black of loading. In-game (pause menu) keeps the world's sound.

- **Overlays in the panel style (Dec 7 2026, UI finish)**: plain tooltips (common items, widget and chat hover text)
  use the dark panel frame (near-black, black + dark-gold rings, gold corner studs) instead of vanilla's purple; the
  rarity tiers keep their Loot Tint frames. Toasts (advancement, recipe, system, tutorial, now playing) are small dark
  panels with a dark slot behind the item, gold heading and warm-white text; the recipe toast's second line names the
  unlocked item (there is no recipe book). Boss bars: black-ringed dark track with the bar colour (muted) filling it,
  black notches. Chat: lines on the panel's near-black with a dark-gold left rule, gold scrollbar; the input is an
  opaque panel strip with gold studs and draws above the HUD; command suggestions are an opaque panel list with a
  dark-gold ring, the picked one gold. Titles / subtitle / action bar stay vanilla (white pixel font reads fine).
  Sprites: `tools/gen_overlay_sprites.py` (overrides vanilla's tooltip/toast/boss_bar sprites); text colours and chat
  in `client/overlay/OverlayStyle` + `mixin/ToastStyleMixin`, `mixin/ChatStyleMixin`.
- **Text screens (Dec 7 2026, UI finish lane "text-screens")**: no new style, the two approved ones.
  Signs / hanging signs: the sign over the dimmed world, heading in the menu gray, Done as a text item; clicking a
  line of the sign puts the caret there. Books (reading, lectern, book and quill, signing): an aged paper page
  (`tools/gen_paper.py`) instead of the open book, ink page arrows, the wheel turns pages, buttons as text items.
  Advancements (L): the panel style, the tree on a dark grid, tabs as icon boxes on the panel's edge, frames as dark
  slots (gold ring once obtained; goals with cut corners, challenges with studs), dark hover cards, no heading.
  Statistics, social interactions, the friends overlay, the report screens and the operator block editors (command,
  structure, jigsaw, test blocks) keep vanilla's layout under **WidgetSkin** (`client/menu/WidgetSkin`): buttons as
  title-style text items, fields as text over an underline, thin checkboxes / sliders / scrollbars, text tabs, no
  dirt separators, the dim backdrop (deeper for full-screen menus) or the title room. Social and friends sit in the
  dark panel. WidgetSkin is opt-in by exact screen class (`WidgetSkin.register(SomeScreen.class)`).
- **Workstations (Dec 7 2026, UI finish lane "workstations")**: K1 for every station. Furnace / blast furnace /
  smoker, brewing stand, enchanting table, anvil, grindstone, smithing table, stonecutter, loom, cartography table,
  crafter, beacon, villager / wandering trader trades and horse / llama / camel / nautilus inventories open on the
  paper doll's screen; the station's slots and controls sit in the Inventory tab's free space (`StationLayout`
  origins, one `client/inventory/*Panel` each), your grid, hotbar, armor and gear where they always are, and the
  other tabs still work. No titles or labels. Progress as gold arrows and flames, results in a bigger gold-dark
  frame, errors as a thin red X, choices (enchantments, recipes, patterns, trades, powers) as dark boxes with a gold
  ring on hover and selection; previews (book, armor stand, banner, map, mount) in black wells. The lectern follows
  the book view (text screens).

## Open
- Inventory tab free space when no container/workbench is open.
- Level tab details (owner has ideas). Codex is in the game (README "Codex"): found grid in the order found, picked
  entry with a creature model portrait, danger skulls (creatures, levels) or rarity (items); unlock toasts on the dark
  toast panel.
- HUD in low light.
- What Spectate looks like. (Notes are read in the Codex.)

## Tools
`python3 tools/designs.py [A-E]` (rarity sheets), `python3 tools/invdesigns.py [1-4]` (first-round inventory layouts),
`python3 tools/pdoll.py [regular|low] [inventory|health|level|codex]` (chosen paper-doll tabs),
`python3 tools/titles.py [a..g]` (title screen concepts; default renders round 2),
`python3 tools/health.py` / `tools/health_icons.py` (health screens and icons; `health_icons.py export RES JAVA` writes the
game's sprites and `HealthSprites.java`), `python3 tools/health_model.py` (treatment overlays for the player model),
`python3 tools/menus.py` (main menu + sub-screens in the chosen style), `python3 tools/hud.py` (HUD; B is the chosen one), `python3 tools/pause.py [alts]` (pause menu), `python3 tools/death.py [alts]` (death screen), `python3 tools/level.py` (level entry; L3 chosen), `python3 tools/containers.py` (containers; K1 chosen), `python3 tools/crafting.py [alts]` (crafting; C1 v2 chosen), `python3 tools/effects.py` (moodles; E1 chosen).
`tools/assets.py` extracts vanilla assets from the Loom cache into ~/.cache/backrooms-design on first run;
`tools/player.py` is a small software renderer for the player model (any skin, yaw/pitch).
