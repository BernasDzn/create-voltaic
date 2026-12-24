---
item: test_fixture
block: test_fixture[facing=south]
group: make
order: 5
summary: Presses a bed of nails on a card and tries every joint.
tags: test, faults, nails
see: boards/fabrication
terminals:
  +: 120 V, 60 W. Low at the back. It needs at least 96 V.
  -: The supply's return.
---
Good cards come out as [Circuit Cards](item:voltaic:circuit_card), ready to lay. Bad ones come out as they went in, with the faults written on: an open, a short, a bad joint. A filter can then tell them apart.

You can lay an untested card too. If it has a fault, so has your circuit.
