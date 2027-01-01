[Machines to print](Machines-to-print) › Doors and alarms

**Call from outside, talk through the wall, and let the caller in from inside.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-intercom-10.png" alt="Gatehouse with an intercom, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-intercom-10-b.png" alt="Gatehouse with an intercom, opened">

</details>

1. The lever is inside. Down, and the lamp under it lights.
2. Outside, **CALL** sounds the buzzer inside and lights its lamp.
3. Talk at one side, if you have [Simple Voice Chat](Carbon-microphone#your-own-voice), or make any other sound there, and it comes out of the other side's speaker. **VOL** sets how loud.
4. Inside, **OPEN** lets the caller in: the door stands open for some five seconds.

## Inside

| Board | Does |
|---|---|
| Station, one a side | a [carbon microphone](Carbon-microphone), a [JFET op-amp](Dual-JFET-op-amp-VT072) that makes ten times more of it, and an [audio amplifier](Audio-amplifier-VT386) with the speaker |
| Gate, lodge | the keys, the buzzer, and a [Darlington](Darlington-transistor) that a capacitor holds on while the door is open |

What travels between the sides is the sound itself, 8,000 times a second, and not a message that there was one.

The microphone's supply goes through 330 ohms and a big capacitor. Without them the loudspeaker's current shakes the supply, the microphone hears that, and the thing howls.

## See also

| | |
|---|---|
| **[Carbon microphone](Carbon-microphone)** | Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you. |
| **[Audio amplifier (VT386)](Audio-amplifier-VT386)** | A small amplifier that drives a loudspeaker straight from a few millivolts. |
| **[Loudspeaker](Loudspeaker)** | A small loudspeaker, heard about 25 blocks around. |
