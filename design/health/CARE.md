# Looking after each other (owner ask Dec 8 2026): in the game

Owner's asks: carry people who are asleep or passed out; suture, bandage, splint (etc.) other people's wounds, harder
when the patient is panicked or the one treating is in a bad way; carry the dead; bring a body back with a CPR
minigame.

## Treating someone else
- Use an empty hand (or any medical item) on another player within 3.5 blocks: their Health tab opens instead of
  yours, with only the Health tab showing. The top reads their blood, how calm they are, heart, pressure, breathing
  and consciousness; the doll is them, with their wounds. Everything on the card works as it does on yourself, using
  your items, and the minigames show their skin.
- It closes if they walk out of reach, leave, die or start spectating.
- Refused: drugs by mouth to someone passed out ("They can't swallow."). Pulling a shard or setting a joint goes by
  your own pain, not theirs.
- They hear it over their hotbar ("Ana dressed your left arm."). Something painful (8+ pain) wakes a sleeper with a
  jolt.
- **Panic** (0-1, synced to everyone as `Care.Demeanor`): pain, sanity under 60%, adrenaline, bleeding and a head
  going foggy. Passed out, asleep or dead: 0. A panicked patient jerks away in the minigames (the whole limb jumps
  and eases back, more often and further the more panicked; they cry out over 0.4) and trembles.
- **Your own state:** your hand shakes more with your own panic and when you're close to passing out.

## Carrying
- Sneak and use an empty hand on someone passed out, asleep or crawling (broken or lost legs), or on a body: they go
  over your right shoulder, face down, legs hanging in front, head and arms down your back. Sneak and use an empty
  hand again to set them down in front of you, lying across your path (at your feet if that's blocked).
- While carrying: 0.7 pace, no sprinting, weaker jumps, you tire twice as fast.
- You drop them if you pass out, fall asleep, crawl or lose both hands. Someone awake can get down by sneaking;
  someone out cold can't. Leaving the game or changing dimension sets them down.
- Refusals: "Not from the floor.", "You can't get a grip.", "Your hands are full.", "Too far.", "Someone has them.",
  "They're on their feet."
- Someone carried who dies stays on your shoulder, as their body.

## Bodies
- A player who dies (in survival) leaves a **body**: their skin, lying on its back where they fell, wearing their
  armour, with their wounds drawn on it. It holds everything they carried. The vanilla death fall and puff are
  hidden. A body is a vanilla mannequin (`Corpses`), saved with the world.
- Use an empty hand on it: its Health tab, with **Search** (bottom right) opening what it carried (a 6-row chest).
- A body can be carried like a player.

## CPR
- On a body's torso the heart tile reads "Stopped. Push on the chest."; drag your hand onto it, or click it, to start.
- The minigame: push on the chest when the shrinking ring meets the mark (about 110 a minute, 30 pushes), then two
  breaths: hold on the mouth for about a second each. Each cycle rolls for the heart starting:
  0.45 x cycle quality x (1 - 0.6 x time dead / 6 min) x blood (none under 2.6 L) x 1.6 with adrenaline in them.
  Adrenaline is the only drug a body takes; blood bags go in.
- The window: 6 minutes, and the clock runs at a fifth of the speed while CPR keeps going. After that, or a death
  nothing can undo (head, sepsis, starving, burning, thirst, /kill, the void), the heart tile reads "Gone.".
- Brought back: the player (on the death screen or spectating, but in the game) wakes in the body, out cold, with
  its wounds, brain damage growing with the time dead, a weak heart and lungs, the hunger, thirst and fatigue they
  died with, a little less sanity, and their items back in their slots (what was taken stays taken).

## Code
`health/Care` (reach, panic, who is down, what the patient hears), `health/Carry` (riding on a player),
`health/Corpses` (bodies, their items, CPR and revival), `health/Patient`; `Treatment.receive` resolves the target
(`Treat.target`: an entity id, -1 for yourself) and `Treatment.refusal(.., Patient, handsPain)` the rules;
`mixin/CareMixin` (body box, riding a player, the body instead of dropped items, carried players on leaving).
Client: `care/CareClient` (use on someone, set down), `PaperDollScreen.openPatient`, `HealthCard.patient`,
`DollTabs.patient`, the CPR game and the flinch in `Minigame`, `render/CareRender` (carried and lying poses).
Tests: `scripts/test care` (CareTests), QA `scripts/qa care` (a second player joins over an in-memory connection).
