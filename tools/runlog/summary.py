#!/usr/bin/env python3
"""Reads a world's playtest record (<world>/backrooms/runlog.jsonl, written by player/RunLog) and prints, per player:
time on each level, the timeline (levels, Codex finds, creature hits, death or getting out), vitals every couple of
minutes, containers opened, items gained and used, and damage taken by cause.

Usage: summary.py RUNLOG.jsonl [--every MINUTES]
"""
import json
import sys
from collections import Counter, defaultdict


def mmss(t):
    return f"{t // 60:3d}:{t % 60:02d}"


def main():
    args = sys.argv[1:]
    every = 2
    if "--every" in args:
        i = args.index("--every")
        every = float(args[i + 1])
        del args[i:i + 2]
    if not args:
        sys.exit(__doc__)
    events = defaultdict(list)
    with open(args[0]) as f:
        for line in f:
            line = line.strip()
            if line:
                e = json.loads(line)
                events[e["player"]].append(e)
    for player, evs in events.items():
        report(player, evs, every)


def report(player, evs, every):
    end = evs[-1]["t"]
    print(f"== {player}: {mmss(end).strip()} played, {sum(e['event'] == 'join' for e in evs)} session(s), "
          f"{evs[0]['wall']} to {evs[-1]['wall']} (UTC)")

    # time on each level: from each event's level, between consecutive events
    on = Counter()
    for a, b in zip(evs, evs[1:]):
        if a["event"] != "quit":
            on[a["level"]] += b["t"] - a["t"]
    print("time on levels: " + ", ".join(f"{k} {mmss(v).strip()}" for k, v in on.items()))

    print("\ntimeline")
    for e in evs:
        k = e["event"]
        if k == "level":
            line = f"{e['from']} -> {e['to']}"
        elif k == "codex":
            line = f"found {e['key']}"
        elif k == "hit":
            line = f"hit by {e['by']} ({e['cause']}) {e['amount']} at {e['dist']} blocks, blood {e.get('blood')}"
        elif k == "death":
            line = f"DIED: {e['message']} ({e['cause']}{', ' + e['by'] if 'by' in e else ''})"
        elif k in ("escaped", "join", "quit"):
            line = k.upper() if k == "escaped" else k
        else:
            continue
        print(f"  {mmss(e['t'])} {e['level']:8s} {line}")

    print(f"\nvitals (every {every:g} min)")
    print("     t  level    region   from walked light sanity thirst food blood health  injuries")
    last = -1e9
    snaps = [e for e in evs if e["event"] == "snap"]
    for i, e in enumerate(snaps):
        if e["t"] - last < every * 60 and i != len(snaps) - 1:
            continue
        last = e["t"]
        inj = "; ".join(f"{k} {v}" for k, v in e.get("injuries", {}).items())
        if e.get("unconscious"):
            inj = "UNCONSCIOUS " + inj
        print(f"  {mmss(e['t'])} {e['level']:8s} {e.get('region', ''):8s} {e.get('fromStart', ''):>4} {e['walked']:>6} "
              f"{e['light']:>5} {e['sanity']:>6} {e['thirst']:>6} {e['food']:>4} {e['blood']:>5} {e['health']:>6}  {inj}")

    opens = [e for e in evs if e["event"] == "open"]
    if opens:
        by = Counter(e["block"] for e in opens)
        empty = sum(e["stacks"] == 0 for e in opens)
        print(f"\ncontainers opened: {len(opens)} ({empty} empty): " + ", ".join(f"{k} {v}" for k, v in by.most_common()))

    gained, lost = Counter(), Counter()
    for e in snaps:
        for k, v in e.get("items", {}).items():
            (gained if v > 0 else lost)[k] += abs(v)
    if gained:
        print("items gained: " + ", ".join(f"{k} {v}" for k, v in gained.most_common()))
    if lost:
        print("items used/dropped: " + ", ".join(f"{k} {v}" for k, v in lost.most_common()))

    hits = Counter(e["by"] for e in evs if e["event"] == "hit")
    env = Counter()
    for e in snaps:
        for k, v in e.get("envDamage", {}).items():
            env[k] += v
    if hits:
        print("creature hits: " + ", ".join(f"{k} {v}" for k, v in hits.most_common()))
    if env:
        print("other damage: " + ", ".join(f"{k} {round(v, 1)}" for k, v in env.most_common()))
    print()


if __name__ == "__main__":
    main()
