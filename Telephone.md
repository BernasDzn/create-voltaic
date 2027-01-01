[Radio and telephones](Radio-and-telephones) › Telephones

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-telephone.png" alt="Telephone" width="320" align="right">

**Lift it, dial two digits, and somebody's bell rings. Two wires to an exchange are all it needs.**

It has no battery. The [exchange](Line-Selector) sends it what it needs over the same two wires that carry the voice, the pulses of the dial and the ringing.

## Calling somebody

1. **Right-click** the telephone. The handset is at your ear, and you hear a steady tone: the exchange is listening.
2. Aim at a hole in the dial and right-click. Two digits make a number. You can click the second one while the first still runs back.
3. *Tuut, tuut*: it rings over there. When they lift theirs, talk.
4. Right-click it anywhere beside the dial to hang up.

The number in the middle of the dial is its own.

| You hear | which means |
|---|---|
| a steady tone | dial |
| a long tone every three seconds | it rings at the other end |
| short tones, quickly | they are on another call, or have hung up |
| very short tones | there is no line with that number |
| nothing at all | no battery at the exchange, or a wire is off |

The cord is five blocks long. Go further and you have hung up.

## Talking

With [Simple Voice Chat](Carbon-microphone#your-own-voice) you talk as you always do, and it goes down the line: both at once, and nobody else hears it but by standing near. Without that mod a telephone still carries every sound of the game that is near its handset.

**Sneak and right-click** to lay the handset beside the telephone, off its hook. Now it hears the room, and the room hears it. Sneak and click again to hang up.

A telephone hears its own voice too, a little. A game plays sound half a second late, and that would come back as an echo, so the earpiece leaves out what it knows to be its own.

## With redstone

A comparator behind it reads **15** while it rings, **7** while the handset is off the hook, and 0 at rest. A lamp by the bed, a horn in the yard, or a door that opens to a call.

## What is in it

The bell hangs on the line behind a capacitor, so only the ringing gets through to it, 25 swings a second. The hook connects the rest: a [carbon microphone](Carbon-microphone), and an earpiece that sits between the line and a copy of it made of a resistor and a capacitor. The microphone sends as much into the one as into the other, so the earpiece hears next to nothing of it, and all of what comes from outside.

The dial breaks the line as many times as the digit says, ten times a second, and ten times for a 0. That is the whole language it speaks with the exchange.

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | One wire of its line. Either way round will do. |
| **line B** | The other one. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-telephone-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Headphones, Carbon Microphone, 3 × [Phenolic Resin](Materials-and-baths), Cogwheel, Brass Casing, Bell, [Light Copper Wire](Wires) | Telephone |

## See also

| | |
|---|---|
| **[Line Selector](Line-Selector)** | The switch of a telephone exchange. One for every telephone, side by side, and a 48 V battery. |
| **[Telephone exchange](Telephone-exchange)** | Eight lines, two phone booths, and the relays and shafts that find the number behind the front. |
| **[Voice radio](Voice-radio)** | Two stations, no wires between them. Talk into one and it comes out of the other, both ways at the same time. |
