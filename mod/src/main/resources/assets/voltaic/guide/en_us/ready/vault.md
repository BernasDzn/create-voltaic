---
title: Strongroom with a code lock
group: door
order: 1
icon: minecraft:iron_door
summary: Four digits open the door. Three wrong ones lock the keys and sound the alarm.
tags: vault, code, lock, door, keypad, password, safe, bank, security, combination
see: parts/selector_8to1, parts/dual_timer, create/redstone
---
```machine
file: vault
```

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
| Lock | a [counter](guide:parts/counter_4bit) of the digits that were right; a [selector](guide:parts/selector_8to1) looks at the one key that is right next |
| Guard | a [dual timer](guide:parts/dual_timer) holds the door open and the keys shut; a [Johnson counter](guide:parts/johnson_counter) counts the mistakes |
| Status | OPEN, LOCKED, ALARM and the buzzer |

A redstone comparator behind the guard's board reads its first output and opens the door.
