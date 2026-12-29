---
title: Send word by radio
group: air
order: 16
icon: morse_register
summary: Three short, three long, three short, on paper, far away.
tags: challenge, sos, morse, telegraph, tape, register, radio, message
see: radio/morse_register, radio/tape, radio/receiving, radio/data
---
Everything so far in one: power, boards, a transmitter, a receiver. And at the far end nobody listens. A pen writes it down.

```challenge
id: message
```

- **SOS** is three short marks, three long ones, three short ones. Make the long ones three times as long, and leave a gap as long as a short one between any two.
- Slowly. Half a second for a short one is good: the far end takes a moment to be sure of a tone.
- The step counts the marks that are right so far. A wrong one starts it over, so just send it again.
- A [Tape Transmitter](item:voltaic:tape_transmitter) beside the key sends a punched tape with a steadier hand than yours.
- It has to come by radio. A wire from the key to the register is a telegraph, which is a fine thing, but older.
- The register needs [Paper Tape](item:voltaic:paper_tape). When it is done, tear the strip off and keep it.

## ? Show me one that works

Four boards from the saved layouts, group *Radio*, and a register. Each **OUT 1** goes to the next **IN 1**, and all their grounds are joined.

1. **One-Valve Receiver**, tuned to a clear whistle.
2. **Audio Amplifier**, on 12 V, volume up.
3. **Tone Detector**, on 12 V. Its LED must light on the whistle and go out between the marks. Turn its knob until it does.
4. A redstone comparator beside the Tone Detector, redstone dust from it to the [Morse Register](item:voltaic:morse_register).

At the other end, 64 blocks off or more: the **Valve Morse Transmitter** of [the first step](guide:challenges/carrier) with a Tape Transmitter beside it, and this on the tape:

`... --- ...`
