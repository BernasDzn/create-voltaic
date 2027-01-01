[Things to build](Things-to-build) › Boards

**The Voltaic-4 sends each number it shows to a cabinet across the valley.**

Two cabinets, wired and tuned. They come with the mod's source as Create schematics, in `docs/layouts/computer`.

| Schematic | Inside |
|---|---|
| `voltaic4_emitter.nbt` | the computer, a Data Sender, the Keyed Valve Transmitter on the front, a mast on the roof |
| `voltaic4_receiver.nbt` | a One-Valve Receiver on the front, amplifier, tone detector, Data Receiver, the same lamps |
| `voltaic4_crystal_receiver.nbt` | the same with one [crystal board](Receivers) instead of the valve set. Nothing to warm up, but only within 60 blocks |

1. Print the emitter, and a receiver beside it, both on open ground.
2. Give the valves a few seconds to warm up.
3. Turn the emitter's lever **off**. Every five seconds it sends the number on its lamps, and three seconds later the receiver shows it.

The first word is usually garbled. After that it counts from 0 to 15 and round again.

## If the lamps don't follow

1. Lever **on**: it stops sending. Hold the transmitter's key by hand.
2. At the valve receiver, turn the reaction up until the headphones whistle, and then a fifth further.
3. Turn the dial until the whistle is of a middling pitch. The Tone Detector's LED now lights while you hold the key, and goes dark when you let go.
4. Let go of the key, and lever off.

At the crystal receiver there is only the dial: turn it until its lamp lights while you hold the key.

## Build your own

- The program is `60100000000000000000C1`. It counts by one, and does nothing for eight steps after each number, for a word takes three seconds to send.
- Accumulator A0 to A3 to the [Data Sender](Data-over-the-air)'s IN 1 to IN 4, and memory D4 to its SEND: every *show* also sends.
- At the far end the Data Receiver's OUT 1 to OUT 4 go to an Output board's A0 to A3, and READY to its CLK.

## See also

| | |
|---|---|
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
| **[Data over the air](Data-over-the-air)** | Send four-bit words from one board to another, by radio. |
| **[Receivers](Receivers)** | From a crystal set that needs no supply to a valve set that hears across the map. |
