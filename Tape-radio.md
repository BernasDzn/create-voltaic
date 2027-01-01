[Machines to print](Machines-to-print) › Railway and road

**Put a tape in one station, press play, and the other station records it.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-taperadio-10.png" alt="Tape radio, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-taperadio-10-b.png" alt="Tape radio, opened">

</details>

Two stations, both the same. Each sends and each receives, one at a time: they share one frequency.

1. Put a [Magnetic Tape](Tape-Recorder) on both recorders. Both levers down.
2. **At the far end, press record** (the red key). The reels stand still and wait.
3. **Here, press play.** The red lamp lights, the needle rises, and the tape starts a moment later. Over there the green lamp lights and the reels turn.
4. At the end of what is on the tape, both stop. Press stop at the far end, then rewind.

To answer, do it the other way round. Press play while the other one is still sending, and yours waits its turn.

## What to send

- **A program.** `SAVE` it on a [Voltaic-65](Programs-on-tape), carry the tape to the station, and `LOAD` what arrives on another one.
- **Your voice**, from the [voice recorder](Voice-recorder). It arrives louder than it left and a little rough, as radio does.
- Anything else a tape holds. The stations don't know what it is: they copy the sound.

## Setting them apart

Both come in one schematic. Print it, then copy one station with Create's *Schematic and Quill* and put it where you want it. With masts of twelve blocks, programs arrive whole from 3,500 blocks away.

If you change a mast, tune again:

1. Press play here, and turn the sender's **TUNE** until the needle stands highest.
2. Turn the receiver's **TUNE** at the far end until the green lamp lights, then to the middle of where it stays lit.

> **Note:** Radio runs in the game's own time. On a server too busy to keep up, a piece of the tape can go missing on the way. A computer notices: it says TAPE ERROR. Send it again.

## Inside

| Board | Does |
|---|---|
| Sender | a [quartz](Quartz-crystal) swings 1.8 million times a second. A transistor in the supply of the last stage follows the tape, so the carrier grows and shrinks with it |
| Receiver | a tuned circuit, a [JFET](Junction-FET), and two [crystals](Crystal-detector) that take the sound off the carrier. A second JFET holds back whatever is too strong |
| Amplifier | makes 40 times more of the head's millivolts on the way out. Coming in, it drives the head hard, about the 0.6 mA that tape wants |
| Switch | feels on the head's two wires which key is down, and listens before it lets the station talk |

The tape waits because of a clutch between the motor and the reels. The Switch parts it, through a redstone comparator, until there is something to send or to hear.

While a station sends, a relay takes its receiver off the aerial. That is why it can't do both at once.

## See also

| | |
|---|---|
| **[Tape Recorder](Tape-Recorder)** | Magnetises a moving tape with any small current, and gives it back as millivolts. |
| **[Programs on tape](Programs-on-tape)** | SAVE and LOAD with the Tape Recorder, at sixty letters a second. |
| **[Aerial and earth](Aerial-and-earth)** | Get a wire up high, and a rod in the ground. Half of a station's range is here. |
