---
item: television_set
block: television_set[facing=south]
group: television
order: 4
summary: Six knobs and a tube. The beam draws what comes in, line by line, on channel 1 to 5 or from a wire.
tags: television, tv, set, screen, tube, watch, picture, channel, volume, contrast, brightness, hold, snow, roll, monitor, crt
see: radio/television_aerial, radio/television_camera, ready/studio
terminals:
  mains_a: 120 volts, AC or DC, either way round. It draws 90 W.
  mains_b: The other side of the mains.
  picture_in_a: A camera's picture out, by wire. Turn the first knob to **Picture socket** to see it.
  picture_in_b: The other wire of that pair.
  aerial_a: From a [Television Aerial](guide:radio/television_aerial), or straight from a transmitter.
  aerial_b: The other wire of the aerial.
---
**Right-click** switches it on. Its valves take a few seconds to warm up.

Somebody has been at the knobs of this one. A station sends its test card on channel 1: get it to stand.

```rig
tick: 0.05
block: ac creative_ac_source[facing=south] -2 0 0 voltage_rms=120 frequency=60
block: tv television_set[facing=south] 0 0 0 station=2000 line_hold=0
wire: ac.+ tv.mains_a light
wire: ac.- tv.mains_b light
zoom: 1.5
yaw: 0
pitch: 8
slider: tv.station 2..5000 log = 2000 | Station, µV
slider: tv.channel 0..5 = 1 | Channel
slider: tv.line_hold 0..20 = 0 | Line hold
slider: tv.field_hold 0..20 = 10 | Field hold
slider: tv.contrast 0..20 = 10 | Contrast
slider: tv.brightness 0..20 = 10 | Brightness
slider: ac.voltage_rms 80..150 = 120 | Mains, V
read: tv.steady | Picture stands, %
goal: Get a picture that stands | tv.steady > 95
solve: tv.line_hold=10 wait=20
caption: Weaken the station and see the snow come. Turn a hold too far down and the picture rolls or falls to stripes.
```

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
| A picture in snow | the station is weak: a higher aerial, or one that [points at it](guide:radio/television_aerial) |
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
