---
title: Theatre sign
group: show
order: 3
icon: led_pilot_light
summary: Twenty-eight bulbs that chase each other round a name, or sparkle.
tags: theatre, sign, marquee, lights, chase, chaser, sparkle, show, cinema, random
see: parts/serial_in_register, parts/quad_xor, parts/darlington_array
---
```machine
file: theatre
```

1. Lever down. The lights run round.
2. The switch goes from **RUN** to **SPARKLE**.
3. The knob sets the pace.

## Inside

| Board | Does |
|---|---|
| Control | the knob, the switch and a [timer](guide:parts/timer) |
| Sequence | a [shift register](guide:parts/serial_in_register). Running, it takes a new light in when the last has left. Sparkling, it takes in whether its last two bits differ ([XOR](guide:parts/quad_xor)) |
| Lights, behind the name | a [Darlington array](guide:parts/darlington_array): seven channels, four bulbs on each |
| Letters | a letter on a cover each, and nothing else |

The sparkle looks like chance. It repeats after 127 steps.

To write another name, open the *Theatre letter* boards at the drafting table and change the letter in their [label](guide:parts/label).
