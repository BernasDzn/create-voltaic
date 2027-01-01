[Things to build](Things-to-build) › Power

**Charges while the wind blows, and cuts itself off when it doesn't.**

A battery wired straight to a dynamo drives it as a motor when the shaft slows down or stops, and empties itself doing it. A [Contactor](Relay-and-Contactor) between them, set to **Cut-out**, stops that. It pulls in by itself once the dynamo stands above the battery, and lets go as soon as current flows back.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-charging-12.png" alt="Stop the shaft: the contactor lets go. Start it again, and it pulls in once the dynamo stands above the battery.">

*Stop the shaft: the contactor lets go. Start it again, and it pulls in once the dynamo stands above the battery.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Stop the shaft and keep the lamp lit

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-charging-12-b.png" alt="The same circuit, solved">

</details>

**What you need:** a dynamo, a contactor, a battery, and a fuse of 40 A at the battery's +. On a single water wheel a [Relay](Relay-and-Contactor) will do in the contactor's place.

1. Hold right-click on the **dynamo** and drag its rheostat to 132 V.
2. Hold right-click on the **contactor** and drag it to *Cut-out, lets no current back*.
3. Its coil goes across the dynamo, its **line** to the dynamo's +, its **load** to the battery's +.

> **Note:** Left at *Normally open* it would hang on: while the contact is closed the battery feeds the coil too, and nothing ever lets go.

## See also

| | |
|---|---|
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Relay and Contactor](Relay-and-Contactor)** | A small current in the coil switches a big one through the contact. The two never touch. |
| **[When the wind drops](When-the-wind-drops)** | A battery beside the dynamo, and a relay that keeps it from running backwards. |
