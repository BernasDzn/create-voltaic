---
title: Voice recorder
group: show
order: 5
icon: tape_recorder
summary: Talk to it, wind back, and hear yourself.
tags: record, tape, voice, playback, microphone, speaker, simple voice chat
see: radio/tape_recorder, parts/microphone, parts/audio_amp
---
```machine
file: recorder
```

1. Put a [Magnetic Tape](item:voltaic:magnetic_tape) on the recorder. It is printed without one.
2. Lever down. The lamp lights.
3. Press the red key and talk from a step or two away.
4. Press **rewind**, the second key. It stops by itself at the start of the tape.
5. Press **play**, the middle key. **VOL** sets how loud.

To hear your own voice you need the [Simple Voice Chat](guide:parts/microphone#your-own-voice) mod. Without it the recorder still hears the world: your steps, a cow, a jukebox, the rain. While you speak it turns all that down.

## Inside

| Part | Does |
|---|---|
| Voice | a [carbon microphone](guide:parts/microphone), a [JFET op-amp](guide:parts/opamp_jfet) with one half to record and one to play, and an [audio amplifier](guide:parts/audio_amp) with the speaker |
| [Tape Recorder](guide:radio/tape_recorder) | the head, the tape and the keys |
| Motor | turns the reels at 64 RPM |

- **Recording**, the op-amp rests at 4.2 V. Through 6.8 kilohms that is 0.6 mA in the head, the steady current that tape records best with. The voice swings about it.
- **Playing**, the head gives a few millivolts, and an octave higher twice as many. So the other half of the op-amp makes more of the lows than of the highs.

It speaks a little darker than you do, and hisses a little between the words. That is the tape.
