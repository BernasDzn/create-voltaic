---
item: stock_port
block: stock_port[facing=south]
group: build
order: 7
summary: A clerk at your warehouse: a program asks it how much there is of a thing, and orders it to an address.
tags: stock link, stock ticker, packager, package, warehouse, storage, logistics, order, request, frogport, computer, count, inventory
see: computers/running_a_factory, ready/factory, computers/meter_port
---
With it a computer does what you do at a Stock Ticker. Right-click one of your warehouse's **Stock Links** with the port in your hand to put it on that network. Then place it on a [backplane or a bus duct](guide:computers/backplane).

| Word | Does |
|---|---|
| `STOCK("IRON INGOT")` | how many there are |
| `ORDER 32,"IRON INGOT","PRESS"` | has 32 packed and sent to the address PRESS |
| `SENT` | how many the last order could send |
| `STOCK$(1)` | what there is most of, `STOCK$(2)` the next, and `""` past the last |

## What things are called

By their names in the game's files, with spaces: `RAW IRON`, `CHARCOAL`, `ANDESITE ALLOY`. That is the same in every language. F3+H shows them under an item's name. Two mods can have a thing of one name. Then write whose you mean, `"CREATE:BRASS SHEET"`, or you get them all.

## How a package finds its way

The address is on the package, and Create does the rest: a **funnel with a package filter** by the belt, a Frogport, a train station. Whatever stands there unpacks it.

- An order comes in one or more packages, as the packager makes them. If there is less than you asked for, all there is goes out, and `SENT` says how much that was.
- Goggles show the last order.

## On the bus

It listens at $9A00, and the page is written to $9A40. The name goes on page 1 and the address on page 2, each with its length first. On page 0, bytes 1 and 2 are how many, and byte 0 is what you want: 1 counts, 2 orders, 3 names. Once byte 0 is 0 again, bytes 1 and 2 have the answer.
