---
title: Machines to print
summary: Nineteen finished machines, from a doorbell by radio to a sixteen-bit calculator. Turn them, look inside, take them away.
icon: create:schematic
order: 105
groups:
  sums: Reckoning and games
  line: Railway and road
  door: Doors and alarms
  show: Sound and light
  work: The workshop
---
From the front each of these is a case with keys, knobs, lamps and numbers. Everything electrical is behind it: boards, wires and a supply. They hold no command blocks and no shortcuts. Every number they show is worked out by transistors on their boards.

```machine
file: quiz
```

**Look inside** takes the case away and leaves the boards hanging in their wires. **Save its schematic** puts the machine with your schematics.

## Printing one

1. Open its page and click **Save its schematic**.
2. Load it at Create's **Schematic Table** onto an Empty Schematic.
3. Place it with the schematic in hand, then print it: in creative with the schematic's own *Print* tool, in survival with a [Schematicannon](guide:create/schematics). Wires and boards come with it.

An operator can skip all that: `/place template voltaic:machines/quiz`, with the machine's name at the end.

## Starting one

Every machine has one lever beside an amber lamp. The lever is the power: the lamp shows that it is on. Only the [radio call bell](guide:ready/radiobell) has none, since it waits for its button all the time.

> [!NOTE]
> The supply inside is a [creative source](item:voltaic:creative_dc_source), so that a machine runs wherever you put it. For one that lives off your own power, take the source out and bring the same voltage to its two wires.

## Making it yours

- Change a wire or a board like any other. The vault's code, for one, is four wires.
- A board that shows only its knobs is [covered](guide:boards/covers). The wrench takes the cover off.
- Every board is in the Drafting Table's **Load** list, group *machines*.
