# Lookalike (Level 0, epic)

Someone at the far end of a long hall wearing your skin. It is your reflection without the glass: while you watch
it, it stands where a mirror between you would put you. One idea: it does what you do.

## Model
`model.py` prints the cube entity (`python3 model.py | cube entity set backrooms:lookalike`; never `uvpack` it: the
uvs ARE the player skin layout). The game's player boxes on the 64x64 skin layout, base and overlay layers, with wide
and slim arms both (the renderer shows the pair the worn skin asks for). `paint.py` writes a plain grey stand-in skin
used only by cube's design renders. Animations: `idle` (the player's arm sway), `walk` (the player's own stride,
HumanoidModel's numbers), `crouch` (HumanoidModel's sneak pose, held), `swing` (a right-hand punch), `grab` (both hands
up to your shoulders, held). `cube check backrooms`: 0 errors; the 2 warnings about shared texels between the wide and
slim arms are the skin layout itself (vanilla's slim arms use the same texels).

## In the game (`entity/Lookalike.java`, `client/entity/lookalike/LookalikeRenderer.java`)
- *Looks.* It wears the skin of the player it copies (synced owner; the client takes that player's skin from the tab
  list, the local player's when it copies no one it knows, as in the Codex), drawn mirror image (x scale -1, no-cull
  translucent like players), at the player's scale (0.9375).
- *A sighting.* It stands, unseen, at the end of a long lit sightline: in your line of sight (head and chest) but off
  your screen (more than about 70 degrees from where you look, so you find it when you turn), with a corner within a
  few steps. Noticing it (within about 49 degrees of the crosshair, clear line) costs 0.05 sanity.
- *The mirror.* While watched it stands at your position reflected across the plane half way between you: step aside
  and it steps aside the same way; stop and it stops; turn your head and its head turns the mirrored way; crouch and it
  crouches; swing and it swings. Walking toward it, it walks toward you too, in step.
- *Walk toward it.* When the gap closes under 0.6 of the gap you noticed it at (never under 5), the mirror breaks: it
  turns and walks briskly to the nearest cell out of your sight, a step past the corner (it and its
  neighbours unseen), and is gone the moment you can't see it. The next sighting comes a band farther (or stays at the
  far band).
- *Ignore it.* Look away for 1.5 s and it is gone; the next sighting, 30-70 s later, is a band nearer:
  26-36, 19-26, 13-19, 8-13 blocks. A sighting nobody notices for 60 s also counts as ignored. Staring at it for 30 s
  without coming closer: it leaves, no change.
- *Behind you.* After four ignored sightings it is placed 9-14 blocks behind you, off screen, somewhere it can walk to
  you. It moves only while you move, 1.25 times your speed (straight at you when the way is clear, round corners by
  pathing otherwise), so walking on closes about a quarter of the distance you walk; its footsteps (its own carpet steps, a little louder than yours) fall in behind yours. Stand still and it
  stands still. Turn round and it is caught (0.08 sanity, once): it mirrors you again, close, and doesn't break off
  when you walk up to it.
- *The grab.* Within 1.7 blocks and still unseen, it breathes in at your ear (1 s), then its hands close over your
  eyes: a 4-damage bruise (torso or an arm, `Damage.aimed` BLUNT), blindness for 2 s, 0.2 sanity, and it is gone. The
  encounter is over. Turning round during the breath catches it instead.
- *Fighting it.* Whatever you do to it, it does to you: every hit on it gives you half the damage back (at least 1)
  as its own blow, aimed BLUNT at the torso or an arm, at the same moment (its swing plays). Health 16, so killing it
  costs about 8 health: survivable from full, a real price. A hit while it is far drives it off (counts as walking
  toward it). Killed by a player it drops the Noclip Compass (epic).
- *Away.* Between sightings it is parked on its player, not drawn, not solid, not hittable, not counted by the Codex or
  a walkie-talkie. An encounter ends after 8 sightings, 15 min, 4 min behind you, a grab, or its death; it also goes if
  its player dies, leaves the level or goes 128 blocks off. A reload puts it between sightings.

## How rare (natural spawning)
`Level0Spawner` rule, cap 1: every 60 s per player, a 5% roll while they stand in a DEAD or OLD region (and are not
in creative) starts an encounter; its first sighting comes once the player's surroundings give a far sightline (33% of
looks round in DEAD/OLD regions have one right away, measured, so usually within a minute or two). DEAD and OLD cover
31% of Level 0 within 300 blocks of the spawn and 39% within 800 (measured in LookalikeQa), so about 0.35 of a run:
60 x 0.05 x 0.35 = **about 1 encounter an hour of Level 0 play** (3 an hour spent only in those regions).

## Sounds (`tools/creaturesounds/lookalike.py`, from scratch)
`step` 1-4 (heel thump, sole scuff on pile; +4 dB over a player's wool steps as played, so a second set is heard),
`breath` (a slow breath in, 1 s = WINDUP), `grab` (cloth gripped, a soft knock), `hurt` 1-3 (glass cracking, a short
ring), `death` (a mirror breaking: the crack, shards falling, settling). It is silent while it mirrors you.

## QA (`LookalikeQa`, BACKROOMS_QA=lookalike)
In a 96-block lit hall with a parallel corridor behind doorways: drawn on the client; waits unnoticed; noticed with
sanity; wears the player's skin; still with you, steps aside with you, mirrored head turn, crouch, swing; comes on as
you come on, breaks at 0.6 of the gap, walks out of sight and is gone; pushed back a band; not drawn while away; far
sighting drawn; ignored sightings stand in each nearer band, in sight, off screen; behind, it follows in step with
footsteps and stops when you stop; catches a walker, breath, grab (hurt, blind, sanity) and gone; a look in the breath
catches it; a hit comes back at half; killed it drops the compass. Natural: never at the spawn (PLAIN), never for
creative, region shares, sightline rate, and the rule's encounter posts its first sighting at the far band by itself.

## Choices
- The seed had "walk toward it and it steps out of sight". A true reflection would walk toward you as you walk toward
  it, so it does that first and then breaks: the few seconds where it comes to meet you are the unsettling part.
- The reward is behind the risk: only an ignored Lookalike gets close enough to catch, and catching it means turning
  round on its footsteps in time. A careful player who keeps walking at it never fights it and never gets the compass.
- No new item: the Noclip Compass is already epic and fits (someone who knows the way out).
