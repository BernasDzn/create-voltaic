/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.guide;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import io.github.bernasdzn.voltaic.content.acmachines.RectifierBlock;
import io.github.bernasdzn.voltaic.content.acmachines.RectifierBlockEntity;
import io.github.bernasdzn.voltaic.content.alternator.AlternatorBlock;
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlock;
import io.github.bernasdzn.voltaic.content.capacitor.CapacitorBankBlock;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlock;
import io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlock;
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlock;
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlockEntity;
import io.github.bernasdzn.voltaic.content.inverter.MotorDriveBlock;
import io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlock;
import io.github.bernasdzn.voltaic.content.fieldcontrol.VoltageRegulatorBlock;
import io.github.bernasdzn.voltaic.content.fuse.FuseBoxBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlockEntity;
import io.github.bernasdzn.voltaic.content.lamp.Filament;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.content.lamp.LampBulb;
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock;
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlockEntity;
import io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlock;
import io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlock;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlock;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlock;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlockEntity;
import io.github.bernasdzn.voltaic.content.solar.SolarBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarChargerBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarChargerBlockEntity;
import io.github.bernasdzn.voltaic.content.solar.SolarPanelBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarPanelBlockEntity;
import io.github.bernasdzn.voltaic.content.solar.SunTrackerBlock;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlock;
import io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock;
import io.github.bernasdzn.voltaic.content.television.SetBlock;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileBlock;
import io.github.bernasdzn.voltaic.content.switchboard.RelayBlock;
import io.github.bernasdzn.voltaic.content.switchboard.SolenoidSwitchBlock;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlock;
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FaceMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.solar.Sky;
import io.github.bernasdzn.voltaic.solver.solar.SolarCells;
import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import java.util.ArrayList;
import java.util.List;
import io.github.bernasdzn.voltaic.solver.surge.Stroke;
import io.github.bernasdzn.voltaic.solver.surge.Surge;
import io.github.bernasdzn.voltaic.solver.surge.SurgeDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One electrical block of a {@link RigBench}: its grid device, made by the block itself, and what
 * its block entity would do about it each tick. {@link #state()} and {@link #clientData()} are what
 * a client would have been sent, so the page draws the block with its own model and renderer and
 * reads it with its own goggle text.
 */
public final class RigPart {
    public final String name;
    public final BlockPos pos;
    private final ElectricalBlock block;
    private final long auxId;
    private BlockState state;
    private ElectricalGrid grid;
    private Device device;
    @Nullable
    private Device aux;

    /** Shaft speed, RPM: driven for a generator, found for a motor. */
    private double rpm;
    /** How hard a motor's shaft is loaded, 0 to 1 of its rating. */
    private double load;
    private double motorTarget;
    /** A heater's warmth, a resistor bank's or a transformer's temperature. */
    private double heat;
    private double notch;
    /** The knobs of an inverter or motor drive, and the redstone it gets. */
    private double setting = InverterLink.HZ, charge = 132;
    private int signal;
    /** Of a solar panel: the time of day, the rain, percent of it that lies in the shade, and how far a tracker has turned. */
    private double hour = 12, rain, shaded, turned;
    /** Of a Tesla coil: what was last seen of it. */
    private TeslaCoilBlockEntity.Seen seen = TeslaCoilBlockEntity.Seen.NONE;
    private boolean powered;
    private boolean testing;
    private boolean touched;
    private boolean struck;
    /** Of a telephone: the number a click on "dial" dials, that of its own line, and for how long its bell counts as ringing. */
    private int dials, number = -1;
    private int rings;
    /** What a television set makes of its station. */
    @Nullable
    private RigTelevision television;
    @Nullable
    private CompoundTag settings;

    RigPart(String name, BlockPos pos, BlockState state, long auxId) {
        this.name = name;
        this.pos = pos;
        this.state = state;
        this.auxId = auxId;
        block = (ElectricalBlock) state.getBlock();
        if (block instanceof CreativeSourceBlock c) {
            settings = c.kind().defaults();
        }
        if (block instanceof MotorDriveBlock) {
            setting = 0;
        }
        television = block instanceof SetBlock ? new RigTelevision() : null;
        heat = block instanceof ResistorBankBlock ? ResistorBankBlockEntity.AMBIENT_C : 0;
    }

    void join(ElectricalGrid grid) {
        this.grid = grid;
        long id = pos.asLong();
        if (block.auxPortStart(state) >= 0) {
            Device[] both = block.createDevices(id, auxId, state);
            device = both[0];
            aux = both[1];
            grid.addDevice(aux);
        } else {
            device = block.createDevice(id, state);
        }
        if (block.hasFrame(state)) {
            Frame.fit(device, block.frameRating(state));
            device.frame().setFooting(Double.POSITIVE_INFINITY);
        }
        grid.addDevice(device);
        if (device instanceof SwitchDevice sw && state.hasProperty(KnifeSwitchBlock.OPEN)) {
            sw.setClosed(!state.getValue(KnifeSwitchBlock.OPEN));
        }
        if (device instanceof TransformerDevice t) {
            t.setTap(state.getValue(PowerTransformerBlock.TAP) - TransformerDevice.MAX_TAP);
        }
        if (device instanceof CapacitorBankDevice c) {
            c.setSteps(state.getValue(CapacitorBankBlock.STEPS));
        }
        if (device instanceof SolarPanelDevice) {
            sun();
        }
        if (device instanceof EarthElectrodeDevice e) {
            e.setSoil(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1, 100);
        }
    }

    public BlockState state() {
        return state;
    }

    public Device device() {
        return device;
    }

    /** Shaft speed for the block's model, RPM. */
    public float shaftRpm() {
        return (float) rpm;
    }

    // ---- terminals ------------------------------------------------------------------

    /** What a page calls block terminal {@code t}: "+", "line", "field+", "earth"... */
    public static String terminalKey(ElectricalBlock block, BlockState state, int t) {
        if (block.isFrameTerminal(state, t)) {
            return "earth";
        }
        String label = block.terminalLabel(state, t);
        if (label != null) {
            String s = label.substring(label.lastIndexOf('.') + 1);
            return s.replaceAll("_(pos|positive)$", "+").replaceAll("_(neg|negative)$", "-");
        }
        if (!block.hasTerminal(state, t ^ 1)) {
            return block.portCount(state) == 1 ? "post" : t / 2 == 0 ? "line" : "load";
        }
        String pole = t % 2 == 0 ? "+" : "-";
        return block.portCount(state) > 1 ? t / 2 + 1 + pole : pole;
    }

    /** Every terminal a wire can go on, by index. */
    public static List<Integer> terminals(ElectricalBlock block, BlockState state) {
        List<Integer> out = new ArrayList<>();
        for (int t = 0; t < block.terminalCount(state); t++) {
            if (block.isFrameTerminal(state, t) || block.hasTerminal(state, t)) {
                out.add(t);
            }
        }
        return out;
    }

    int terminal(String key) {
        return terminal(block, state, name, key);
    }

    /** The terminal a page calls {@code key} on a block it calls {@code name}. */
    public static int terminal(ElectricalBlock block, BlockState state, String name, String key) {
        List<String> have = new ArrayList<>();
        for (int t : terminals(block, state)) {
            String k = terminalKey(block, state, t);
            if (k.equals(key)) {
                return t;
            }
            have.add(k);
        }
        // the first pair of a many-terminal machine is its line: + and - will do
        if ((key.equals("+") || key.equals("-")) && block.hasTerminal(state, 1)) {
            return key.equals("+") ? 0 : 1;
        }
        throw new GuideException(name + " has no terminal '" + key + "'; it has " + String.join(", ", have));
    }

    Terminal gridTerminal(int t) {
        if (block.isFrameTerminal(state, t)) {
            return new Terminal(device.id(), device.frameTerminal());
        }
        int port = t / 2;
        Device d = device;
        int start = block.auxPortStart(state);
        if (aux != null && port >= start) {
            d = aux;
            port -= start;
        }
        return new Terminal(d.id(), t % 2 == 0 ? d.positiveTerminal(port) : d.negativeTerminal(port));
    }

    /** Where wires on terminal {@code t} land, in the rig's coordinates. */
    public Vec3 anchor(int t) {
        return block.terminalAnchor(EmptyBlockGetter.INSTANCE, pos, state, t).add(Vec3.atLowerCornerOf(pos));
    }

    // ---- quantities -----------------------------------------------------------------

    static String unit(String key) {
        return switch (key) {
            case "volts", "v", "sensed", "setpoint", "hv", "lv", "frame", "output", "voltage", "voltage_rms",
                "line_voltage", "amplitude", "out.volts", "coil.volts", "rise" -> "V";
            case "amps", "i", "magnet", "field", "current", "earth_amps", "out.amps", "coil.amps", "rating", "leak",
                "hv_amps", "lv_amps", "grab", "release" -> "A";
            case "watts", "could", "out.watts" -> "W";
            case "light" -> "W/m\u00b2";
            case "hour" -> "h";
            case "var" -> "VAr";
            case "ohms", "resistance" -> "\u03a9";
            case "rpm" -> "RPM";
            case "hz", "frequency", "slip_hz" -> "Hz";
            case "temperature", "cells" -> "\u00b0C";
            case "filament" -> "K";
            case "kwh" -> "kWh";
            case "top" -> "kV";
            case "spark" -> "m";
            case "tank", "winding" -> "kHz";
            case "bangs" -> "/s";
            case "angle", "tilt", "turned" -> "\u00b0";
            default -> "";
        };
    }

    private GuideException noQuantity(String key) {
        return new GuideException(name + " has no '" + key + "'");
    }

    double get(String key) {
        Double own = own(key);
        if (own != null) {
            return own;
        }
        if (device.frame() != null) {
            switch (key) {
                case "frame" -> {
                    return Math.abs(device.frame().frameVoltage());
                }
                case "leak" -> {
                    return Math.abs(device.frame().leakageCurrent());
                }
                case "fault" -> {
                    return device.frame().isFaulted() ? 1 : 0;
                }
                case "touch" -> {
                    return touched ? 1 : 0;
                }
                default -> { }
            }
        }
        if (device instanceof TwoTerminalDevice<?> d) {
            switch (key) {
                case "volts" -> {
                    return d.voltage();
                }
                case "amps" -> {
                    return d.current();
                }
                case "watts" -> {
                    return d.power();
                }
                case "var" -> {
                    return d.reactivePower();
                }
                case "pf" -> {
                    return d.powerFactor();
                }
                case "v" -> {
                    return d.meter().voltage().instant();
                }
                case "i" -> {
                    return d.meter().current().instant();
                }
                default -> { }
            }
        }
        if (key.equals("strike")) {
            return struck ? 1 : 0;
        }
        if (key.equals("powered") && (settings != null || block instanceof SolenoidSwitchBlock)) {
            return powered ? 1 : 0;
        }
        if (key.equals("hz")) {
            Network n = device.network();
            return n == null ? 0 : n.frequency();
        }
        if (settings != null && block instanceof CreativeSourceBlock c) {
            for (var p : c.kind().params()) {
                if (p.key().equals(key)) {
                    return c.kind().get(settings, key);
                }
            }
        }
        throw noQuantity(key);
    }

    /** What only this kind of device has, or null. */
    @Nullable
    private Double own(String key) {
        return switch (device) {
            case WoundDcMachineDevice d -> switch (key) {
                case "rpm" -> rpm;
                case "load" -> load;
                case "field" -> d.fieldCurrent();
                case "flux" -> d.fluxPu();
                case "emf" -> d.emf();
                case "torque" -> d.torque();
                case "rheostat" -> d.rheostat();
                // a dynamo's current is counted out of it, as its goggles do
                case "amps" -> block instanceof DcMotorBlock ? d.current() : -d.current();
                case "watts" -> block instanceof DcMotorBlock ? d.power() : -d.power();
                default -> null;
            };
            case RodDriveDevice d -> switch (key) {
                case "rod" -> d.rod() * 100;
                case "carriage" -> d.carriage() * 100;
                case "magnet" -> Math.abs(d.magnetAmps());
                case "motor" -> Math.abs(d.motorAmps());
                case "holds" -> d.holds() ? 1.0 : 0.0;
                case "watts" -> d.power();
                default -> null;
            };
            case TeslaCoilDevice d -> switch (key) {
                case "rpm" -> rpm;
                case "volts" -> d.volts();
                case "amps" -> d.amps();
                case "watts" -> d.watts();
                case "turns" -> d.turns();
                case "bangs" -> d.bangsPerSecond();
                case "top" -> d.topVolts() / 1000;
                case "spark" -> d.sparkLength();
                case "tank" -> TeslaCoilDevice.tankHertz(d.turns()) / 1000;
                case "winding" -> CoilShape.windingHertz(Math.max(1, d.blocks()), d.hasToroid()) / 1000;
                default -> null;
            };
            case ReceivingCoilDevice d -> switch (key) {
                case "volts" -> d.volts();
                case "amps" -> d.amps();
                case "watts" -> d.watts();
                case "ratio" -> (double) d.ratio();
                default -> null;
            };
            case AlternatorDevice d -> switch (key) {
                case "rpm" -> rpm;
                case "watts" -> d.outputPower();
                case "excitation" -> d.excitation();
                case "field" -> d.fieldCurrent();
                case "flux" -> d.fieldFlux();
                case "emf" -> d.emf();
                default -> null;
            };
            case InductionMotorDevice d -> switch (key) {
                case "rpm" -> rpm;
                case "load" -> load;
                case "slip" -> d.slip() * 100;
                default -> null;
            };
            case ThermopileDevice d -> switch (key) {
                case "amps" -> -d.current();
                case "watts" -> d.outputPower();
                case "hot" -> d.hotTemperature();
                case "cold" -> d.coldTemperature();
                case "emf" -> d.emf();
                case "ohms" -> d.internalResistance();
                case "heat" -> d.heatIn();
                case "source" -> d.hotReservoir();
                case "cooling" -> d.coldConductance();
                case "wear" -> d.wear() * 100;
                case "burnt" -> d.isBurnt() ? 1.0 : 0.0;
                case "series" -> d.isSeries() ? 1.0 : 0.0;
                default -> null;
            };
            case SolarPanelDevice d -> switch (key) {
                case "amps" -> -d.current();
                case "watts" -> d.outputPower();
                case "could" -> d.peakPower();
                case "light" -> d.light();
                case "cells" -> d.temperature();
                case "temperature" -> d.air();
                case "hour" -> hour;
                case "rain" -> rain;
                case "shade" -> shaded;
                case "tilt" -> state.hasProperty(SolarPanelBlock.TILT) ? 22.5 * state.getValue(SolarPanelBlock.TILT) : null;
                case "turned" -> Math.toDegrees(turned);
                case "burnt" -> d.isBurnt() ? 1.0 : 0.0;
                default -> null;
            };
            case SolarChargerLink.PanelSide d -> switch (key) {
                case "volts" -> d.volts();
                case "amps" -> d.amps();
                case "watts" -> d.watts();
                case "out.volts" -> d.link().batterySide().volts();
                case "out.amps" -> d.link().batterySide().amps();
                case "out.watts" -> d.link().batterySide().watts();
                case "charge" -> charge;
                case "redstone" -> (double) signal;
                case "full" -> d.link().status() == SolarChargerLink.Status.FULL ? 1.0 : 0.0;
                default -> null;
            };
            case BatteryDevice d -> switch (key) {
                case "charge" -> d.stateOfCharge() * 100;
                case "volts" -> d.terminalVoltage();
                case "surface" -> d.state().surfaceCharge() * 100;
                case "gas" -> d.gassingCurrent();
                case "water" -> d.state().water() * 100;
                case "sulphate" -> d.state().sulphate() * 100;
                case "temperature" -> d.state().temperature();
                case "holds" -> d.state().health() * 100;
                default -> null;
            };
            case BreakerDevice d -> switch (key) {
                case "closed" -> d.isClosed() ? 1.0 : 0.0;
                case "tripped" -> d.isTripped() ? 1.0 : 0.0;
                case "heat" -> d.heatFraction() * 100;
                case "rating" -> d.rating();
                default -> null;
            };
            case FuseDevice d -> switch (key) {
                case "blown" -> d.isBlown() ? 1.0 : 0.0;
                case "heat" -> d.heatFraction() * 100;
                case "rating" -> d.rating();
                default -> null;
            };
            case ArresterDevice d -> switch (key) {
                case "surges" -> (double) d.surges();
                case "greatest" -> d.greatestSurge() / 1000;
                case "wear" -> d.wear() * 100;
                case "spent" -> d.isSpent() ? 1.0 : 0.0;
                case "rating" -> d.rating();
                default -> null;
            };
            case SwitchDevice d -> key.equals("closed") ? d.isClosed() ? 1.0 : 0.0 : null;
            case EarthLeakageBreakerDevice d -> switch (key) {
                case "closed" -> d.isClosed() ? 1.0 : 0.0;
                case "tripped" -> d.isTripped() ? 1.0 : 0.0;
                case "test" -> testing ? 1.0 : 0.0;
                case "residual" -> d.residualCurrent() * 1000;
                case "amps" -> d.loadCurrent();
                default -> null;
            };
            case RelayLink.Coil d -> switch (key) {
                case "closed" -> d.link().contact().isClosed() ? 1.0 : 0.0;
                case "pulled" -> d.link().isPickedUp() ? 1.0 : 0.0;
                case "welded" -> d.link().contact().isWelded() ? 1.0 : 0.0;
                case "coil.volts" -> d.voltage();
                case "coil.amps" -> d.current();
                case "amps" -> d.link().contact().current();
                default -> null;
            };
            case ResistorDevice d -> switch (key) {
                case "ohms" -> d.resistance();
                case "temperature" -> heat;
                case "warmth" -> heat * 100;
                default -> null;
            };
            case LampDevice d -> switch (key) {
                case "brightness" -> d.brightness();
                case "filament" -> d.temperature();
                case "burnt" -> d.isBurnt() ? 1.0 : 0.0;
                case "wear" -> d.wear() * 100;
                case "light" -> (double) state.getValue(LampBlock.LIGHT);
                default -> null;
            };
            case LedDevice d -> switch (key) {
                case "brightness" -> d.brightness();
                case "burnt" -> d.isBurnt() ? 1.0 : 0.0;
                default -> null;
            };
            case MeterDevice d -> key.equals("reading") ? d.reading() : null;
            case WattHourMeterDevice d -> switch (key) {
                case "kwh" -> d.registerKwh();
                case "watts" -> d.meanPower();
                case "speed" -> d.speed();
                default -> null;
            };
            case CapacitorBankDevice d -> switch (key) {
                case "steps" -> (double) d.steps();
                case "volts" -> d.voltage();
                case "amps" -> d.current();
                case "var" -> -d.reactivePower();
                default -> null;
            };
            case TransformerDevice d -> switch (key) {
                case "hv" -> d.primaryReading();
                case "lv" -> d.secondaryReading();
                case "hv_amps" -> d.primaryCurrent();
                case "lv_amps" -> d.secondaryCurrent();
                case "watts" -> d.throughPower();
                case "tap" -> (double) d.tap();
                case "losses" -> d.losses();
                default -> null;
            };
            case RectifierLink.AcSide d -> switch (key) {
                case "volts" -> d.voltage();
                case "amps" -> d.current();
                case "watts" -> d.power();
                case "out.volts" -> d.link().dcSide().voltage();
                case "out.amps" -> d.link().dcSide().current();
                default -> null;
            };
            case InverterLink.DcSide d -> switch (key) {
                case "volts" -> d.volts();
                case "amps" -> d.amps();
                case "watts" -> d.watts();
                case "out.volts" -> d.link().acSide().volts();
                case "out.amps" -> d.link().acSide().amps();
                case "out.watts" -> d.link().acSide().watts();
                case "hz" -> d.link().acSide().signedHertz();
                case "rpm" -> d.link().acSide().motorHertz() * MotorDriveBlock.RPM_PER_HZ;
                case "setting" -> setting;
                case "charge" -> charge;
                case "redstone" -> (double) signal;
                case "load" -> d.link().acSide().load() * 100;
                case "temperature" -> d.link().acSide().temperatureC();
                case "tripped" -> ConverterBlock.Lamp.of(d.link().status()) == ConverterBlock.Lamp.FAULT ? 1.0 : 0.0;
                default -> null;
            };
            case ThreePhaseMotorDevice d -> switch (key) {
                case "rpm" -> d.rpm();
                case "load" -> load;
                case "slip" -> d.slip() * 100;
                case "volts" -> d.voltage();
                case "amps" -> d.current();
                case "watts" -> d.power();
                case "hz" -> d.fieldHz();
                default -> null;
            };
            case VoltageRegulatorDevice d -> switch (key) {
                case "setpoint" -> d.setpoint();
                case "sensed" -> d.sensedVoltage();
                case "ohms" -> d.pileResistance();
                case "amps" -> d.pileCurrent();
                default -> null;
            };
            case FieldControllerDevice d -> switch (key) {
                case "notch" -> notch;
                case "output" -> d.outputVoltage();
                case "amps" -> d.outputCurrent();
                default -> null;
            };
            case SynchroscopeDevice d -> switch (key) {
                case "angle" -> Math.toDegrees(d.angle());
                case "slip_hz" -> d.slipHz();
                default -> null;
            };
            case EarthElectrodeDevice d -> switch (key) {
                case "ohms" -> d.resistance();
                case "amps" -> d.earthCurrent();
                case "rise" -> d.potentialRise();
                default -> null;
            };
            case ArcFurnaceDevice d when key.equals("melting") -> d.isArcing() ? 1.0 : 0.0;
            case TelephoneDevice d -> switch (key) {
                case "up" -> d.isOffHook() ? 1.0 : 0.0;
                case "dial" -> d.dialling() > 0 ? 1.0 : 0.0;
                case "rings" -> rings > 0 ? 1.0 : 0.0;
                case "volts" -> Math.abs(d.lineVolts());
                case "amps" -> Math.abs(d.lineAmps());
                default -> null;
            };
            case SetSupplyDevice d -> switch (key) {
                case "on" -> d.isOn() ? 1.0 : 0.0;
                case "volts" -> d.mainsVolts();
                case "watts" -> d.power();
                case "warm" -> 100 * d.heat();
                case "blown" -> d.isBlown() ? 1.0 : 0.0;
                default -> television == null ? null : television.get(key);
            };
            case LineSelectorDevice d -> switch (key) {
                case "height" -> (double) d.level();
                case "turn" -> (double) d.place();
                case "relays" -> (double) Integer.bitCount(d.relays());
                case "talking" -> d.state() == LineSelectorDevice.State.TALKING ? 1.0 : 0.0;
                case "engaged" -> d.state() == LineSelectorDevice.State.ENGAGED ? 1.0 : 0.0;
                case "volts" -> d.volts();
                case "amps" -> d.amps();
                default -> null;
            };
            case ElectromagnetDevice d -> switch (key) {
                case "volts" -> d.voltage();
                case "amps" -> d.current();
                case "watts" -> d.power();
                case "tesla" -> d.faceField();
                case "force" -> d.loadForce();
                case "temperature" -> d.temperature();
                default -> null;
            };
            case LiftingMagnetDevice d -> switch (key) {
                case "magnetised" -> Math.max(0, 100 * d.magnetisation()); // percent, as the goggles say it
                case "grab" -> d.grabCurrent();
                case "release" -> d.releaseCurrent();
                case "tesla" -> d.faceField();
                case "force" -> d.loadForce();
                case "temperature" -> d.temperature();
                default -> null;
            };
            default -> null;
        };
    }

    /** An ordinary stroke of lightning into the block's first terminal, as in the world (see Lightning). */
    private void strike() {
        grid.networks(); // (up to date from here on)
        Surge s = new Surge(Stroke.TYPICAL);
        s.add(device.network(), d -> 500);
        s.strike(gridTerminal(0));
        SurgeDamage.apply(grid, s.run());
    }

    /** Puts the sky of the hour over a solar panel, and a shadow from its lower edge up. */
    private void sun() {
        SolarPanelDevice d = (SolarPanelDevice) device;
        d.setSky(Sky.of((hour - 12) / 12 * Math.PI, rain, 0));
        for (int k = 0; k < SolarCells.STRIPS; k++) {
            d.setShade(k, 1 - Math.max(0, Math.min(1, shaded / 100 * SolarCells.STRIPS - k)));
        }
        Vec3 n = ((SolarBlock) block).plane(state, turned).normal(state.getValue(SolarBlock.FACING));
        d.setAspect(n.x, n.y, n.z);
    }

    void set(String key, double v) {
        if (key.equals("fault") && device.frame() != null) {
            if (v >= 0.5) {
                device.frame().fail(0);
            } else {
                device.frame().repair();
            }
            return;
        }
        if (key.equals("touch") && device.frame() != null) {
            touched = v >= 0.5;
            device.frame().setTouch(touched ? 1 / 2000.0 : 0); // a hand and boots on damp ground
            return;
        }
        if (key.equals("strike")) {
            if (v >= 0.5 && !struck) {
                strike();
            }
            struck = v >= 0.5;
            return;
        }
        if (key.equals("powered")) {
            powered = v >= 0.5;
            if (state.getBlock() instanceof SolenoidSwitchBlock) {
                state = state.setValue(SolenoidSwitchBlock.POWERED, powered);
                ((SwitchDevice) device).setClosed(powered);
            }
            return;
        }
        boolean on = v >= 0.5;
        switch (device) {
            case WoundDcMachineDevice d when key.equals("rpm") && !(block instanceof DcMotorBlock) -> rpm = v;
            case WoundDcMachineDevice d when key.equals("rheostat") -> d.setRheostat(v);
            case WoundDcMachineDevice d when key.equals("load") && block instanceof DcMotorBlock -> load = v;
            case RodDriveDevice d when key.equals("rod") -> d.restore(v / 100, v / 100, true, 0.5);
            case TeslaCoilDevice d when key.equals("rpm") -> rpm = v;
            case TeslaCoilDevice d when key.equals("turns") -> d.setTurns(v);
            case ReceivingCoilDevice d when key.equals("ratio") -> d.setRatio((int) Math.round(v));
            case AlternatorDevice d when key.equals("rpm") -> rpm = v;
            case AlternatorDevice d when key.equals("excitation") -> d.setExcitation(v);
            case InductionMotorDevice d when key.equals("load") -> load = v;
            case ThreePhaseMotorDevice d when key.equals("load") -> load = v;
            case InverterLink.DcSide d when key.equals("setting") -> setting = v;
            case InverterLink.DcSide d when key.equals("charge") -> charge = v;
            case InverterLink.DcSide d when key.equals("redstone") -> signal = (int) Math.round(v);
            case SolarPanelDevice d when List.of("hour", "rain", "shade", "tilt", "turned").contains(key) -> {
                switch (key) {
                    case "hour" -> hour = v;
                    case "rain" -> rain = v;
                    case "shade" -> shaded = v;
                    case "turned" -> turned = Math.toRadians(v);
                    default -> state = state.setValue(SolarPanelBlock.TILT, (int) Math.round(v / 22.5));
                }
                sun();
            }
            case SolarPanelDevice d when key.equals("temperature") -> d.setAir(v);
            case SolarChargerLink.PanelSide d when key.equals("charge") -> charge = v;
            case SolarChargerLink.PanelSide d when key.equals("redstone") -> signal = (int) Math.round(v);
            case BatteryDevice d when key.equals("charge") -> d.setStateOfCharge(v / 100);
            case BatteryDevice d when key.equals("sulphate") -> {
                d.state().setCondition(v / 100, d.state().wear(), d.state().water());
                d.stateChanged();
            }
            case BatteryDevice d when key.equals("temperature") -> { // the air, and the battery has long stood in it
                d.setAmbient(v);
                d.state().setTemperature(v);
                d.stateChanged();
            }
            case ThermopileDevice d when key.equals("source") -> // a fire of that temperature underneath
                d.setSurroundings(v < 30 ? 0.3 : 1, v, d.coldConductance(), d.coldReservoir());
            case ThermopileDevice d when key.equals("cooling") ->
                d.setSurroundings(d.hotConductance(), d.hotReservoir(), v, d.coldReservoir());
            case ThermopileDevice d when key.equals("series") -> d.setSeries(on);
            case BreakerDevice d when key.equals("closed") -> close(on);
            case BreakerDevice d when key.equals("rating") -> swap(new BreakerDevice(d.id(), v, d.isClosed()));
            case SwitchDevice d when key.equals("closed") -> close(on);
            case EarthLeakageBreakerDevice d when key.equals("closed") -> close(on);
            case EarthLeakageBreakerDevice d when key.equals("test") -> {
                testing = on;
                d.setTest(on);
            }
            case FuseDevice d when key.equals("rating") -> {
                swap(new FuseDevice(d.id(), v, true));
                state = state.setValue(FuseBoxBlock.BLOWN, false);
            }
            case ResistorDevice d when key.equals("ohms") && !(block instanceof ElectricHeaterBlock) -> d.setResistance(v);
            case VoltageRegulatorDevice d when key.equals("setpoint") -> d.setSetpoint(v);
            case FieldControllerDevice d when key.equals("notch") -> notch = Math.round(v);
            case CapacitorBankDevice d when key.equals("steps") -> d.setSteps((int) Math.round(v));
            case TransformerDevice d when key.equals("tap") -> tap((int) Math.round(v));
            case EarthElectrodeDevice d when key.equals("resistivity") ->
                d.setSoil(d.x(), d.y(), d.z(), d.length(), v);
            case ElectromagnetDevice d when key.equals("gap") -> d.setLoad(v, 1);
            case LiftingMagnetDevice d when key.equals("gap") -> d.setLoad(v, 1);
            case TelephoneDevice d when key.equals("up") -> d.setOffHook(on);
            case TelephoneDevice d when key.equals("dials") -> dials = (int) v;
            case TelephoneDevice d when key.equals("number") -> number = (int) v;
            case TelephoneDevice d when key.equals("dial") -> {
                if (on && d.isOffHook() && d.dialling() == 0) {
                    d.dial(dials / 10);
                    d.dial(dials % 10);
                }
            }
            case SetSupplyDevice d when key.equals("on") -> d.setOn(on);
            case SetSupplyDevice d when television != null && television.set(key, v) -> { }
            case LineSelectorDevice d when key.equals("number") -> d.setNumber((int) v);
            case ArcFurnaceDevice d when key.equals("melting") -> {
                d.setArcing(on);
                state = state.setValue(ArcFurnaceBlock.LIT, on);
            }
            default -> {
                if (settings != null && block instanceof CreativeSourceBlock c) {
                    for (var p : c.kind().params()) {
                        if (p.key().equals(key)) {
                            settings.putDouble(key, p.clamp(v));
                            c.kind().apply(device, settings, powered);
                            return;
                        }
                    }
                }
                throw new GuideException(name + "'s '" + key + "' can't be set");
            }
        }
    }

    private void swap(Device next) {
        grid.replaceDevice(next);
        device = next;
    }

    private void tap(int tap) {
        int t = Math.max(-TransformerDevice.MAX_TAP, Math.min(TransformerDevice.MAX_TAP, tap));
        ((TransformerDevice) device).setTap(t);
        state = state.setValue(PowerTransformerBlock.TAP, t + TransformerDevice.MAX_TAP);
    }

    private void close(boolean closed) {
        switch (device) {
            case SwitchDevice d -> {
                d.setClosed(closed);
                if (state.hasProperty(KnifeSwitchBlock.OPEN)) {
                    state = state.setValue(KnifeSwitchBlock.OPEN, !closed);
                }
            }
            case BreakerDevice d -> {
                d.setClosed(closed);
                state = state.setValue(CircuitBreakerBlock.OPEN, !closed).setValue(CircuitBreakerBlock.TRIPPED, false);
            }
            case EarthLeakageBreakerDevice d -> {
                d.setClosed(closed);
                state = state.setValue(EarthLeakageBreakerBlock.OPEN, !closed)
                    .setValue(EarthLeakageBreakerBlock.TRIPPED, false);
            }
            default -> { }
        }
    }

    /** Whether it has burnt out, blown or welded. */
    boolean broken() {
        return switch (device) {
            case LampDevice d -> d.isBurnt();
            case LedDevice d -> d.isBurnt();
            case FuseDevice d -> d.isBlown();
            case ArresterDevice d -> d.isSpent();
            case FaceMagnetDevice d -> d.isBurnt();
            case SetSupplyDevice d -> d.isBlown();
            case ThermopileDevice d -> d.isBurnt();
            case SolarPanelDevice d -> d.isBurnt();
            case RelayLink.Coil d -> d.link().contact().isWelded();
            default -> false;
        };
    }

    /** What a click does ("throw", "fuse", ...: lang key voltaic.guide.act.<i>this</i>), or null for nothing. */
    @Nullable
    public String action() {
        return switch (device) {
            case SwitchDevice d when block instanceof SolenoidSwitchBlock -> "redstone";
            case SwitchDevice d -> "throw";
            case BreakerDevice d -> d.isTripped() ? "reset" : "throw";
            case EarthLeakageBreakerDevice d -> d.isTripped() ? "reset" : "throw";
            case FuseDevice d -> d.isBlown() ? "fuse" : null;
            case LampDevice d -> d.isBurnt() ? "bulb" : null;
            case LedDevice d -> d.isBurnt() ? "led" : null;
            case ThermopileDevice d -> d.isBurnt() ? "cells" : "setting";
            case SolarPanelDevice d -> d.isBurnt() ? "diodes" : null;
            case SolarChargerLink.PanelSide d -> "setting";
            case ResistorDevice d when block instanceof ResistorBankBlock -> "setting";
            case CapacitorBankDevice d -> "setting";
            case VoltageRegulatorDevice d -> "setting";
            case FieldControllerDevice d -> "setting";
            case InverterLink.DcSide d -> "setting";
            case TransformerDevice d -> "tap";
            case AlternatorDevice d -> "setting";
            case TelephoneDevice d -> d.isOffHook() ? "hang_up" : "lift";
            case SetSupplyDevice d -> "power";
            case RelayLink.Coil d when d.link().contact().isWelded() -> "dress";
            default -> settings != null ? "output" : null;
        };
    }

    /** A hand on the block, as a click works it in the world; {@code back} as when sneaking. */
    public boolean use(boolean back) {
        switch (device) {
            case SwitchDevice d when block instanceof SolenoidSwitchBlock -> set("powered", d.isClosed() ? 0 : 1);
            case SwitchDevice d -> close(!d.isClosed());
            case BreakerDevice d -> close(!d.isClosed());
            case EarthLeakageBreakerDevice d -> close(!d.isClosed());
            case FuseDevice d when d.isBlown() -> set("rating", d.rating());
            case LampDevice d when d.isBurnt() -> {
                LampBulb b = state.getValue(LampBlock.BULB);
                swap(new LampDevice(d.id(), b.volts(), b.watts(), b.timeConstant(), b.lifeSeconds(), 0, false));
            }
            case LedDevice d when d.isBurnt() -> {
                state = state.setValue(LedPilotLightBlock.BURNT, false);
                swap(block.createDevice(d.id(), state));
            }
            case ThermopileDevice d when d.isBurnt() -> d.repair();
            case ThermopileDevice d -> d.setSeries(!d.isSeries());
            case SolarPanelDevice d when d.isBurnt() -> d.repair();
            case SolarChargerLink.PanelSide d -> charge = charge >= 150 ? 126 : charge + 6;
            case ResistorDevice d when block instanceof ResistorBankBlock ->
                d.setResistance(ResistorBankBlock.nextSetting(d.resistance()));
            case CapacitorBankDevice d -> d.setSteps((d.steps() + 1) % (CapacitorBankBlock.MAX_STEPS + 1));
            case VoltageRegulatorDevice d -> d.setSetpoint(VoltageRegulatorBlock.nextSetpoint(d.setpoint(), !back));
            case FieldControllerDevice d ->
                notch = Math.max(-FieldControllerBlock.NOTCHES, Math.min(FieldControllerBlock.NOTCHES, notch + (back ? -1 : 1)));
            case InverterLink.DcSide d when d.link().duty() == InverterLink.Duty.DRIVE ->
                setting = Math.max(-256, Math.min(256, setting + (back ? -32 : 32)));
            case InverterLink.DcSide d ->
                setting = Math.max(InverterLink.LEAST_SUPPLY_HZ, Math.min(InverterLink.MOST_SUPPLY_HZ, setting + (back ? -1 : 1)));
            case TransformerDevice d -> tap(d.tap() + (back ? -1 : 1));
            case TelephoneDevice d -> d.setOffHook(!d.isOffHook());
            case SetSupplyDevice d -> d.setOn(!d.isOn());
            case AlternatorDevice d -> {
                double[] steps = AlternatorBlock.EXCITATIONS;
                int at = 0;
                for (int i = 0; i < steps.length; i++) {
                    if (Math.abs(steps[i] - d.excitation()) < 1e-6) {
                        at = i;
                    }
                }
                d.setExcitation(steps[(at + 1) % steps.length]);
            }
            case RelayLink.Coil d when d.link().contact().isWelded() -> d.link().contact().dress();
            default -> {
                if (settings == null || !(block instanceof CreativeSourceBlock c)) {
                    return false;
                }
                settings.putDouble("output", c.kind().live(settings, powered) ? 1 : 0);
                c.kind().apply(device, settings, powered);
            }
        }
        return true;
    }

    // ---- the block entity's part -------------------------------------------------------

    /** What the block's own entity does between grid ticks, {@code dt} seconds of it. */
    void worldTick(double dt) {
        switch (device) {
            case WoundDcMachineDevice d when block instanceof DcMotorBlock -> {
                motorTarget = Math.max(-256, Math.min(256, DcMotorBlockEntity.follow(d, motorTarget, Math.abs(rpm) < 1 ? 0 : load)));
                if (Math.abs(d.current()) < 0.01 * DcMotorBlock.RATED_CURRENT && d.network() != null
                    && d.network().time() > 1) {
                    motorTarget = 0;
                }
                rpm = motorTarget;
                d.setRpm(rpm);
            }
            // as DynamoBlockEntity does: either way round, and free at rest
            case WoundDcMachineDevice d -> d.drive(Math.abs(rpm), rpm == 0 ? 0 : Double.POSITIVE_INFINITY);
            case TeslaCoilDevice d -> {
                seen = TeslaCoilBlockEntity.Seen.of(d, seen);
                d.setRpm(rpm);
            }
            case AlternatorDevice d -> d.setRpm(rpm);
            case TelephoneDevice d -> {
                int strokes = d.takeStrikes();
                rings = d.isOffHook() ? 0 : strokes > 0 ? 50 : Math.max(0, rings - 1);
                d.takeAudio();
                d.takeBell();
            }
            case SetSupplyDevice d when television != null -> {
                television.tick(d);
                state = state.setValue(SetBlock.LIT, d.heat() > 0.5 && d.direct()[0] > 0.01);
            }
            case InverterLink.DcSide d -> {
                ConverterBlockEntity.command(d.link(), setting, charge, signal, false);
                state = state.setValue(ConverterBlock.LAMP, ConverterBlock.Lamp.of(d.link().status()));
            }
            case SolarPanelDevice d -> {
                state = state.setValue(SolarBlock.BURNT, d.isBurnt());
                if (block instanceof SunTrackerBlock) { // hours go by in seconds here
                    double to = SolarPanelBlockEntity.follow(d, state, turned, dt * Math.toRadians(40));
                    if (to != turned) {
                        turned = to;
                        sun();
                    }
                }
            }
            case SolarChargerLink.PanelSide d -> {
                SolarChargerBlockEntity.command(d.link(), charge, signal > 0);
                state = state.setValue(SolarChargerBlock.LAMP, SolarChargerBlock.lamp(d.link().status()));
            }
            case ThreePhaseMotorDevice d -> {
                rpm = d.rpm();
                d.setLoadFraction(Math.abs(rpm) < 1 ? 0 : load * ThreePhaseMotorBlockEntity.torqueAt(rpm));
            }
            case InductionMotorDevice d -> {
                // a shaft that stands still turns nothing, so the machine starts without its load
                d.setLoadFraction(Math.abs(rpm) < 1 ? 0 : load);
                rpm = Math.max(0, d.rpm());
            }
            case BreakerDevice d -> {
                if (d.isTripped() && !state.getValue(CircuitBreakerBlock.TRIPPED)) {
                    state = state.setValue(CircuitBreakerBlock.OPEN, true).setValue(CircuitBreakerBlock.TRIPPED, true);
                }
            }
            case EarthLeakageBreakerDevice d -> {
                if (d.isTripped() && !state.getValue(EarthLeakageBreakerBlock.TRIPPED)) {
                    state = state.setValue(EarthLeakageBreakerBlock.OPEN, true)
                        .setValue(EarthLeakageBreakerBlock.TRIPPED, true);
                }
            }
            case FuseDevice d -> state = state.setValue(FuseBoxBlock.BLOWN, d.isBlown());
            case ArresterDevice d -> state = state.setValue(SurgeArresterBlock.SPENT, d.isSpent());
            case RelayLink.Coil d -> state = state.setValue(RelayBlock.POWERED, d.link().isPickedUp());
            case LampDevice d -> {
                LampBulb bulb = state.getValue(LampBlock.BULB);
                Filament f = bulb == LampBulb.NONE ? Filament.COLD
                    : d.isBurnt() ? Filament.BURNT : Filament.of(d.brightness());
                int light = f == Filament.BURNT || bulb == LampBulb.NONE ? 0
                    : LampBulb.lightLevel(bulb.lumens() * d.brightness());
                state = state.setValue(LampBlock.FILAMENT, f).setValue(LampBlock.LIGHT, light);
            }
            case LedDevice d -> state = state.setValue(LedPilotLightBlock.LIT, d.brightness() >= LedPilotLightBlockEntity.GLOW)
                .setValue(LedPilotLightBlock.LIGHT, LedPilotLightBlockEntity.lightLevel(d.brightness()))
                .setValue(LedPilotLightBlock.BURNT, d.isBurnt());
            case ResistorDevice d when block instanceof ElectricHeaterBlock -> {
                boolean superheat = state.getValue(ElectricHeaterBlock.SUPERHEAT);
                double rated = superheat ? ElectricHeaterBlock.SUPERHEATED_WATTS : ElectricHeaterBlock.HEATED_WATTS;
                heat += (Math.abs(d.power()) / rated - heat)
                    * (1 - Math.exp(-dt / ElectricHeaterBlockEntity.TIME_CONSTANT));
                state = state.setValue(BlazeBurnerBlock.HEAT_LEVEL, ElectricHeaterBlockEntity.heatLevel(heat, superheat));
            }
            case ResistorDevice d when block instanceof ResistorBankBlock -> {
                double steady = ResistorBankBlockEntity.AMBIENT_C
                    + Math.abs(d.power()) * ResistorBankBlockEntity.KELVIN_PER_WATT;
                heat += (steady - heat) * (1 - Math.exp(-dt / ResistorBankBlockEntity.TIME_CONSTANT));
                state = state.setValue(ResistorBankBlock.HOT, heat > ResistorBankBlockEntity.GLOW_C);
            }
            case ThermopileDevice d -> state = state.setValue(ThermopileBlock.SERIES, d.isSeries())
                .setValue(ThermopileBlock.BURNT, d.isBurnt());
            case CapacitorBankDevice d -> state = state.setValue(CapacitorBankBlock.STEPS, d.steps());
            case FieldControllerDevice d -> {
                d.setTarget(notch / FieldControllerBlock.NOTCHES);
                state = state.setValue(FieldControllerBlock.HANDLE, FieldControllerBlock.handleState((int) notch));
            }
            case RectifierLink.AcSide d -> state = state.setValue(RectifierBlock.LIT,
                d.network() != null && d.network().isAc() && d.voltage() > RectifierBlockEntity.STRIKE_VOLTS);
            case ElectromagnetDevice d -> {
                d.advanceThermal(d.power(), dt);
                state = state.setValue(ElectromagnetBlock.BURNT, d.isBurnt());
            }
            case LiftingMagnetDevice d -> state = state.setValue(LiftingMagnetBlock.BURNT, d.isBurnt())
                .setValue(LiftingMagnetBlock.MAGNETIZED, d.magnetisation() > 0.5);
            default -> { }
        }
    }

    /** What the block entity would have sent a client: enough for its renderer and its goggle lines. */
    public CompoundTag clientData() {
        CompoundTag t = new CompoundTag();
        if (device instanceof TwoTerminalDevice<?> d) {
            t.putFloat("Voltage", (float) d.voltage());
            t.putFloat("Current", (float) d.current());
            t.putBoolean("Alternating", d.isAlternating());
        }
        switch (device) {
            case WoundDcMachineDevice d -> {
                t.putFloat("Current", (float) get("amps"));
                t.putFloat("FieldAmps", (float) d.fieldCurrent());
                t.putFloat("Flux", (float) d.fluxPu());
                t.putBoolean("Linked", d.isShuntLinked());
                t.putFloat("Rheostat", (float) d.rheostat());
            }
            case RodDriveDevice d -> {
                t.putFloat("Rod", (float) d.rod());
                t.putFloat("Carriage", (float) d.carriage());
                t.putFloat("V", (float) d.magnetVolts());
                t.putFloat("I", (float) d.magnetAmps());
                t.putFloat("W", (float) d.power());
                t.putBoolean("Holds", d.holds());
                t.putInt("Runs", d.running());
            }
            case TeslaCoilDevice d -> {
                TeslaCoilBlockEntity.Seen.of(d, seen).write(t);
                t.putDouble("Turns", d.turns());
            }
            case ReceivingCoilDevice d -> {
                t.putFloat("V", (float) d.volts());
                t.putFloat("I", (float) d.amps());
                t.putFloat("W", (float) d.watts());
                t.putFloat("Top", (float) d.topVolts());
                t.putInt("Ratio", d.ratio());
                t.putDouble("Earth", d.earthOhms());
            }
            case AlternatorDevice d -> {
                t.putFloat("Hz", (float) get("hz"));
                t.putFloat("Power", (float) d.outputPower());
                t.putFloat("Pf", (float) d.powerFactor());
                t.putFloat("Load", (float) d.loadFraction());
                t.putFloat("Excitation", (float) d.excitation());
                t.putFloat("Flux", (float) d.fieldFlux());
                t.putFloat("FieldAmps", (float) d.fieldCurrent());
                t.putBoolean("SelfExcited", d.isSelfExcited());
            }
            case InverterLink.DcSide d -> {
                ConverterBlockEntity.readings(d.link(), t);
                t.putDouble("Setting", setting);
                t.putDouble("Charge", charge);
                t.putInt("Signal", signal);
            }
            case ThreePhaseMotorDevice d -> ThreePhaseMotorBlockEntity.readings(d, t);
            case SolarPanelDevice d -> SolarPanelBlockEntity.readings(d, turned, t);
            case SolarChargerLink.PanelSide d -> SolarChargerBlockEntity.readings(d.link(), t);
            case InductionMotorDevice d -> {
                t.putFloat("Slip", (float) d.slip());
                t.putFloat("PowerFactor", (float) d.powerFactor());
            }
            case ThermopileDevice d -> {
                t.putFloat("Current", (float) -d.current());
                t.putDouble("Hot", d.hotTemperature());
                t.putDouble("Cold", d.coldTemperature());
                t.putDouble("Wear", d.wear());
                t.putFloat("Emf", (float) d.emf());
                t.putFloat("Own", (float) d.internalResistance());
                t.putFloat("Heat", (float) d.heatIn());
            }
            case BatteryDevice d -> {
                t.putDouble("Charge", d.stateOfCharge());
                t.putFloat("Voltage", (float) d.terminalVoltage());
                t.putFloat("Surface", (float) d.state().surfaceCharge());
                t.putDouble("Sulphate", d.state().sulphate());
                t.putDouble("Wear", d.state().wear());
                t.putDouble("Water", d.state().water());
                t.putFloat("Temperature", (float) d.state().temperature());
                t.putFloat("Gas", (float) d.gassingCurrent());
                t.putFloat("Ice", (float) d.frozen());
                t.putInt("BankSize", 1);
                t.putFloat("BankCharge", (float) d.stateOfCharge());
            }
            case BreakerDevice d -> {
                t.putFloat("Rating", (float) d.rating());
                t.putFloat("Heat", (float) d.heatFraction());
            }
            case FuseDevice d -> {
                t.putFloat("Rating", (float) d.rating());
                t.putFloat("Heat", (float) d.heatFraction());
            }
            case EarthLeakageBreakerDevice d -> {
                t.putFloat("Residual", (float) d.residualCurrent());
                t.putFloat("Load", (float) d.loadCurrent());
                t.putFloat("Sensitivity", (float) d.sensitivity());
            }
            case RelayLink.Coil d -> {
                RelayLink.Contact c = d.link().contact();
                t.putFloat("CoilV", (float) d.voltage());
                t.putFloat("CoilI", (float) d.current());
                t.putFloat("CoilRated", (float) d.link().ratedCoilCurrent());
                t.putFloat("ContactI", (float) c.current());
                t.putFloat("Rating", (float) d.link().contactRating());
                t.putFloat("Heat", (float) c.heatFraction());
                t.putBoolean("Closed", c.isClosed());
                t.putBoolean("Welded", c.isWelded());
            }
            case ResistorDevice d -> {
                t.putFloat("Resistance", (float) d.resistance());
                t.putDouble("Setting", d.resistance());
                t.putDouble("Temperature", heat);
                t.putDouble("Warmth", heat);
            }
            case LampDevice d -> {
                t.putFloat("Filament", (float) d.temperature());
                t.putFloat("Lumens", (float) (state.getValue(LampBlock.BULB).lumens() * d.brightness()));
                t.putFloat("Wear", (float) d.wear());
            }
            case LedDevice d -> t.putFloat("Brightness", (float) d.brightness());
            case MeterDevice d -> t.putFloat("Reading", (float) d.reading());
            case WattHourMeterDevice d -> {
                t.putDouble("Revs", d.revolutions());
                t.putDouble("Speed", d.speed());
                t.putFloat("Power", (float) d.meanPower());
                double va = d.voltage() * d.current();
                t.putFloat("PowerFactor", va > 1e-6 ? (float) Math.min(1, Math.abs(d.meanPower()) / va) : 1);
                t.putFloat("Own", (float) d.ownConsumption());
            }
            case CapacitorBankDevice d -> {
                t.putInt("Steps", d.steps());
                t.putInt("Setting", d.steps());
                t.putFloat("Voltage", (float) d.voltage());
                t.putFloat("Vars", (float) -d.reactivePower());
            }
            case TransformerDevice d -> {
                t.putFloat("Hv", (float) d.primaryReading());
                t.putFloat("Lv", (float) d.secondaryReading());
                t.putFloat("HvI", (float) d.primaryCurrent());
                t.putFloat("LvI", (float) d.secondaryCurrent());
                t.putFloat("Power", (float) d.throughPower());
                t.putFloat("Load", (float) d.loadFraction());
                t.putBoolean("Fault", d.saturation() > 1.5);
                t.putDouble("Oil", 20);
            }
            case RectifierLink.AcSide d -> {
                t.putFloat("AcV", (float) d.voltage());
                t.putFloat("AcI", (float) d.current());
                t.putFloat("DcV", (float) d.link().dcSide().voltage());
                t.putFloat("DcI", (float) d.link().dcSide().current());
                t.putFloat("Load", (float) d.link().loadFraction());
            }
            case VoltageRegulatorDevice d -> {
                t.putFloat("Setpoint", (float) d.setpoint());
                t.putFloat("Sensed", (float) d.sensedVoltage());
                t.putFloat("PileOhms", (float) d.pileResistance());
                t.putFloat("PileAmps", (float) d.pileCurrent());
                t.putFloat("Travel", (float) d.travel());
                t.putBoolean("Ac", d.acScale());
            }
            case FieldControllerDevice d -> {
                t.putInt("Notch", (int) notch);
                t.putFloat("Position", (float) d.position());
                t.putFloat("Output", (float) d.outputVoltage());
                t.putFloat("OutputAmps", (float) d.outputCurrent());
                t.putFloat("Supply", (float) d.supplyVoltage());
            }
            case SynchroscopeDevice d -> {
                t.putBoolean("Live", d.isLive());
                t.putFloat("Angle", (float) Math.toDegrees(d.angle()));
                t.putFloat("Slip", (float) d.slipHz());
                t.putFloat("Bus", (float) d.busVoltage());
                t.putFloat("Incoming", (float) d.incomingVoltage());
            }
            case EarthElectrodeDevice d -> {
                t.putFloat("Ohms", (float) d.resistance());
                t.putFloat("NetOhms", (float) d.networkResistance());
                t.putFloat("Amps", (float) d.earthCurrent());
                t.putFloat("Rise", (float) d.potentialRise());
                t.putFloat("Depth", (float) d.length());
            }
            case ElectromagnetDevice d -> {
                t.putFloat("Temperature", (float) d.temperature());
                t.putFloat("Field", (float) d.faceField());
                t.putFloat("Voltage", (float) d.voltage());
                t.putFloat("Current", (float) d.current());
                t.putBoolean("Burnt", d.isBurnt());
            }
            case LiftingMagnetDevice d -> {
                t.putFloat("Temperature", (float) d.temperature());
                t.putFloat("Field", (float) d.faceField());
                t.putFloat("Voltage", (float) d.peakVoltage());
                t.putFloat("GrabCurrent", (float) d.grabCurrent());
                t.putFloat("ReleaseCurrent", (float) d.releaseCurrent());
                t.putDouble("Magnetisation", d.magnetisation());
                t.putBoolean("Burnt", d.isBurnt());
            }
            case TelephoneDevice d -> {
                t.putBoolean("Laid", d.isOffHook());
                t.putInt("Number", number);
                t.putInt("Holes", d.dialling());
                t.putDouble("Clock", d.dialClock());
                t.putBoolean("Rings", rings > 0);
                t.putFloat("Volts", (float) Math.abs(d.lineVolts()));
                t.putFloat("Amps", (float) Math.abs(d.lineAmps()));
            }
            case SetSupplyDevice d -> {
                t.putBoolean("On", d.isOn());
                t.putFloat("Heat", (float) d.heat());
                t.putFloat("Volts", (float) d.mainsVolts());
                t.putFloat("Watts", (float) d.power());
                t.putBoolean("Blown", d.isBlown());
                if (television != null) {
                    television.write(t);
                }
            }
            case LineSelectorDevice d -> {
                t.putInt("Number", d.number());
                t.putInt("Relays", d.relays());
                t.putInt("Level", d.level());
                t.putInt("Place", d.place());
                t.putInt("State", d.state().ordinal());
                t.putInt("Calling", d.calling());
                t.putInt("Lines", d.exchange().selectors().size());
                t.putFloat("Volts", (float) d.volts());
                t.putFloat("Amps", (float) d.amps());
            }
            default -> { }
        }
        if (settings != null) {
            t.put("Settings", settings.copy());
            t.putBoolean("Powered", powered);
            if (device instanceof TwoTerminalDevice<?> d) {
                t.putFloat("V", (float) d.voltage());
                t.putFloat("I", (float) Math.abs(d.current()));
                t.putFloat("P", (float) Math.abs(d.power()));
                t.putBoolean("AC", d.isAlternating());
            }
            t.putFloat("F", (float) (device.network() == null ? 0 : device.network().frequency()));
            t.putFloat("Speed", 1);
        }
        return t;
    }
}
