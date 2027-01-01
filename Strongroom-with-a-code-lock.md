[Machines to print](Machines-to-print) › Doors and alarms

**Four digits open the door. Three wrong ones lock the keys and sound the alarm.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-vault-10.png" alt="Strongroom with a code lock, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-vault-10-b.png" alt="Strongroom with a code lock, opened">

</details>

1. Lever down.
2. Key in **2 5 8 0**. The door stands open for five seconds.
3. A wrong digit starts the code over. Three wrong ones lock the keys for ten seconds, with the alarm sounding.

There is no lock on the way out, but a lever inside is a good idea.

## Set your own code

The code is four wires. Take off the case behind the keys and find the *Vault lock* board. Its inputs **S1** to **S4** are the four digits in order; each goes to the pin of one key: **K0** to **K9** on the two key boards. Cut them and wire them to the keys you like. The same key twice is fine.

## Inside

| Board | Does |
|---|---|
| Keys, two | twelve keys; any of them also pulls the ANY line |
| Lock | a [counter](4-bit-counter-VT4161) of the digits that were right; a [selector](8-to-1-selector-VT4151) looks at the one key that is right next |
| Guard | a [dual timer](Dual-timer-VT556) holds the door open and the keys shut; a [Johnson counter](Ten-output-counter-VT14017) counts the mistakes |
| Status | OPEN, LOCKED, ALARM and the buzzer |

A redstone comparator behind the guard's board reads its first output and opens the door.

## See also

| | |
|---|---|
| **[8-to-1 selector (VT4151)](8-to-1-selector-VT4151)** | Picks one of eight inputs, or stands in for any gate of three inputs. |
| **[Dual timer (VT556)](Dual-timer-VT556)** | Two timers in one package. |
| **[Redstone](Redstone)** | Which blocks obey a signal, and which give one. |
