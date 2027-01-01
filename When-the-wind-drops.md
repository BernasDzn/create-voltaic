[Lessons](Lessons) › More than one lamp

**A battery beside the dynamo, and a relay that keeps it from running backwards.**

Wire a battery **beside** the dynamo, + to + and − to −. While the dynamo pushes harder than the battery, current flows into it. When the wind drops, it flows out again and the lamp stays lit.

A battery needs a little more than its own 120 V to fill. So turn the dynamo up: **hold right-click on it and drag** its rheostat to 132 V. (A [nickel-iron](Nickel-Iron-Battery) one wants 144 V.) Even one water wheel fills it that way, slowly, and the battery can then run a heater that the wheel never could.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-store-14.png" alt="Turn it down, or slow the shaft, and the current turns round: now the battery drives the dynamo as a motor, and empties itself doing it.">

*Turn it down, or slow the shaft, and the current turns round: now the battery drives the dynamo as a motor, and empties itself doing it.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Find the setting where the battery neither fills nor empties

That last part is the trouble. The cure is a **[Relay](Relay-and-Contactor)** with its coil across the dynamo and its contact in the + wire between the two, line towards the dynamo. Hold right-click on it and drag it to **Cut-out**: it closes when the dynamo stands above the battery, and opens as soon as current comes back. [Try the whole thing](A-battery-that-looks-after-itself).

## See also

| | |
|---|---|
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Relay and Contactor](Relay-and-Contactor)** | A small current in the coil switches a big one through the contact. The two never touch. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
