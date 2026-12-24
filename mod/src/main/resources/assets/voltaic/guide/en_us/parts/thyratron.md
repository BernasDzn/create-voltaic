---
part: THYRATRON
order: 3
summary: A gas-filled valve that fires and won't let go. The valve's answer to an SCR.
tags: valve, gas, trigger, latch, switch, scr
leads:
  A: Anode. To the supply through the load.
  G: Grid. Negative holds it off; let it rise and it fires.
  K: Cathode.
  H: Heater, 6.3 V between the two.
see: parts/scr, parts/neon, parts/triode
---
While the grid is negative enough nothing happens. The moment it isn't, the gas lights up and the [anode](term:anode) falls to about 15 V. The grid has now lost all say. Only when the anode current stops does it go out.

Its value is how many anode volts one grid volt holds back.

```demo
supply: 110
part: B 1,1 right
part: R 4,1 right 2.2k
part: TY 6,4 right 20
part: R 3,4 right 47k
trace: 0,1 1,1
trace: 4,1 2,1
trace: 5,1 6,1 6,3
trace: 6,2 8,2
trace: 1,4 3,4
trace: 4,4 5,4
trace: 6,5 7,5
trace: 6,5 6,7 5,7
trace: 7,4 9,4
pin: VCC 0,1
pin: GND 5,7
pin: IN 1,4 GRID
pin: IN 9,4 HEATER
pin: OUT 8,2
drive: HEATER = 6.3
drive: GRID = -12
warm: 12
toggle: B1 | Supply
slider: GRID -12..2 = -12 | Grid, V
read: OUT1 | Anode, V
read: R1.amps | Anode current, A
goal: Fire it, then take the grid back down | GRID < -10 and R1.amps > 0.03
solve: B1=1 wait=0.3
solve: GRID=2 wait=0.3
solve: GRID=-12 wait=0.3
caption: Switch on the supply, raise the grid until it fires, then try to stop it with the grid.
```

On AC it goes out by itself at every zero, and fires again when the grid allows. That is a dimmer.
