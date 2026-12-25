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

Right-click the scope to open it. Hover over anything for what it does, and over the tube to read the traces there.

| Control | Does |
|---|---|
| **Autoset** | Fits every trace to the tube and picks a timebase. Press this first. |
| **Stop**, **Run** | Stop, then **drag the picture** to look back through five minutes. |
| **Single** | Waits for the next trigger, catches it, stops. |
| **CH 1** to **CH 4** | Shows or hides a channel. |
| **Volts/div**, **Amps/div** | What one square of the tube is worth. |
| **Position** | Moves the trace. Its numbered tag beside the tube can be dragged as well. |
| **Time/div** | 1 ms to 30 s a square. The wheel over the tube turns it too. |
| **Trigger** | Which channel starts the picture, at what level (the **T** tag, which can be dragged) and on which slope. **Auto** rolls on when nothing triggers, **Hold** keeps the last picture. |
| wave, chart | Under Time/div: the wave itself, or its RMS value over time like a chart recorder. |
| **Math** | Channels 1 × 2 or 3 × 4. With volts on one and amps on the other it gives real power, apparent power and the power factor. |

Drag a knob up or down, scroll over it, or click its figure to type one. The cards along the bottom say what each probe reads and where it is; the × there unplugs it.

> [!TIP]
> Something tripped and you missed it? Stop the scope and drag back. It was recording.

## Try it

1. Clip a probe on a dynamo's + and −, and plug it in.
2. Sneak-clamp a second probe on the dynamo's +, and plug that in too.
3. Press **Autoset**. CH 1 shows about 120 V, CH 2 the load's current.
4. Press **1×2** under Math for the power.
