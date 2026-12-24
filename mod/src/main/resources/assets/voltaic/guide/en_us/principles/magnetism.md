---
title: Coils, iron and magnets
group: fields
order: 1
icon: electromagnet
summary: Current makes magnetism, and changing magnetism makes voltage. Generators, motors and transformers are those two sentences.
tags: magnetism, induction, field, flux, core, saturation, transformer, generator
see: machines/electromagnet, power/transformer, principles/motors
---
**Current makes a magnetic field.** Wind the wire into a coil and the turns add up. Put iron inside and the field grows a thousandfold, for iron passes it on far better than air.

**A changing field makes a voltage.** Move a magnet past a coil, or a coil past a magnet, or keep both still and change the current in a second coil. Only change counts. A field that stands still makes nothing.

| | What changes |
|---|---|
| [Dynamo](item:voltaic:dynamo), [Alternator](item:voltaic:alternator) | the shaft moves the coil |
| [Transformer](item:voltaic:power_transformer) | the current in the first coil |
| [Search coil](guide:parts/search_coil) | iron comes near |

So a transformer on **DC** gives nothing. Its first coil is then only a piece of wire, and burns.

## Iron fills up

Past a certain field, iron has no more to give: it is **saturated**. More current then hardly helps. A dynamo's voltage stops climbing with its field for this reason, and it is also what keeps it from running away.

```curve
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=0
block: dyn dynamo[facing=south] 3 0 0 rpm=128
wire: src.+ dyn.field+
wire: src.- dyn.field-
x: src.voltage 0..240 | Voltage on the field, V
y: dyn.volts | Dynamo, V
steps: 24
settle: 6
caption: At first the voltage follows the field. Then the iron fills up and the line bends over.
```

It also remembers. A little magnetism stays behind when the current stops, and from that bit a dynamo starts itself up again.
