---
item: oscilloscope
items: scope_probe
block: oscilloscope[face=floor,facing=south]
group: bench
order: 1
summary: Draws voltage and current against time on four channels, and remembers the last five minutes.
tags: scope, probe, trigger, waveform, channel, trace, math
see: bench/function_generator, instruments/multimeter
---
It has no wiring of its own. Its [Scope Probes](item:voltaic:scope_probe) reach 48 blocks and never load the circuit.

## Probing

- **Voltage:** right-click one terminal for the tip, then another for the ground lead, both on the same circuit.
- **Current:** sneak-right-click a terminal to clamp round its wires. It reads the current flowing *into* that terminal, so a generator's + reads negative while it supplies something.
- **Plug it in:** right-click the oscilloscope. It takes the first free channel.
- Sneak-right-click the air to unclip a probe.

## The screen

Right-click the scope to open it. Hover over anything for what it does.

| Control | Does |
|---|---|
| **RUN** | Live. Click again to stop, then **drag the trace** to look back through five minutes. |
| **SINGLE** | Waits for the next trigger, catches it, stops. |
| **AUTO** | Fits every trace to the screen and picks a timebase. Press this first. |
| **− +** by a channel | Volts or amps per division. ▲ ▼ move the trace, × unplugs the probe. |
| **TIME** | 1 ms to 30 s per division. |
| **WAVE / RMS** | The waveform itself, or its RMS value over time like a chart recorder. |
| **TRIG** | Which channel and slope start the picture. AUTO rolls when nothing triggers, NORMAL keeps the last one. |
| **LEVEL** | The voltage it triggers at. |
| **MATH** | CH1 × CH2 or CH3 × CH4. With volts on one and amps on the other it gives real power, apparent power and the power factor. |

> [!TIP]
> Something tripped and you missed it? Stop the scope and drag back. It was recording.

## Try it

1. Clip a probe on a dynamo's + and −, and plug it in.
2. Sneak-clamp a second probe on the dynamo's +, and plug that in too.
3. Press **AUTO**. CH1 shows about 120 V, CH2 the load's current.
4. Turn **MATH** on for the power.
