# Health system: APPROVED (Dec 7 2026). Inspired by Casualties: Unknown

The idea comes from Casualties: Unknown. The body is simulated part by part. Damage lands on a specific body part,
and every injury is something you treat by hand from the Health tab. Vanilla health stays on screen, but as
**blood**. It is not a damage pool any more. One life, no respawning (already decided).

Mockups: `icons.png`, `1-limb.png`, `2-wrap.png` (a minigame on screen), `3-torso.png`, `4-minigames.png` (what the
other minigames show inside that window), `5-hud-low-blood.png`, `6-amputate.png`.

Owner decisions (Dec 7): six parts; amputation in, works like Casualties: Unknown (Dec 11: any sword, any axe or the box cutter, not only a sword); minigames open
on screen like Casualties: Unknown; Tweezers and Blood Bag added (registered as items).
They are rendered by `tools/health.py` (screens) and `tools/health_icons.py` (every icon, as pixel grids).
The HUD status icons are the moodles in `design/effects/`. This system is what drives them.

## The body
There are six parts, matching the Minecraft model and the doll: **Head, Torso, Right Arm, Left Arm, Right Leg,
Left Leg**. Casualties: Unknown uses 14 parts. Six keeps every part a clean click target on the doll, and the
organs supply the extra depth.

Each part has:
- **Skin** (0-100): cuts and burns. Low skin bleeds and gets infected.
- **Muscle** (0-100): blunt hits and strain. Low muscle makes the part weak: slower swings and mining from an
  arm, a slower walk from a leg.
- **Bone**: intact, dislocated, broken or lost.
- **Injuries** on top of that:
  - bleeding, with a rate
  - shard
  - infection: hidden until it reaches 25, it heals only once disinfected, and at the end it rots
  - burn, frostbite, bite (a bite seeds infection), concussion (head), bleeding inside (torso)
- **Treatments** currently on it: dressed, splinted, tourniquet (with a timer), stitched, disinfected.

The organs live inside parts: the brain is in the head; the heart, lungs and stomach are in the torso. Each organ is
ok, strained, failing or stopped, and is shown in that part's card.

## Body-wide readings (the top of the Health tab, as approved)
- **Blood**: 5.0 L. You die at 2.5 L. It comes back slowly while you are fed, watered and resting.
- **Heart**: goes up with blood loss, pain, fear and adrenaline. Pressure follows blood volume.
- **Oxygen**: drowning, suffocation, failing lungs.
- **Conscious**: drops with low pressure, head hits, too much pain and low oxygen. Below 40% the view swims.
  At 0 you pass out: the eyelids close (the reverse of L3 Waking), you lie down, and you wake when it recovers.
- **Pain**: the worst part's pain, minus any drugs. Pain makes the aim sway and makes the hands shake in the
  minigames. Above 75% you cannot set a joint or pull a shard by hand.
- Hunger, Thirst, Fatigue, Warmth and Sanity stay as approved.

## Hearts are blood
The approved HUD keeps the hardcore hearts. They now show blood above the lethal line. One heart is 0.25 L, so ten
full hearts mean 5.0 L and empty hearts mean 2.5 L, which is death. Bleeding drains the hearts visibly. Vanilla's
natural regeneration is off, and blood refills slowly instead.

Deaths that are not blood loss go straight to the death screen with their own cause. Examples:
- "You bled out."
- "Your heart stopped."
- "You stopped breathing."
- "Your head took too much."
- "The wound turned."
- "You froze."
- "You starved."

## Where damage lands
| Source | Lands on | Does |
|---|---|---|
| Melee, mob attack, projectile | Whichever part sits at the hit's height and side: top ~25% of the hitbox is the head, then the torso, or an arm if the hit comes from the side, then the legs. A projectile uses its impact point. | Cuts (skin, bleeding) scaled by damage. Blunt sources hit muscle. Hard hits can fracture. Entities with teeth bite. |
| Fall | Both legs first; a big fall also hits the torso and head | Muscle, then dislocation or fracture chances that grow with height |
| Explosion | Parts facing the blast | Shards, burns, and concussion on the head |
| Fire, lava, magma | Exposed parts, or the feet (legs) on magma | Burns |
| Cold, powder snow | Arms and legs (hands and feet) | Frostbite |
| Drowning, suffocation | None | Oxygen |
| Hunger, thirst, void, magic | None, or the torso | Readings only |

Armour protects its own parts: helmet the head, chestplate the torso and arms, leggings and boots the legs.

## What injuries do
- **Arms:** the right arm is the main hand and the left is the offhand (swapped if the player is left-handed).
  - Broken: that hand cannot hold anything.
  - Dislocated: using it hurts.
  - Low muscle: slower swings and slower mining.
- **Legs:**
  - Low muscle: slower walking.
  - One broken leg: no sprinting, and jumping or landing hurts.
  - Both legs broken: you crawl, using vanilla's crawl pose.
- **Head:** concussion brings blur and lowers consciousness. Bleeding from the head runs into the eyes, which
  shows as a red edge.
- **Torso:** bleeding inside cannot be dressed. Failing lungs lower oxygen. A failing heart makes the heart beat
  unevenly, then stop.
- **Treatments show on the body.** Dressings, splints and tourniquets are drawn on the doll and on the player model
  in the world. Other players see your splint and see you limp.

## Treating
Open the Health tab and pick a part on the doll. A gold rim marks it. That part's **card** fills the free space:
- its name, with the treatments on it as small icons
- Skin and Muscle bars
- a big tile for each injury (and each organ, on the head and torso)
- one line about the selected tile
- the medical items you carry, in a row along the bottom; the ones that help this part are lit

Drag an item onto the doll or onto the card to use it. Using an item from the hotbar treats the worst part.
Hand treatments open as a **minigame on screen**, as in Casualties: Unknown: the screen dims and a window in the
middle shows the limb large, the tool in your hand, and one line of the game's guide under it (`2-wrap.png`).
Pain shakes the hand; Esc or right-click stops early, keeping the progress made. The limb in every minigame is
cut from the player's own skin: that limb's front face, base layer with the outer layer (sleeve, trouser) on top,
3 px wide for slim arms (owner Dec 7). Tools are never drawn big: the item you use is just the held stack on the
cursor, as in any inventory screen.

| Item | Does |
|---|---|
| Bandage (Cloth Scrap = makeshift, can cause infection; Duct Tape in a pinch) | **Wrap** minigame: the card turns into a close-up of the limb and you drag the roll round it. Each pass slows bleeding and helps skin; it also steadies a fracture a little. |
| Suture Kit | **Stitch** minigame: click along the cut. It ends a cut's bleeding for good. It hurts. |
| Tourniquet | Arms and legs only. It stops all bleeding at and below it. The dial drains over about 9 minutes; after that the muscle below it starts to die. |
| Splint | Arms and legs only. Fractures and dislocations heal much faster, and the limb becomes partly usable. |
| Antiseptic | Disinfects the part for a while. It stings (pain). |
| Painkillers / Sedatives / Adrenaline | Act on the whole body and show as timed moodles. Adrenaline is a last stand: pain ignored and consciousness up, then a crash. |
| First Aid Kit | Several uses of everything above. |
| (no item) Set the joint | **Strike** minigame: hit the bone into its outline. Each hit hurts and has a small chance of a fracture. |
| Any sword, any axe, the box cutter (#backrooms:amputates): Amputate | Arms and legs only, never on a prosthesis. **Saw** minigame: with the blade held on the cursor (the box cutter cuts at about a third of the pace), drag back and forth along the dashed line to cut through (`6-amputate.png`). The limb is lost. The nearest part bleeds heavily and loses a lot of skin and muscle. Pain spikes to agony. An infection or rot in that limb goes with it. Use it to save yourself from rot that has turned septic. |
| (no item) Pull the shard | **Pull** minigame: draw it out slowly; going too fast tears skin. Tweezers (a new item) make it safe. |

Healing happens on its own while you are fed, watered and rested, and faster while you sleep. Infection stops a
part from healing until it is disinfected.

New items (registered Dec 7): **Tweezers** (pull a shard with no tearing) and **Blood Bag** (+0.375 L, injected).

## Moodles this system drives
Already in `design/effects`:
- bleeding (4 stages, from the total bleeding rate)
- fracture
- pain
- infected
- nauseous (from concussion)
- tired
- cold
- the rest are already there

To add, in the same style:
- **Dislocated**
- **Concussed**
- **Faint** (low pressure, low consciousness)
- **Tourniquet**: a timed moodle whose ring drains

Hooking in (moodles are live on main, d89f1cd): apply the mob effect `backrooms:<id>` (amplifier = level) via
`BackroomsEffects.of(Moodle)`, or add a derived source in client `Moodles.derived()`. New kinds go in the `Moodle`
enum plus a pictogram in `design/tools/effects.py` ICONS/NAMES, then
`python3 design/tools/effects.py export src/main/resources/assets/backrooms/textures` and the lang keys.

## Passed out (Dec 8 2026)
The dark shows a thin line filling toward the waking point (35% conscious), labelled "Coming to" when what holds
you under has let go far enough to wake, or "Fading" in dark red when it hasn't (blood too low, brain hurt, no air):
then you stay out until something changes, or die. The heart is heard from inside, slow and low. Coming to, the lids
crack open for a moment now and then, a blurred sliver of the room, more often as you get close. On waking they
open slowly over about two seconds with the world swimming into focus. No crosshair while the eyes are shut.

## Aftercare (Dec 8 2026)
- **Dressings stay on until taken off.** One soaks through with what bleeds into it, and it goes **soiled** once it is
  soaked, on for 20 minutes, or left 4 minutes on a closed wound. A soiled dressing breeds infection (faster over an
  open wound), shows yellowed on the doll and the model, and gets a "Soiled Dressing" tile. Wrapping a new one is
  refused until the old one is off. Take one off by clicking the dressed icon by the part's name, or the tile. An old
  dressing stuck to a raw wound hurts coming off.
- **Splint minigame.** On a break: pull the limb straight (it shakes and hurts while you hold it), lay the board along
  the bone, then tie it on at three marks by pulling a strip across the limb at each. Quality (board placement x ties)
  sets knitting speed (x1 to x3), and a poor one (under 0.35) still sets crooked. A dislocation starts at the board.
- **Splints stay on after knitting.** The limb is stiff (slower walk or hand, no sprinting on that leg) until the
  splint comes off. Click the splint icon or the "Knit" tile; the splint comes back.
- **Crooked bones.** A break that knits with no splint, or a poor one, sets crooked for good: muscle capped at 75,
  a little weaker, a dull ache.
- Burns heal twice as fast under a clean dressing. Deep burns (over 50) weep: up to 0.06 L a minute per part at 100, halved
  under a clean dressing, shown on the hearts but no drips or trail; running out of blood mostly that way is a burns death
  (`Part.weep`). Before Dec 8 burns killed only past a six-part average of 85, so a creature that burns a few parts (the
  Burnout) could never kill. Frostbite over 60 kills skin and lets rot in.

## Lost limbs
A lost arm cannot hold anything (its hand slot is blocked); a lost leg means crawling with one leg lost, unless a
prosthesis is fitted later (peg leg, like Casualties: Unknown's: an open item for later levels). The doll and the
player model show a stump (the `Lost` icon on the doll).

**Peg leg (Dec 8):** crafted from duct tape, cloth scrap and two sticks. Dropped on a lost leg it straps on in about
2 s (refused on a whole leg, a fitted one, or a stump still bleeding over 0.02 L/min); its icon by the part's name takes
it off and gives it back. On a peg you stand and walk at 0.8 pace (two pegs 0.64; owner Dec 11: sprinting allowed, it was too punishing), limp, and its footfalls knock
(tools/pegsounds). The peg is drawn on the doll and the player model (HealthLayer; art from design/tools/peg_leg.py).

**Limping:** a broken, dislocated, weak (muscle under 50), splinted, crooked or pegged leg limps on the player model
(client `render/Limp`): a short swing (stiff and swung out round the hip if splinted or pegged), the body dips and leans
onto it as it takes the weight, the arms swing unevenly; in first person the view dips on that step. QA:
`BACKROOMS_QA=peg`.

## Looking after each other (Dec 8 2026)
Treating another player, carrying someone down or dead, bodies and CPR: `CARE.md`.

## In the game (Dec 7 2026)
Code: `src/main/java/.../health/` (Body, Part, BodyPart, Health = per-tick simulation, Damage = where hits land,
Treatment = the C2S `treat` payload and what each item does, HandRules, MedicalItem); mixins PlayerHealthMixin
(armour per part, hits become wounds, crawl / passed-out pose, landing pain) and HealthRegenMixin (no food regen;
other healing adds blood). Client: `HealthCard` (the card, doll picking, injury icons on the doll), `Minigame` (the
five hand treatments), `hud/HealthFx` (low blood, red edge, lids, pain sway), `render/HealthLayer` +
AvatarHealthMixin (treatments and blood on the player model, lost limbs hidden), moodle sources in `Moodles.health`.
QA: `BACKROOMS_QA=health scripts/qa` walks real damage, the card, every minigame, the view and a death.

Numbers worth knowing (tune in Health / Damage / Treatment):
- One heart = 0.25 L; regen 0.1 L/min fed and watered (x3 asleep or passed out); a hit loses 0.04-0.075 L per
  health point at once plus a bleed of ~0.005-0.014 L/min per point that clots on its own unless large.
- Clotting: a bleed under 0.05 L/min stops in minutes, under 0.15 slowly, more barely closes without a dressing.
- Fed: a dislocation heals in 6 min, a fracture in 20 (splint x3, dressing x1.3, asleep x4; unfed x0.25); infection shows at 25, rots at 100,
  rot drives sepsis (death at 100); a tourniquet is safe for 9 min.
- Setting a joint: 5% fracture chance per hit; pulling or setting by hand refused above 75 pain.
- Death causes: bled out, heart, breath, head, sepsis, froze, starved, burned (`data/backrooms/damage_type`).
- Hand rules: a broken (unsplinted) or lost arm's hand can't use or attack; using a dislocated arm hurts.
- Aimed hits (mod creatures): wrap the attack in `Damage.aimed(() -> super.doHurtTarget(level, target), Kind, parts...)`;
  the hit lands on one of the parts (lost ones skipped) as that wound kind (null = judged from the source).
- Pass-through: /kill, the void, and the mod's own death types skip the body and act as in vanilla.
