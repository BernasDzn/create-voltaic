---
item: outstation
block: outstation[face=floor,facing=south,arm=back,lit=true]
group: room
order: 2
summary: The control room's eye and hand at one machine. Reads it, switches it, turns its knob.
tags: remote terminal, telemetry, sensor, rtu, relay, breaker, remote switch, control room
see: power/control_cabinet, power/mimic_board
terminals:
  control_a: The control line, a pair of light wires from one outstation to the next and to the cabinet. Either way round.
  control_b: The other wire of the pair.
  volts_lead: Only on what sits in one wire, such as a breaker. Wire it to the other pole, and it reads volts and watts too.
---
Put it **on** a machine, or **beside** it on the same floor or wall: then its arm reaches across. The arm shows which block it means, and [goggles](item:create:goggles) say what it reads there.

| On | It reads | It works |
|---|---|---|
| Circuit breaker, earth-leakage breaker, switch, relay, contactor | open or closed, amps, volts on both sides, where a fault is | opens and closes it |
| Fuse box | amps, blown or not | nothing |
| Dynamo, alternator | volts, amps, watts, frequency, how loaded | its field |
| Voltage regulator, field controller, inverter, motor drive, solar charger, Rotation Speed Controller | what it is set to | its knob |
| Battery | charge, amps in and out | nothing |
| Transformer | both sides | its tap |
| Solar panel, thermopile, heater, motor, meters | what flows | nothing |

A fuse, a breaker that has burnt and a dynamo with its field wired elsewhere have nothing to turn or to close, whoever asks.

## The pair of wires

**One pair joins them all.** Go from machine to machine, branch off where it suits you, and end at the [cabinet](item:voltaic:control_cabinet). Which wire is which doesn't matter. Up to 60 outstations hang on one pair.

The cabinet calls each by its number, with short dips in the 36 volts of the line, and the outstation answers with short pulses of current. The green lamp is lit while somebody calls. All of it goes over real wire: cut the pair, and those behind the cut fall silent on the board, one after another.

> [!NOTE]
> In chunks where nobody is near, machines rest and so do their outstations. The board shows those as **At rest**, with the last thing they said.

## Volts at a breaker

A breaker sits in one wire and never sees the other, so its outstation knows amps alone. Run a light wire from the **lead** under the box to the return, the − of the machine behind it, and it reads volts, watts and the distance to a fault as well.
