[Machines to print](Machines-to-print) › Sound and light

**Comes on by itself at dusk and flashes a pattern you set with eight switches.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-lighthouse-10.png" alt="Lighthouse, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-lighthouse-10-b.png" alt="Lighthouse, opened">

</details>

1. Set the pattern: eight switches, eight beats. Up is light.
2. Lever down. The rest is up to the sun.
3. **DUSK** sets how dark it has to be. Right down, it burns by day too.

The eye on the front board needs to see the sky.

## Inside

| Board | Does |
|---|---|
| Eye | a [phototransistor](Phototransistor). A diode after it makes the voltage follow the *logarithm* of the light, so that dusk and noon fit on one knob. An [op-amp](Op-amp-VT741) compares |
| Beats, two | four switches each |
| Pattern | a timer, a [ripple counter](12-stage-ripple-counter-VT14040) and a [selector](8-to-1-selector-VT4151) that looks at one switch after another |
| Drive, two | an [optocoupler](Optocoupler) and an [IGBT](IGBT) for each 100 W lamp at 120 V |

Nothing joins the 12 V side to the 120 V side but light in the optocouplers.

## See also

| | |
|---|---|
| **[Phototransistor](Phototransistor)** | A transistor with a window: light is its base current. |
| **[Op-amp (VT741)](Op-amp-VT741)** | The classic op-amp, for a split supply, with leads to trim its offset. |
| **[IGBT](IGBT)** | A power switch with the easy gate of a MOSFET and the stomach of a big transistor. |
