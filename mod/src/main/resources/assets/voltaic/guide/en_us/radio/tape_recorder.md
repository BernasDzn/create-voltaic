---
item: tape_recorder
items: magnetic_tape
block: tape_recorder[facing=south]
group: sound
order: 2
summary: Magnetises a moving tape with any small current, and gives it back as millivolts.
tags: record, magnetic, tape, reel, voice, playback, head, sound, cassette
see: ready/recorder, ready/taperadio, parts/microphone, parts/opamp_jfet
terminals:
  head_record: The head while it records. It wants 0.6 mA, with the sound on top.
  head_play: The head while it plays. Millivolts.
  head_common: The head's other end, for both.
---
A shaft at its back turns the reels. At 64 RPM a tape lasts five minutes. It has no amplifier of its own: a board brings the current and takes the millivolts. The [voice recorder](guide:ready/recorder) is one that is ready to use.

1. Use a [Magnetic Tape](item:voltaic:magnetic_tape) on it. An empty hand takes the reel off again, and what is on it stays on it.
2. Press a key on its front: **record** (red), **rewind**, **play**, **fast forward**, **stop**.

Recording wipes what was there. Winding is ten times faster than playing. Play stops by itself a second after the last thing recorded.

To send a tape to somebody far away, there is the [tape radio](guide:ready/taperadio).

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
