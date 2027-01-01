[Radio and telephones](Radio-and-telephones) › Television

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-television_set.png" alt="Television Set" width="320" align="right">

**Six knobs and a tube. The beam draws what comes in, line by line, on channel 1 to 5 or from a wire.**

**Right-click** switches it on. Its valves take a few seconds to warm up.

Somebody has been at the knobs of this one. A station sends its test card on channel 1: get it to stand.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-television_set-21.png" alt="Weaken the station and see the snow come. Turn a hold too far down and the picture rolls or falls to stripes.">

*Weaken the station and see the snow come. Turn a hold too far down and the picture rolls or falls to stripes.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get a picture that stands

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-television_set-21-b.png" alt="The same circuit, solved">

</details>

## Its knobs

Hold right-click on a knob and drag. From the left:

| Knob | What it does |
|---|---|
| **Channel** | the picture socket, then channel 1 to 5 |
| **Volume** | how loud |
| **Contrast** | how far white is from black |
| **Brightness** | how light black is |
| **Line hold** | how long the beam takes for a line by itself |
| **Field hold** | how long it takes from top to bottom by itself |

Leave the holds in the middle unless something is wrong. The set runs its beam by itself, a little too slowly, and each pulse from the station makes it start the next line in time. When the pulses drown in snow, or a hold is so low that the beam is through before the pulse comes, nothing keeps it in step.

## What is wrong with the picture

| You see | Why |
|---|---|
| Nothing but snow | no station on this channel, or no aerial |
| A picture in snow | the station is weak: a higher aerial, or one that [points at it](Television-Aerial) |
| It rolls | field hold too low |
| It falls to slanted stripes | line hold too low |
| Small, dark, and a black rim | too little voltage |
| Two pictures at once | two stations on one channel, or two cameras on one wire |
| Nothing at all, and no snow | no power. More than 168 volts blows its fuse: switch it off and on again once the voltage is right |

A comparator behind it reads the strength of its station, 0 to 15, a step for each doubling. The set lights the room while it is on.

## How it draws

There is one beam. It goes over the glass from left to right, 1,250 times a second, and its current says how bright each point is. In one tick of the game it draws every other line, in the next tick the lines between them: 125 in all.

You see them all at once for the same reason as with a real set: the glass goes on glowing for a little while.

A set that nobody is near does nothing, so a house full of them costs no speed while you are away.

## Terminals

| Terminal | What it is for |
|---|---|
| **mains A** | 120 volts, AC or DC, either way round. It draws 90 W. |
| **mains B** | The other side of the mains. |
| **picture in** | A camera's picture out, by wire. Turn the first knob to **Picture socket** to see it. |
| **picture in, screen** | The other wire of that pair. |
| **aerial A** | From a [Television Aerial](Television-Aerial), or straight from a transmitter. |
| **aerial B** | The other wire of the aerial. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-television_set-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 3 × Oak Planks, Glass, 2 × Glowstone Dust, Power Pentode, Board Loudspeaker, [Light Copper Wire](Wires) | Television Set |

## See also

| | |
|---|---|
| **[Television Aerial](Television-Aerial)** | The H on the roof. For sending and for receiving: high up, in the clear, and pointed at the other one. |
| **[Television Camera](Television-Camera)** | It looks at the world where you point it, and gives a picture and the sound on two wires. |
| **[Television studio](Television-studio)** | A stage, a camera and a transmitter with its mast, and a cottage where somebody watches. |
