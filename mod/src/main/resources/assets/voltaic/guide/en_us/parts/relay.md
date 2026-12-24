---
part: RELAY
order: 5
summary: A coil that pulls a switch over. Its contacts are a separate circuit.
tags: coil, contact, changeover, spdt, isolation
leads:
  +: The coil.
  -: The coil's other end. Either way round.
  COM: The moving contact.
  NO: Normally open. Joined to COM while the coil pulls.
  NC: Normally closed. Joined to COM while it doesn't.
see: parts/relay_dpdt, parts/optocoupler, wiring/relay
---
Its value is the coil's voltage. The coil has real resistance and inductance, and the [armature](term:armature) takes a few milliseconds to come over, with a click.

```demo
supply: 12
part: B 1,1 right
part: RL 5,2 right 12
part: R 7,3 right 470
part: E 9,3 down 3
part: R 7,1 right 470
part: E 9,1 up 1
trace: 0,1 1,1
trace: 2,1 4,1
trace: 4,3 4,5
trace: 0,5 9,5
trace: 6,2 11,2
trace: 6,3 7,3
trace: 6,1 7,1
trace: 8,3 9,3
trace: 8,1 9,1
trace: 9,4 9,5
trace: 9,0 12,0 12,5 9,5
pin: VCC 0,1
pin: GND 0,5
pin: VCC 11,2
goal: Make it switch over | E1.glow > 0.3
solve: B1=1 wait=0.3
caption: Press the button and the current moves from one LED to the other.
```

> [!IMPORTANT]
> Put a [diode](guide:parts/diode) across the coil when a transistor drives it, band to the +. The coil's kick kills transistors, and boards.
