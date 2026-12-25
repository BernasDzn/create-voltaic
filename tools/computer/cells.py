# writes cells.lib: the gates a die is made of, area = transistors
def cell(n, area, pins, out, func):
    s = f'  cell({n}) {{ area : {area};\n'
    for p in pins: s += f'    pin({p}) {{ direction : input; capacitance : 1; }}\n'
    s += f'    pin({out}) {{ direction : output; function : "{func}"; '
    for p in pins:
        s += f'timing() {{ related_pin : "{p}"; intrinsic_rise : 1; intrinsic_fall : 1; rise_resistance : 0.1; fall_resistance : 0.1; }} '
    s += '}\n  }\n'
    return s
t = 'library(die) {\n  delay_model : generic_cmos;\n  time_unit : "1ns"; capacitive_load_unit(1, pf); voltage_unit : "1V"; current_unit : "1mA"; pulling_resistance_unit : "1kohm";\n'
t += cell('INV', 2, 'A', 'Y', "A'")
t += cell('ND2', 4, 'AB', 'Y', "(A B)'")
t += cell('ND3', 6.5, 'ABC', 'Y', "(A B C)'")
t += cell('ND4', 9, 'ABCD', 'Y', "(A B C D)'")
t += cell('NR2', 4, 'AB', 'Y', "(A+B)'")
t += cell('NR3', 6.5, 'ABC', 'Y', "(A+B+C)'")
t += cell('AOI21', 6.5, 'ABC', 'Y', "((A B)+C)'")
t += cell('OAI21', 6.5, 'ABC', 'Y', "((A+B) C)'")
t += cell('AOI22', 9, 'ABCD', 'Y', "((A B)+(C D))'")
t += cell('OAI22', 9, 'ABCD', 'Y', "((A+B) (C+D))'")
t += cell('XOR2', 9, 'AB', 'Y', "(A^B)")
t += cell('XNR2', 9, 'AB', 'Y', "(A^B)'")
t += cell('MX2I', 9, 'ABS', 'Y', "((A S')+(B S))'")
t += '''  cell(DFF) { area : 22; ff(IQ, IQN) { clocked_on : "C"; next_state : "D"; }
    pin(C) { direction : input; clock : true; capacitance : 1; } pin(D) { direction : input; capacitance : 1; }
    pin(Q) { direction : output; function : "IQ"; } pin(QN) { direction : output; function : "IQN"; } }
  cell(CG) { area : 16; clock_gating_integrated_cell : "latch_posedge"; dont_use : true;
    pin(CLK) { direction : input; clock_gate_clock_pin : true; capacitance : 1; } pin(EN) { direction : input; clock_gate_enable_pin : true; capacitance : 1; }
    pin(GCLK) { direction : output; clock_gate_out_pin : true; } }
}
'''
open('cells.lib', 'w').write(t)
