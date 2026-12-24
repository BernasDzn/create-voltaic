---
title: Two alternators on one line
group: power
order: 3
icon: synchroscope
summary: Bring the second one to the same speed and the same moment, then join them.
tags: synchronise, parallel, grid, phase, synchroscope, breaker
see: instruments/synchroscope, power/alternator, principles/ac
---
Two alternators on one line are like two cogs that already turn. Mesh them while their teeth line up and nothing happens. Mesh them any other way and something breaks.

1. An open [Circuit Breaker](item:voltaic:circuit_breaker) between the running line and the new machine.
2. A [Synchroscope](item:voltaic:synchroscope) across it: the line on the right pair, the new machine on the left pair.
3. Run the new shaft a touch fast. The needle creeps round clockwise.
4. As it comes up to twelve o'[clock](term:clock), close the breaker, and take the shaft back to the same speed as the other.

```rig
block: grid creative_ac_source[face=floor,facing=south] 6 0 0 voltage_rms=240 frequency=50 resistance=0.5
block: cb circuit_breaker[face=wall,facing=south] 2 1 0 rating=40 closed=0
block: s synchroscope[face=wall,facing=south] 4 1 0
block: new creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240 frequency=50.2 resistance=0.5
wall:
wire: grid.+ cb.line
wire: cb.load new.+
wire: grid.- new.-
wire: grid.+ s.running+ light
wire: grid.- s.running- light
wire: new.+ s.incoming+ light
wire: new.- s.incoming- light
slider: new.frequency 49.7..50.3 = 50.2 | New machine, Hz
toggle: cb.closed | Close the breaker
read: s.angle | Angle
read: cb.amps | Breaker
read: cb.tripped | Tripped, ?
plot: cb.amps 0..5 | Breaker, A
span: 15
caption: Slow the new one until the needle creeps, and close as it passes the top. Then try it at the bottom.
```

**Let it do it itself:** a comparator reads 15 from the synchroscope when the two are in phase. Run that into the breaker, which closes on a rising signal, and it joins them at the right moment every time.

**Sharing the load.** Once joined they turn as one. How much each gives depends on how hard its shaft pushes, and the [field rheostat](guide:power/alternator) decides which of them supplies the current that [does no work](guide:principles/power_factor).
