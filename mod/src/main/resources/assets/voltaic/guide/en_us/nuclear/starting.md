---
title: Starting and stopping
icon: field_controller
group: run
order: 1
summary: From cold water to full steam in ten minutes, and back down without breaking anything.
tags: start, startup, critical, criticality, shutdown, scram, procedure, checklist, xenon
see: nuclear/reactor_vessel, nuclear/rod_drive, ready/nuclear
---
## Before you begin

- Fuel in, a drive on each of the five places, all rods in.
- Water up to three quarters at least. Pump it in at any nozzle at the foot, and shut that pump off again.
- The pumps of the loop **running**, on a battery that carries them until your generators do.
- The magnets have current: the drives' goggles say *The magnet holds them*.

## Up

1. **Draw the rods slowly.** A full core of fresh fuel wakes when they are about a fifth out.
2. Before that nothing seems to happen. Watch *Growing by*: it climbs as you get near, and when it stays above zero with the rods standing still, the reaction feeds itself. This is what engineers call **critical**, and it is a good word here.
3. Keep it **between 0.5 and 2**. From a watt to a hundred kilowatts it takes some minutes, and there is no way to hurry that safely.
4. As the heat begins to show, let the rods down a bit. Hold it **under 200 kW** until the water is 190 °C. Cold water without pressure carries little off: with more, steam wraps itself round the tubes, and they shoot up to a thousand degrees.
5. From 180 °C on the boiler takes heat, and the engines start. Now raise it to what they use, 55 kW each. Draw the rods when the water cools, lower them when it gets over 280 °C.

After that you can take your hands off. It [holds itself](guide:nuclear/reactor_vessel#it-holds-itself).

## Down

- **Slowly:** let the rods down with the lever.
- **At once:** cut the magnets' current.
- Either way, **the pumps go on**. After a minute it still makes 4 % of what it made, after ten minutes 2 %, after an hour 1 %. The loop and the boiler carry that off for you as long as the water moves.
- When the water is under 95 °C the lid can come off.

## Starting it again soon after

The rods stand further out than last time. A gas has gathered in the fuel that swallows neutrons: **xenon**. While the reactor runs, it is burnt as fast as it is made. After a stop more of it still comes for some five minutes, and in half an hour most of it is gone. Real ones wait a day or two for that.

> [!WARNING]
> So don't leave it alone after such a start. As the xenon goes, the power creeps up, and the rods must go back in, bit by bit.
