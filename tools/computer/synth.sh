#!/bin/sh
# Makes the gates of a chip from its Verilog: synth.sh vt65c02 puts vt65c02.net into the solver's resources.
# Needs yosys (pip install yowasp-yosys brings one, as yowasp-yosys).
set -e
cd "$(dirname "$0")"
work=$(mktemp -d)
cp "$1.v" cells.genlib "$work"
(cd "$work" && python3 "$OLDPWD/cells.py")
sed "s/TOP/$1/g" synth.ys > "$work/run.ys"
(cd "$work" && "${YOSYS:-yowasp-yosys}" -q run.ys > log.txt 2>&1) || { tail -20 "$work/log.txt"; exit 1; }
python3 tonet.py "$work/$1.json" "$1" ../../solver/src/main/resources/io/github/bernasdzn/voltaic/solver/board/"$1.net"
rm -r "$work"
