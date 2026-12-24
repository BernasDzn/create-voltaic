---
item: loop_aerial
block: loop_aerial[facing=south]
height: 2
group: aerial
order: 1
summary: Hears a station edge-on and goes deaf face-on. Turn it to find where a transmitter is.
tags: direction finding, bearing, null, antenna, frame
see: radio/receiving, radio/aerials
terminals:
  +: To the receiver's AERIAL post.
  -: Back to the receiver's EARTH post.
---
Four turns of wire on a frame that turns. The loop is the coil of the receiver's own tuned circuit, so use the **Loop Receiver** layout, which has the capacitor for it.

1. Bring the reaction up until it just oscillates, about 8 %.
2. Sweep the first dial for the whistle, then turn the second, near the aerial post, for the loudest.
3. **Right-click the loop** to turn it 5° clockwise, sneak to turn it back, until the station **fades out**. The pointer now aims along the line to the transmitter, one way or the other.
4. Do it again from somewhere else. The two lines cross at the transmitter.

It is a weak aerial: stay within about fifty blocks of a valve transmitter. The fade is sharpest on a station with a plain vertical aerial.
