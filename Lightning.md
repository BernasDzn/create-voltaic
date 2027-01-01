[Wiring and protection](Wiring-and-protection) › Earthing

**What a thunderstorm does to your wires, and how to come through it with everything whole.**

A stroke of lightning is a current: thirty thousand amps as a rule, up to two hundred thousand, for a ten-thousandth of a second. It goes to earth, whatever is in the way. There are two ways it gets at you.

- **It hits the line.** Wires in the open draw a stroke from as far to the side as they are high. All of it then looks for the way to earth, and finds the thinnest insulation on the line.
- **It hits something near.** Its field lifts every open wire for a couple of hundred blocks around by thousands of volts. There is little behind it, but on a line that is earthed nowhere it is enough to break through a winding, and a chip needs far less.

Wires under a roof feel neither.

## In order of what it does for you

| | Against |
|---|---|
| **Earth one side of your supply** at a [stake](Earthing) | nearly everything that strokes nearby do |
| **Earth the machines' frames** | a frame at a deadly voltage |
| **A [Surge Arrester](Surge-Arrester)** beside each machine at the end of an open line | a hit on the line |
| **A lightning rod with an earth wire** | bolts on the roof, and on the line next to it |
| **A [varistor](Varistor)** or a [TVS diode](Transient-suppressor-TVS) across a board's supply pins | the few hundred volts that are left over |
| **A [fuse](Fuse-Box) or a breaker** | what the generator feeds into the damage afterwards |

A fuse alone doesn't save anything from lightning. It melts, but the surge has long gone through.

## The rod

The game's own Lightning Rod draws every bolt within 128 blocks. It takes a wire at its foot: hold a wire spool and click it, then an earth stake.

- Use **medium or heavy** wire. A great stroke melts a light one.
- Give the rod **a stake of its own**, a few blocks away from the others.
- Rods, copper blocks, iron blocks and chains that stand on one another count as one piece.
- Without a wire, the bolt makes its own way: down the wall, or by a spark of up to four or five blocks through the air into a machine under the roof.

> **Warning:** Don't stand next to the stake in a thunderstorm. The ground around it is live for as long as the bolt lasts.

## After the storm

Look for blown fuses and for lamps that stay dark, then for machines that trip the breaker: a winding burnt through to its frame. Break that machine and place it again to rewind it. On a board, goggles name the part that went. A radio crackles with every bolt, and is none the worse for it as long as its aerial isn't hit.

If you would rather have weather that only looks dangerous, set `lightningSurges` to `false` in the mod's config file.

## See also

| | |
|---|---|
| **[Surge Arrester](Surge-Arrester)** | Stands between your line and the earth, does nothing for years, and swallows a lightning stroke. |
| **[Earthing](Earthing)** | Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you. |
| **[Something burned out](Something-burned-out)** | What usually kills what, and how to bring it back. |
