---
part: POLYFUSE
summary: A fuse that trips when it gets hot and heals when it cools.
tags: resettable, ptc, fuse, overcurrent, protection, trip
---
Below its value, the current it **holds**, it is a small resistance. Past about twice that, it heats until its polymer swells and its resistance jumps a thousandfold. A trickle keeps it hot, so it stays tripped until the power goes off.

```demo
supply: 12
part: PF 1,2 right 0.5
part: LB 5,2 down 12
part: S 3,2 down
part: R 4,3 down 8
trace: 0,2 1,2
trace: 3,2 2,2
trace: 5,2 3,2
trace: 6,2 5,2
trace: 4,3 3,3
trace: 4,4 5,4
trace: 3,4 4,4
pin: IN 0,2
pin: OUT 6,2
pin: GND 3,4
drive: IN1 = 12
toggle: S1.set | Short the output through 8 Ω
read: PF1.amps | Current, A
plot: OUT1 | After the fuse, V
span: 20
goal: Trip it | PF1.glow > 0.5
solve: S1.set=1 wait=15
caption: Trip it, then clear the short. The lamp stays off: click IN1 to cut the power for ten seconds or so, and then back on.
```

## Wiring it

In series with the supply, either way round. Choose a value above the normal current.

| | [Glass fuse](guide:parts/fuse) | Polyfuse |
|---|---|---|
| After a fault | Replace it | Power off, wait, power on |
| When tripped | Open | Still passes a few milliamps |
| At twice its rating | Blows | Trips in seconds |

> [!NOTE]
> Tripped is not off. Don't count on it to make a line safe to touch.
