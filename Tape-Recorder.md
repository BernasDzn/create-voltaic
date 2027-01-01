[Radio and telephones](Radio-and-telephones) › Sound

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-tape_recorder.png" alt="Tape Recorder" width="320" align="right">

**Magnetises a moving tape with any small current, and gives it back as millivolts.**

A shaft at its back turns the reels. At 64 RPM a tape lasts five minutes. It has no amplifier of its own: a board brings the current and takes the millivolts. The [voice recorder](Voice-recorder) is one that is ready to use.

1. Use a Magnetic Tape on it. An empty hand takes the reel off again, and what is on it stays on it.
2. Press a key on its front: **record** (red), **rewind**, **play**, **fast forward**, **stop**.

Recording wipes what was there. Winding is ten times faster than playing. Play stops by itself a second after the last thing recorded.

To send a tape to somebody far away, there is the [tape radio](Tape-radio).

## With redstone

- A signal plays the tape from its start. When the signal goes, it winds back.
- A comparator reads what it does: 15 recording, 10 playing, 5 winding, 0 still.

A doorbell that says who is there is a button, a tape and an amplifier.

## Speed

The shaft's speed is the tape's speed. Play faster than you recorded and all of it is higher and shorter. Record faster and the highs come out clearer, on more tape.

## What the head wants

Tape doesn't take a small current: nothing stays of it. So give the head a steady 0.6 mA, its **bias**, and let the sound swing about that by up to 0.3 mA. More than that and the tape is full, which sounds rough.

What comes back follows how fast the magnetism changes. A note an octave higher gives twice the voltage, and a tape that stands still gives none. An amplifier for it has to make more of the lows, ten times as much at 150 Hz as at 1,500.

The head is a coil of 320 ohms and 0.75 henry.

## Terminals

| Terminal | What it is for |
|---|---|
| **record** | The head while it records. It wants 0.6 mA, with the sound on top. |
| **common** | The head's other end, for both. |
| **play** | The head while it plays. Millivolts. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-tape_recorder-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × [Light Copper Wire](Wires), Redstone Dust, 2 × Cogwheel, Andesite Casing, 2 × Brass Sheet, Iron Ingot | Tape Recorder |
| Compacting | 2 × [Acetate Film](Materials-and-baths), Crushed Raw Iron, Iron Sheet | Magnetic Tape |

## Used to make

[Magnetic Drum](Magnetic-Drum)

## See also

| | |
|---|---|
| **[Voice recorder](Voice-recorder)** | Talk to it, wind back, and hear yourself. |
| **[Tape radio](Tape-radio)** | Put a tape in one station, press play, and the other station records it. |
| **[Carbon microphone](Carbon-microphone)** | Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you. |
| **[Dual JFET op-amp (VT072)](Dual-JFET-op-amp-VT072)** | Two fast op-amps whose inputs draw next to no current. |
