# Hits and bad moodles: what they do (owner Dec 8 2026): in the game

Code: `health/Afflictions` (levels, consequences, the Hurt payload), `health/BodySounds` + `tools/bodysounds/gen.py`
(sounds made from scratch), client `hud/AfflictionFx`. QA: `BACKROOMS_QA=afflictions` (AfflictionsQa).

## A hit
- The edge of the screen on the side of the part hit goes red (head: top, arms: their side, legs: bottom and side,
  torso: all round), strength by damage, gone in under a second; the view kicks. Vanilla's hurt tilt and sound stay.
- A cut, bite, stab or blast that opens a bleed spatters blood on the screen near that edge; it runs down and fades
  in ~6 s. A wet tearing sound plays for everyone near.
- A bone breaking: a loud crack (everyone near), a white flash, a hard lurch. A dislocation: a pop and a small flash.
- A blow to the head (concussion): a bright flash, blur for ~6 s, the ears ring.
- Blood low (under half) or the heart over 125 bpm: you hear your heartbeat, louder the worse it is.

## Bad moodles (levels as shown, 0-3)
| Moodle | Does |
|---|---|
| Tired | move -4/-8/-15%, mining -10/-20/-30%, swings slower; level 2+ the view blurs in waves; level 3 no sprinting. From 85% the lids nod (sleep). |
| Hungry | level 2: mining and damage -10%; level 3: damage -25%, mining -20%, move -5%. The stomach growls (level 1+). Vanilla stops sprinting at 6. |
| Thirsty | level 2: mining -10%; level 3: move -8%, mining -15%, no sprinting, the edges dim and blur. |
| Cold | (frozen, or feels under 8 / 3 / -5 C) mining and swings slower, move -5/-10% at 2/3; the view shivers, teeth chatter, hands shake in the minigames. |
| Nauseous | (concussion, a rotting wound or sepsis, very low blood) the view sways; now and then you retch: food -3, saturation 0, thirst -1, a moment stopped. |
| Infected | fever from level 2: move/mining/damage down, burning edges that pulse, shaky hands. |
| Pain | (already) the aim sways, hands shake; over 50 mining -10%, over 75 -20%. |
| Bleeding | blood drips from the part (everyone sees), dripping sounds when heavy. |
| Faint, Paranoid, Dark, Fracture, Dislocated, Concussed, Tourniquet | as before (HEALTH.md / vitals). |
