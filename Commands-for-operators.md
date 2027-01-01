[Something is wrong](Something-is-wrong) › Speed

**Look into circuits and string wires without a spool.**

| Command | It does |
|---|---|
| `/voltaic grid` | lists the circuits in this dimension, and names the boards that run in slow motion |
| `/voltaic connect <from> <terminal> <to> <terminal> [light, medium or heavy]` | strings one wire |
| `/voltaic job <structure> [fault]` | sets down a machine with a [repair order](Repair-jobs) where you stand, with a fault of your choice or by chance |
| `/voltaic probe <scope> <channel> voltage <a> <terminal> <b> <terminal>` | puts a scope channel across two terminals |
| `/voltaic probe <scope> <channel> current <a> <terminal>` | puts a scope channel into a wire |

**Terminal numbers.** 0 is + and 1 is −. On a block with two pairs, 2 and 3 are the second pair's + and −. On something that sits in a wire, 0 is the line side and 2 the load side. On a relay, 0 and 1 are the coil, 2 the contact's line and 4 its load.

## See also

| | |
|---|---|
| **[It runs slowly](It-runs-slowly)** | Goggles say a circuit runs behind real time. What costs the most, and what to do about it. |
| **[Oscilloscope](Oscilloscope)** | Draws voltage and current against time on four channels, and remembers the last five minutes. |
