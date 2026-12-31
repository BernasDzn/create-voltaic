---
title: Machines to print
summary: Thirty-three finished machines, from a doorbell by radio to a factory with its own computer. Turn them, look inside, take them away.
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

**Look inside** takes the case away and leaves the boards hanging in their wires. **Circuit diagram** draws all of its boards and every wire between them on one big sheet. **Save its schematic** puts the machine with your schematics.

## Reading its circuit

The circuit diagram has a frame for each board, with a line or two on what that board does. The blue lines are its own copper, the orange ones the wires between boards.

- Drag to move, scroll to go nearer. A click on a title goes to that board, and so does a click on a board in the picture above.
- Point at a wire and it lights up wherever it goes, through every board. A click keeps it lit.
- Point at a part to see what it is, and at a chip's lead to see what that lead does. A click opens the part's page. Close it, and the sheet is still there.
- A thick line is a **bus**: a few wires that go the same way, such as the four bits of a digit. In the Voltaic-65 all orange lines run inside the [backplanes and ducts](guide:computers/backplane).
- A red bar is the supply and the blue sign is ground. They stand in for the wires to the supply, which would only be in the way.

## Printing one

1. Open its page and click **Save its schematic**.
2. Load it at Create's **Schematic Table** onto an Empty Schematic.
3. Place it with the schematic in hand, then print it: in creative with the schematic's own *Print* tool, in survival with a [Schematicannon](guide:create/schematics). Wires and boards come with it.

## Building one in survival

- **The boards.** The cannon takes a finished [Circuit Card](item:voltaic:circuit_card) for every board. Their drawings are in the drafting table's saved layouts, under *Machines*: [make them](guide:boards/fabrication) from there. One photomask serves for all boards that look alike; their colours, labels and programs come out of the schematic.
- **The supply.** No cannon has a creative source or a creative motor to print. Turn on its **Skip Missing Blocks**, and bring your own power to the wires that were left out:

| Machine wants | Take |
|---|---|
| 12 V | a [Thermopile](item:voltaic:thermopile) on a campfire, up to 9 W |
| 5 V | the same, through the **5 V Supply** among the saved layouts, group *Power*. More than half an ampere: the **Regulator Card** of the Voltaic-65, on a [dynamo that turns slowly](guide:power/dynamo#feeding-the-field-yourself) |
| 48 V | four [Lead-Acid Batteries](item:voltaic:lead_acid_battery) in series |
| 120 V | a [Dynamo](item:voltaic:dynamo) or a battery |

An operator can skip all that: `/place template voltaic:machines/quiz`, with the machine's name at the end.

## Starting one

Every machine has one lever beside an amber lamp, the [tape radio](guide:ready/taperadio) and the [voice radio](guide:ready/voiceradio) one for each station. The lever is the power: the lamp shows that it is on. Only the [radio call bell](guide:ready/radiobell) has none, since it waits for its button all the time, the two halls of the [Voltaic-65](guide:ready/voltaic65) have a knife switch by the door, and the [outpost](guide:ready/outpost), the [relay for computers](guide:ready/relay65), the [Computer Centre](guide:ready/network) and the [Voltaic Works](guide:ready/factory) start by themselves. The [Nuclear Power Station](guide:ready/nuclear) has a whole control room, and wants to be started step by step.

> [!NOTE]
> The supply inside is a [creative source](item:voltaic:creative_dc_source), so that a machine runs wherever you put it. For one that lives off your own power, take the source out and bring the same voltage to its two wires.

## Making it yours

- Change a wire or a board like any other. The vault's code, for one, is four wires.
- A board that shows only its knobs is [covered](guide:boards/covers). The wrench takes the cover off.
- To see how one of its boards is drawn, right-click a [Drafting Table](item:voltaic:drafting_table) with it in your hand.
