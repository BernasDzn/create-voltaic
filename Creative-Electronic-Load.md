[Creative test bench](Creative-test-bench) › Loads

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/bench-electronic_load.png" alt="Creative Electronic Load" width="320" align="right">

**Draws exactly what you tell it, to test generators, batteries and lines.**

| Mode | It |
|---|---|
| **CR** | is a resistor |
| **CC** | draws a set current, as long as there is about a volt to work with |
| **CP** | draws a set power, whatever the voltage |

The panel shows its curve and where it is working on it.

Constant power is how a switched-mode supply or a regulated motor behaves, and it has a trap: as the voltage sags it draws *more* current, which makes the voltage sag further. Past a point a weak line collapses.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/bench-electronic_load-22.png" alt="120 V behind 1 Ω can give 3.6 kW and no more.">

*120 V behind 1 Ω can give 3.6 kW and no more.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Find where the supply collapses

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/bench-electronic_load-22-b.png" alt="The same circuit, solved">

</details>

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Across the supply under test. Either way round, and on AC. |
| **−** | The other side. |
