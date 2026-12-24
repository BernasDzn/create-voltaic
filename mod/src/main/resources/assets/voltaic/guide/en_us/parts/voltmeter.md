---
part: VOLTMETER
order: 6
summary: A needle on the board. Shows the voltage across it.
tags: meter, panel, needle, gauge, display
see: parts/ammeter, instruments/voltmeter
---
Its value is the full scale. It draws a milliamp there, which a weak signal may feel. The needle swings and settles as a real movement does, and you read it on the placed board.

```demo
supply: 12
part: T 1,1 down 10k
part: VM 3,1 down 15
trace: 0,0 1,0 1,1
trace: 1,2 2,2 2,0 3,0 3,1
trace: 1,3 1,4 0,4
trace: 3,3 3,4 1,4
pin: VCC 0,0
pin: GND 0,4
slider: T1.set 0..1 = 0.5 | Knob
read: VM1.volts | Reading, V
```

If a board has panel meters, a comparator beside it reads the highest of them instead of the OUT pin.
