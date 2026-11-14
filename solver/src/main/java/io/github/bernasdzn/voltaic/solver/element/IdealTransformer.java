package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An ideal transformer: V<sub>p</sub> = n&middot;V<sub>s</sub> and the currents in the inverse
 * ratio, so the power in is the power out at every instant. Terminals: primary +, primary -,
 * secondary +, secondary -. Leakage, winding resistance and the core are separate
 * elements around it.
 */
public class IdealTransformer extends Element {
    private double ratio;
    private double current;

    public IdealTransformer(int p1, int p2, int s1, int s2, double ratio) {
        super(p1, p2, s1, s2);
        if (!(ratio > 0)) {
            throw new IllegalArgumentException("bad ratio " + ratio);
        }
        this.ratio = ratio;
    }

    public double ratio() {
        return ratio;
    }

    /** Primary over secondary turns; the circuit restamps (an on-load tap change). */
    public void setRatio(double ratio) {
        if (ratio != this.ratio) {
            this.ratio = ratio;
            requestRestamp();
        }
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row = s.voltageSourceIndex(vs(0));
        // the unknown j enters the primary at + and leaves at -; n j leaves the secondary at +
        s.stampMatrix(node(0), row, 1);
        s.stampMatrix(node(1), row, -1);
        s.stampMatrix(node(2), row, -ratio);
        s.stampMatrix(node(3), row, ratio);
        s.stampMatrix(row, node(0), 1);
        s.stampMatrix(row, node(1), -1);
        s.stampMatrix(row, node(2), -ratio);
        s.stampMatrix(row, node(3), ratio);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    /** Current into the primary's + terminal. */
    @Override
    public double current() {
        return current;
    }

    /** Current out of the secondary's + terminal. */
    public double secondaryCurrent() {
        return current * ratio;
    }
}
