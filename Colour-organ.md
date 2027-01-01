[Machines to print](Machines-to-print) › Sound and light

**Play its note blocks, and three coloured windows light up with the pitch and the loudness.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-organ-10.png" alt="Colour organ, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-organ-10-b.png" alt="Colour organ, opened">

</details>

1. Lever down.
2. Play the buttons along the front: thirteen notes of a major scale. Low notes light the red window, middle ones the green, high ones the blue.
3. **GAIN** sets how much of the sound it takes.

It hears anything loud enough nearby: put a jukebox beside it. A chord lights more than one window.

## Inside

One board, and nothing on it is a chip.

| Stage | Does |
|---|---|
| Microphone, JFET, NPN | turn the sound into a volt or two |
| Three filters | a transistor each, which two resistors and two capacitors make ring at one pitch and stay quiet at others |
| Three pumps | two diodes and a capacitor hold the peaks |
| Three [Darlingtons](Darlington-transistor) | give the lights what the capacitor says |

The lights are LEDs. A note is over in a quarter of a second, when a filament has hardly begun to glow.

## See also

| | |
|---|---|
| **[Carbon microphone](Carbon-microphone)** | Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you. |
| **[Junction FET](Junction-FET)** | A transistor that is on until you pull its gate below its source. |
| **[Darlington transistor](Darlington-transistor)** | Two transistors in one package: a milliamp in, amps out. |
