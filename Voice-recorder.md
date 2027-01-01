[Machines to print](Machines-to-print) › Sound and light

**Talk to it, wind back, and hear yourself.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-recorder-10.png" alt="Voice recorder, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-recorder-10-b.png" alt="Voice recorder, opened">

</details>

1. Put a [Magnetic Tape](Tape-Recorder) on the recorder. It is printed without one.
2. Lever down. The lamp lights.
3. Press the red key and talk from a step or two away.
4. Press **rewind**, the second key. It stops by itself at the start of the tape.
5. Press **play**, the middle key. **VOL** sets how loud.

To hear your own voice you need the [Simple Voice Chat](Carbon-microphone#your-own-voice) mod. Without it the recorder still hears the world: your steps, a cow, a jukebox, the rain. While you speak it turns all that down.

## Inside

| Part | Does |
|---|---|
| Voice | a [carbon microphone](Carbon-microphone), a [JFET op-amp](Dual-JFET-op-amp-VT072) with one half to record and one to play, and an [audio amplifier](Audio-amplifier-VT386) with the speaker |
| [Tape Recorder](Tape-Recorder) | the head, the tape and the keys |
| Motor | turns the reels at 64 RPM |

- **Recording**, the op-amp rests at 4.2 V. Through 6.8 kilohms that is 0.6 mA in the head, the steady current that tape records best with. The voice swings about it.
- **Playing**, the head gives a few millivolts, and an octave higher twice as many. So the other half of the op-amp makes more of the lows than of the highs.

It speaks a little darker than you do, and hisses a little between the words. That is the tape.

## See also

| | |
|---|---|
| **[Tape Recorder](Tape-Recorder)** | Magnetises a moving tape with any small current, and gives it back as millivolts. |
| **[Carbon microphone](Carbon-microphone)** | Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you. |
| **[Audio amplifier (VT386)](Audio-amplifier-VT386)** | A small amplifier that drives a loudspeaker straight from a few millivolts. |
