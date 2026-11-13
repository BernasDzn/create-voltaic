# Gauge models (ammeter, voltmeter, gauge/needle)

## Placement
- `block/ammeter` and `block/voltmeter` face NORTH: the case sits against the south side of the
  block space (z 13–16 px, back face culls `south`) and the dial looks north (dial face at z 12.5).
- Both use the same geometry; only the dial texture differs (`ammeter_dial` / `voltmeter_dial`).

## Needle partial `block/gauge/needle`
- **Pivot: (8, 8, 12.5) px**, i.e. (0.5, 0.5, 0.78125) in block units. This is the dial centre on the
  dial plane. Rotate about the **Z axis** (north–south).
- At 0° the needle points straight up, which is mid-scale.
- The printed scale spans **−60° (zero, left end) to +60° (full scale, right end)** as seen from the
  front. In model space, a positive rotation about +Z swings the tip toward −X, which is the
  viewer's right when looking at the north-facing dial. Renders `gauge-needle-m60.png`,
  `gauge-needle-0.png` and `gauge-needle-60.png` show −60°, 0° and +60°.
- So for a reading `f` in [0, 1]: `angleZ = -60 + 120 * f` degrees, applied in the north-facing
  model frame before the block's facing rotation.
- The ammeter's last ~15° of scale is printed red (overload zone).

## Item display
- The block models carry `display` transforms so the block item shows the dial in the GUI
  (`gui` rotation [20, 160, 0]). In-hand transforms are best-effort; check them in game.
