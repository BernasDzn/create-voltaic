[Radio and telephones](Radio-and-telephones) › On the air

**Send four-bit words from one board to another, by radio.**

All of these are among the drafting table's saved layouts, group *Radio*. Join the [grounds](Glossary#ground) of boards that stand together.

**Sending side:** Data Sender → Keyed Valve Transmitter.

1. Set the word on the sender's IN 1 to IN 4.
2. Raise IN 5 (SEND) for half a second. The word goes out once, two bits a second.

**Receiving side, far away:** One-Valve Receiver → Audio Amplifier → Tone Detector → Data Receiver, each OUT 1 into the next IN 1.

**Receiving side, within 60 blocks:** Crystal Carrier Receiver → Data Receiver.

The word stands on the Data Receiver's OUT 1 to OUT 4, and OUT 5 (READY) goes high until the next word begins.

- Tune first: hold the transmitter's key for a [carrier](Glossary#carrier). The Tone Detector's LED should light on the whistle and go dark when you let go.
- The first word after switching on may come out garbled.
- To keep words, clock them into a **4-Bit Register** with READY.
- For more bits at once, run more pairs on different frequencies.

## See also

| | |
|---|---|
| **[Tape radio](Tape-radio)** | Put a tape in one station, press play, and the other station records it. |
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
| **[Transmitters](Transmitters)** | Spark for noise and history, valves for a clean carrier. Both ready to load at the drafting table. |
| **[Receivers](Receivers)** | From a crystal set that needs no supply to a valve set that hears across the map. |
