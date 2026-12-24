---
title: Pedestrian crossing
group: line
order: 1
icon: led_pilot_light
summary: Traffic lights that stay green for the cars until somebody presses the button.
tags: traffic lights, crossing, pedestrian, road, street, sequence, johnson
see: parts/johnson_counter, parts/darlington_array
---
```machine
file: crossing
```

1. Lever down. The cars have green.
2. **PRESS** the button at the kerb. WAIT lights.
3. The lights go round once: amber, red, a green for walking, then red with amber and the cars' green again.

## Inside

| Board | Does |
|---|---|
| Clock | a [timer](guide:parts/timer) beats the seconds; a [JK flip-flop](guide:parts/dual_jk) remembers the button |
| Steps | a [Johnson counter](guide:parts/johnson_counter) with ten outputs, of which one is high. [OR gates](guide:parts/quad_or) gather the steps that belong to one lamp |
| Lamps | a [Darlington array](guide:parts/darlington_array) switches the lamps to ground |
| Button | the key and the WAIT lamp |

To change how long a light lasts, change the resistor at the timer, or which steps go to which gate.
