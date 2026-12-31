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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.content.battery.BatteryBlock;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.BatteryRating;
import io.github.bernasdzn.voltaic.solver.element.BatteryState;
import io.github.bernasdzn.voltaic.solver.element.Chemistry;
import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;
import io.github.bernasdzn.voltaic.solver.element.MagnetCore;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectronicLoadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SlideWireDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.solar.SolarCells;
import io.github.bernasdzn.voltaic.solver.telephone.Exchange;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.nbt.CompoundTag;

/**
 * Saves and loads grid devices. Devices are stored with their parameters, not
 * just their block, because the grid keeps simulating devices whose chunks are
 * not loaded.
 */
public final class DeviceCodecs {
    private record Codec<D extends Device>(String key, Class<D> type, BiConsumer<D, CompoundTag> save,
                                           BiFunction<Long, CompoundTag, D> load) {
        @SuppressWarnings("unchecked")
        void write(Device d, CompoundTag tag) {
            save.accept((D) d, tag);
        }
    }

    private static final List<Codec<?>> CODECS = List.of(
        new Codec<>("dc_machine", DcMachineDevice.class, (d, t) -> {
            t.putDouble("R", d.armatureResistance());
            t.putDouble("K", d.torqueConstant());
        }, (id, t) -> new DcMachineDevice(id, t.getDouble("R"), t.getDouble("K"))), // from before field windings: the block entity swaps it

        new Codec<>("wound_dc_machine", WoundDcMachineDevice.class, (d, t) -> {
            WoundDcMachineDevice.Rating r = d.rating();
            t.putDouble("V", r.volts());
            t.putDouble("RatedRpm", r.rpm());
            t.putDouble("A", r.amps());
            t.putDouble("CopperLoss", r.copperLoss());
            t.putDouble("FieldPower", r.fieldPower());
            t.putDouble("FieldSeconds", r.fieldSeconds());
            t.putBoolean("Generator", r.generator());
            t.putDouble("Rpm", d.rpm());
            t.putDouble("Rheostat", d.rheostat());
            t.putDouble("If", d.machineState().fieldCurrent);
            t.putDouble("Ia", d.machineState().armatureCurrent);
            t.putInt("Residual", d.machineState().residual);
        }, (id, t) -> {
            WoundDcMachineDevice d = new WoundDcMachineDevice(id, new WoundDcMachineDevice.Rating(t.getDouble("V"),
                t.getDouble("RatedRpm"), t.getDouble("A"), t.getDouble("CopperLoss"), t.getDouble("FieldPower"),
                t.getDouble("FieldSeconds"), t.getBoolean("Generator")));
            d.setRpm(t.getDouble("Rpm"));
            d.releaseShaft(); // until its block entity ticks
            d.setRheostat(t.getDouble("Rheostat"));
            d.machineState().fieldCurrent = t.getDouble("If");
            d.machineState().armatureCurrent = t.getDouble("Ia");
            d.machineState().residual = t.getInt("Residual") < 0 ? -1 : 1;
            return d;
        }),

        new Codec<>("tesla_coil", io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice.class, (d, t) -> {
            t.putDouble("Turns", d.turns());
            t.putInt("Blocks", d.blocks());
            t.putBoolean("Toroid", d.hasToroid());
            t.putBoolean("Point", d.hasPoint());
            t.putDouble("Earth", d.earthOhms());
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice(id);
            d.setTurns(t.getDouble("Turns"));
            d.setTower(t.getInt("Blocks"), t.getBoolean("Toroid"), t.getBoolean("Point"));
            d.setEarthOhms(t.getDouble("Earth"));
            return d;
        }),

        new Codec<>("receiving_coil", io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice.class, (d, t) -> {
            t.putDouble("Stored", d.stored());
            t.putInt("Ratio", d.ratio());
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice(id);
            d.restore(t.getDouble("Stored"), t.getInt("Ratio"));
            return d;
        }),

        new Codec<>("solar_panel", SolarPanelDevice.class, (d, t) -> {
            double[] n = d.aspect();
            t.putDouble("Nx", n[0]);
            t.putDouble("Ny", n[1]);
            t.putDouble("Nz", n[2]);
            for (int k = 0; k < SolarCells.STRIPS; k++) {
                t.putDouble("Sun" + k, d.shade(k));
            }
            t.putDouble("Open", d.openSky());
            t.putDouble("Lamps", d.lamps());
            t.putDouble("Air", d.air());
            t.putDouble("TempC", d.temperature());
            t.putBoolean("Burnt", d.isBurnt());
        }, (id, t) -> {
            SolarPanelDevice d = new SolarPanelDevice(id);
            d.setAspect(t.getDouble("Nx"), t.getDouble("Ny"), t.getDouble("Nz"));
            for (int k = 0; k < SolarCells.STRIPS; k++) {
                d.setShade(k, t.getDouble("Sun" + k));
            }
            d.setOpenSky(t.getDouble("Open"));
            d.setLamps(t.getDouble("Lamps"));
            d.setAir(t.getDouble("Air"));
            d.restore(t.getDouble("TempC"), t.getBoolean("Burnt"));
            return d;
        }),

        new Codec<>("solar_charger", SolarChargerLink.PanelSide.class, (d, t) -> saveCharger(d.link(), t),
            (id, t) -> loadCharger(t).panelSide()),

        new Codec<>("solar_charger_battery", SolarChargerLink.BatterySide.class, (d, t) -> saveCharger(d.link(), t),
            (id, t) -> loadCharger(t).batterySide()),

        new Codec<>("outstation", io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice.class, (d, t) -> {
            t.putInt("Number", d.number());
            t.putInt("Key", d.key());
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice(id);
            d.restore(t.getInt("Number"), t.getInt("Key"));
            return d;
        }),

        new Codec<>("outstation_sense", io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice.class, (d, t) -> {
            if (!Double.isNaN(d.faultAmps())) {
                t.putDouble("FaultI", d.faultAmps());
                t.putDouble("FaultR", d.faultOhms());
            }
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice(id);
            if (t.contains("FaultI")) {
                d.restore(t.getDouble("FaultI"), t.getDouble("FaultR"));
            }
            return d;
        }),

        new Codec<>("control_line", ControlRoomLink.Line.class, (d, t) -> saveControlRoom(d.link(), t),
            (id, t) -> loadControlRoom(t).line()),

        new Codec<>("control_supply", ControlRoomLink.Supply.class, (d, t) -> saveControlRoom(d.link(), t),
            (id, t) -> loadControlRoom(t).supply()),

        new Codec<>("thermopile", ThermopileDevice.class, (d, t) -> {
            t.putBoolean("Series", d.isSeries());
            t.putDouble("Hot", d.hotTemperature());
            t.putDouble("Cold", d.coldTemperature());
            t.putDouble("Wear", d.wear());
            t.putDouble("HotG", d.hotConductance());
            t.putDouble("HotT", d.hotReservoir());
            t.putDouble("ColdG", d.coldConductance());
            t.putDouble("ColdT", d.coldReservoir());
        }, (id, t) -> {
            ThermopileDevice d = new ThermopileDevice(id, t.getBoolean("Series"));
            d.setSurroundings(t.getDouble("HotG"), t.getDouble("HotT"), t.getDouble("ColdG"), t.getDouble("ColdT"));
            d.restore(t.getDouble("Hot"), t.getDouble("Cold"), t.getDouble("Wear"));
            return d;
        }),

        new Codec<>("voltage_regulator", VoltageRegulatorDevice.class, (d, t) -> {
            t.putDouble("Setpoint", d.setpoint());
            t.putBoolean("Ac", d.acScale());
            t.putDouble("Travel", d.pileState().travel);
            t.putDouble("Velocity", d.pileState().velocity);
        }, (id, t) -> {
            VoltageRegulatorDevice d = new VoltageRegulatorDevice(id, t.getDouble("Setpoint"));
            d.setAcScale(t.getBoolean("Ac"));
            d.pileState().travel = t.getDouble("Travel");
            d.pileState().velocity = t.getDouble("Velocity");
            return d;
        }),

        new Codec<>("field_controller", FieldControllerDevice.class, (d, t) -> {
            t.putDouble("Position", d.position());
            t.putDouble("Target", d.target());
        }, (id, t) -> {
            FieldControllerDevice d = new FieldControllerDevice(id, t.getDouble("Position"));
            d.setTarget(t.getDouble("Target"));
            return d;
        }),

        new Codec<>("lamp", LampDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("W", d.ratedPower());
            t.putDouble("Temp", d.temperature());
            t.putDouble("Tau", d.timeConstant());
            if (d.ratedLife() < Double.POSITIVE_INFINITY) {
                t.putDouble("Life", d.ratedLife());
            }
            t.putDouble("Wear", d.wear());
            t.putBoolean("Burnt", d.isBurnt());
        }, (id, t) -> {
            double v = t.getDouble("V"), w = t.getDouble("W");
            double tau = LampDevice.DEFAULT_TIME_CONSTANT, life = Double.POSITIVE_INFINITY;
            if (t.contains("Tau")) {
                tau = t.getDouble("Tau");
                if (t.contains("Life")) {
                    life = t.getDouble("Life");
                }
            } else {
                // a lamp saved before bulbs had lives: give it the life of the bulb it matches
                var bulb = io.github.bernasdzn.voltaic.content.lamp.LampBulb.byRating(v, w);
                if (bulb != null) {
                    tau = bulb.timeConstant();
                    life = bulb.lifeSeconds();
                }
            }
            LampDevice d = new LampDevice(id, v, w, tau, life, t.getDouble("Wear"), t.getBoolean("Burnt"));
            d.restore(t.getDouble("Temp"));
            return d;
        }),

        new Codec<>("electromagnet", ElectromagnetDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("R", d.coldResistance());
            t.putDouble("Flux", d.flux());
            t.putDouble("Temp", d.temperature());
            t.putBoolean("Burnt", d.isBurnt());
        }, (id, t) -> {
            ElectromagnetDevice d = new ElectromagnetDevice(id, t.getDouble("V"), t.getDouble("R"),
                MagnetCore.Geometry.DEFAULT);
            d.restore(t.getDouble("Flux"), t.getDouble("Temp"), t.getBoolean("Burnt"));
            return d;
        }),

        new Codec<>("lifting_magnet", LiftingMagnetDevice.class, (d, t) -> {
            t.putDouble("M", d.magnetisation());
            t.putDouble("Temp", d.temperature());
            t.putBoolean("Burnt", d.isBurnt());
        }, (id, t) -> {
            LiftingMagnetDevice d = new LiftingMagnetDevice(id);
            d.restore(t.getDouble("M"), t.getDouble("Temp"), t.getBoolean("Burnt"));
            return d;
        }),

        // without these two an LED pilot light or horn speaker vanished from the save and
        // every wire on it was dropped as "no device" when the world loaded again
        new Codec<>("led", LedDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putInt("Colour", d.colour().ordinal());
            t.putBoolean("Burnt", d.isBurnt());
        }, (id, t) -> new LedDevice(id, t.getDouble("V"), LedDevice.Colour.of(t.getInt("Colour")),
            t.getBoolean("Burnt"))),

        new Codec<>("loudspeaker", LoudspeakerDevice.class, (d, t) -> {
            t.putDouble("Ohms", d.impedance());
            t.putDouble("W", d.ratedWatts());
            t.putDouble("LoudW", d.loudWatts());
            t.putBoolean("Burnt", d.burnt());
        }, (id, t) -> new LoudspeakerDevice(id, t.getDouble("Ohms"), t.getDouble("W"), t.getDouble("LoudW"),
            t.getBoolean("Burnt"))),

        new Codec<>("switch", SwitchDevice.class, (d, t) -> {
            t.putBoolean("Closed", d.isClosed());
            t.putBoolean("Inline", d.isInline());
        }, (id, t) -> new SwitchDevice(id, t.getBoolean("Closed"), t.getBoolean("Inline"))),

        new Codec<>("fuse", FuseDevice.class, (d, t) -> {
            t.putDouble("Rating", d.rating());
            t.putBoolean("Inline", d.isInline());
            t.putDouble("Heat", d.heat());
            t.putBoolean("Blown", d.isBlown());
        }, (id, t) -> {
            FuseDevice d = new FuseDevice(id, t.getDouble("Rating"), t.getBoolean("Inline"));
            d.restore(t.getDouble("Heat"), t.getBoolean("Blown"));
            return d;
        }),

        new Codec<>("battery", BatteryDevice.class, (d, t) -> {
            BatteryRating r = d.rating();
            BatteryState s = d.state();
            t.putString("Chemistry", r.chemistry().key);
            t.putInt("Cells", r.cells());
            t.putDouble("Ah", r.ampHours());
            t.putDouble("R", r.ohms());
            t.putDouble("WaterMl", r.waterMl());
            t.putDouble("Soc", d.stateOfCharge());
            t.putDouble("Surface", s.surfaceCharge());
            t.putDouble("Sulphate", s.sulphate());
            t.putDouble("Wear", s.wear());
            t.putDouble("Water", s.water());
            t.putDouble("Temperature", s.temperature());
            t.putDouble("Ambient", d.ambient());
        }, (id, t) -> {
            if (!t.contains("Chemistry")) { // saved before cells had a chemistry
                return new BatteryDevice(id, BatteryBlock.LEAD_ACID, new BatteryState(t.getDouble("Soc")));
            }
            BatteryRating r = new BatteryRating(Chemistry.of(t.getString("Chemistry")), t.getInt("Cells"),
                t.getDouble("Ah"), t.getDouble("R"), t.getDouble("WaterMl"));
            BatteryState s = new BatteryState(0);
            s.setCondition(t.getDouble("Sulphate"), t.getDouble("Wear"), t.getDouble("Water"));
            s.setCharge(t.getDouble("Soc"), t.getDouble("Surface"), r.chemistry());
            s.setTemperature(t.getDouble("Temperature"));
            BatteryDevice d = new BatteryDevice(id, r, s);
            d.setAmbient(t.getDouble("Ambient"));
            return d;
        }),

        new Codec<>("resistor", ResistorDevice.class, (d, t) -> {
            t.putDouble("R", d.resistance());
            t.putBoolean("Inline", d.isInline());
            t.putString("Domain", d.domain().name());
        }, (id, t) -> new ResistorDevice(id, t.getDouble("R"), t.getBoolean("Inline"),
            t.contains("Domain") ? Device.Domain.valueOf(t.getString("Domain")) : Device.Domain.ANY)),

        new Codec<>("meter", MeterDevice.class, (d, t) -> {
            t.putString("Kind", d.kind().name());
            t.putBoolean("Inline", d.isInline());
        }, (id, t) -> new MeterDevice(id, MeterDevice.Kind.valueOf(t.getString("Kind")), t.getBoolean("Inline"))),

        // the register lives here, not in the block entity: the grid keeps the disc turning
        // while the meter's chunk is unloaded
        new Codec<>("watt_hour_meter", io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice.class,
            (d, t) -> {
                t.putDouble("Revs", d.revolutions());
                t.putDouble("Speed", d.speed());
            }, (id, t) -> new io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice(id, t.getDouble("Revs"),
                t.getDouble("Speed"))),

        // the reel and the shaft are its block entity's
        new Codec<>("tape_head", TapeHeadDevice.class, (d, t) -> {}, (id, t) -> new TapeHeadDevice(id)),

        // two screws, and the number that is set beside them
        new Codec<>("network_line", NetworkLineDevice.class, (d, t) -> t.putInt("Station", d.station()), (id, t) -> {
            NetworkLineDevice d = new NetworkLineDevice(id);
            d.setStation(t.getInt("Station"));
            return d;
        }),

        // its block entity hangs up a handset that was in somebody's hand
        new Codec<>("telephone", TelephoneDevice.class, (d, t) -> t.putBoolean("OffHook", d.isOffHook()), (id, t) -> {
            TelephoneDevice d = new TelephoneDevice(id);
            d.setOffHook(t.getBoolean("OffHook"));
            return d;
        }),
        // calls end with a reload; what stands together stays together
        new Codec<>("line_selector", LineSelectorDevice.class, (d, t) -> {
            t.putInt("Number", d.number());
            t.putLong("Exchange", d.exchange().selectors().get(0).id());
        }, DeviceCodecs::loadSelector),

        new Codec<>("set_supply", io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVolts());
            t.putDouble("W", d.ratedWatts());
            t.putBoolean("On", d.isOn());
            t.putDouble("Heat", d.heat());
            t.putBoolean("Blown", d.isBlown());
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice(id, t.getDouble("V"), t.getDouble("W"), t.getBoolean("On"));
            d.restore(t.getDouble("Heat"), t.getBoolean("Blown"));
            return d;
        }),

        new Codec<>("picture_sockets", io.github.bernasdzn.voltaic.solver.television.SignalDevice.class, (d, t) -> {
            byte[] ports = new byte[d.portCount()];
            for (int i = 0; i < ports.length; i++) {
                ports[i] = (byte) d.port(i).ordinal();
            }
            t.putByteArray("Ports", ports);
        }, (id, t) -> {
            byte[] ports = t.getByteArray("Ports");
            var kinds = new io.github.bernasdzn.voltaic.solver.television.SignalDevice.Port[ports.length];
            for (int i = 0; i < ports.length; i++) {
                kinds[i] = io.github.bernasdzn.voltaic.solver.television.SignalDevice.Port.values()[ports[i]];
            }
            return new io.github.bernasdzn.voltaic.solver.television.SignalDevice(id, kinds);
        }),

        new Codec<>("junction", JunctionDevice.class, (d, t) -> {}, (id, t) -> new JunctionDevice(id)),
        new Codec<>("guideway_station", io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice.class,
            (d, t) -> {
                t.putDouble("Joules", d.joules());
                t.putDouble("TempC", d.temperatureC());
            },
            (id, t) -> {
                var d = new io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice(id);
                d.restore(t.getDouble("Joules"), t.getDouble("TempC"));
                return d;
            }),
        new Codec<>("guideway_connector", io.github.bernasdzn.voltaic.solver.grid.device.GuidewayConnectorDevice.class, (d, t) -> {},
            (id, t) -> new io.github.bernasdzn.voltaic.solver.grid.device.GuidewayConnectorDevice(id)),
        new Codec<>("rail_bond", io.github.bernasdzn.voltaic.solver.grid.device.RailBondDevice.class, (d, t) -> {},
            (id, t) -> new io.github.bernasdzn.voltaic.solver.grid.device.RailBondDevice(id)),

        new Codec<>("earth_leakage_breaker", io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice.class,
            (d, t) -> {
                t.putDouble("V", d.ratedVolts());
                t.putDouble("Sensitivity", d.sensitivity());
                t.putBoolean("Closed", d.isClosed());
                t.putBoolean("Tripped", d.isTripped());
            }, (id, t) -> {
                var d = new io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice(id, t.getDouble("V"),
                    t.getDouble("Sensitivity"), t.getBoolean("Closed"));
                d.restore(t.getBoolean("Closed"), t.getBoolean("Tripped"));
                return d;
            }),

        new Codec<>("surge_arrester", io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice.class, (d, t) -> {
            t.putDouble("V", d.rating());
            t.putInt("Surges", d.surges());
            t.putDouble("Last", d.lastSurge());
            t.putDouble("Greatest", d.greatestSurge());
            for (int p = 0; p < 2; p++) {
                t.putString("Stack" + p, d.stack(p).name());
                t.putDouble("Wear" + p, d.wear(p));
                t.putDouble("T" + p, d.temperature(p));
            }
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice(id, t.getDouble("V"));
            d.restoreCounter(t.getInt("Surges"), t.getDouble("Last"), t.getDouble("Greatest"));
            for (int p = 0; p < 2; p++) {
                d.restore(p, io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice.Stack.valueOf(t.getString("Stack" + p)),
                    t.getDouble("Wear" + p), t.getDouble("T" + p));
            }
            return d;
        }),

        new Codec<>("earth_electrode", EarthElectrodeDevice.class, (d, t) -> {
            t.putDouble("X", d.x());
            t.putDouble("Y", d.y());
            t.putDouble("Z", d.z());
            t.putDouble("L", d.length());
            t.putDouble("Rho", d.resistivity());
        }, (id, t) -> {
            EarthElectrodeDevice d = new EarthElectrodeDevice(id);
            d.setSoil(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"), t.getDouble("L"), t.getDouble("Rho"));
            return d;
        }),

        new Codec<>("alternator", AlternatorDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("VA", d.ratedVa());
            t.putDouble("RatedRpm", d.ratedRpm());
            t.putDouble("Hz", d.ratedHz());
            t.putDouble("Rpm", d.rpm());
            t.putDouble("Excitation", d.excitation());
            t.putDouble("Angle", d.angle());
            t.putDouble("FieldI", d.fieldState().current);
            t.putInt("FieldResidual", d.fieldState().residual);
            t.putDouble("ExciterIf", d.exciterState().fieldCurrent);
            t.putDouble("ExciterIa", d.exciterState().armatureCurrent);
            t.putInt("ExciterResidual", d.exciterState().residual);
        }, (id, t) -> {
            AlternatorDevice d = new AlternatorDevice(id, t.getDouble("V"), t.getDouble("VA"),
                t.getDouble("RatedRpm"), t.getDouble("Hz"));
            d.setRpm(t.getDouble("Rpm"));
            d.releaseShaft(); // until its block entity ticks
            d.setExcitation(t.getDouble("Excitation"));
            d.setAngle(t.getDouble("Angle"));
            if (t.contains("FieldI")) {
                d.fieldState().current = t.getDouble("FieldI");
                d.fieldState().residual = t.getInt("FieldResidual") < 0 ? -1 : 1;
                d.exciterState().fieldCurrent = t.getDouble("ExciterIf");
                d.exciterState().armatureCurrent = t.getDouble("ExciterIa");
                d.exciterState().residual = t.getInt("ExciterResidual") < 0 ? -1 : 1;
            } else {
                d.excite(); // saved before the field was a winding: it was running at its setting
            }
            return d;
        }),

        new Codec<>("induction_motor", InductionMotorDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("VA", d.ratedVa());
            t.putDouble("RatedRpm", d.ratedRpm());
            t.putDouble("Hz", d.ratedHz());
            t.putDouble("Slip", d.slip());
        }, (id, t) -> {
            InductionMotorDevice d = new InductionMotorDevice(id, t.getDouble("V"), t.getDouble("VA"),
                t.getDouble("RatedRpm"), t.getDouble("Hz"));
            d.setSlip(t.getDouble("Slip"));
            return d;
        }),

        new Codec<>("transformer", TransformerDevice.class, (d, t) -> {
            t.putDouble("Vp", d.primaryVoltage());
            t.putDouble("Vs", d.secondaryVoltage());
            t.putDouble("VA", d.ratedVa());
            t.putDouble("Hz", d.ratedHz());
            t.putInt("Tap", d.tap());
        }, (id, t) -> {
            TransformerDevice d = new TransformerDevice(id, t.getDouble("Vp"), t.getDouble("Vs"),
                t.getDouble("VA"), t.getDouble("Hz"));
            d.setTap(t.getInt("Tap"));
            return d;
        }),

        new Codec<>("breaker", BreakerDevice.class, (d, t) -> {
            t.putDouble("Rating", d.rating());
            t.putBoolean("Closed", d.isClosed());
            t.putBoolean("Tripped", d.isTripped());
            t.putDouble("Heat", d.heat());
        }, (id, t) -> {
            BreakerDevice d = new BreakerDevice(id, t.getDouble("Rating"), t.getBoolean("Closed"));
            d.restore(t.getBoolean("Closed"), t.getBoolean("Tripped"), t.getDouble("Heat"));
            return d;
        }),

        new Codec<>("arc_furnace", ArcFurnaceDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("VA", d.ratedVa());
            t.putDouble("Hz", d.ratedHz());
        }, (id, t) -> new ArcFurnaceDevice(id, t.getDouble("V"), t.getDouble("VA"), t.getDouble("Hz"))),

        new Codec<>("capacitor_bank", CapacitorBankDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("Hz", d.ratedHz());
            t.putDouble("Step", d.stepVar());
            t.putInt("Max", d.maxSteps());
            t.putInt("Steps", d.steps());
            double[] v = d.stepVoltages();
            long[] bits = new long[v.length];
            for (int i = 0; i < v.length; i++) {
                bits[i] = Double.doubleToLongBits(v[i]);
            }
            t.putLongArray("StepV", bits);
        }, (id, t) -> {
            CapacitorBankDevice d = new CapacitorBankDevice(id, t.getDouble("V"), t.getDouble("Hz"),
                t.getDouble("Step"), t.getInt("Max"));
            long[] bits = t.getLongArray("StepV");
            double[] v = new double[bits.length];
            for (int i = 0; i < bits.length; i++) {
                v[i] = Double.longBitsToDouble(bits[i]);
            }
            d.restore(t.getInt("Steps"), v);
            return d;
        }),

        new Codec<>("synchroscope", SynchroscopeDevice.class, (d, t) -> {}, (id, t) -> new SynchroscopeDevice(id)),

        new Codec<>("rectifier_ac", RectifierLink.AcSide.class, (d, t) -> saveLink(d.link(), t),
            (id, t) -> loadLink(t).acSide()),

        new Codec<>("rectifier_dc", RectifierLink.DcSide.class, (d, t) -> saveLink(d.link(), t),
            (id, t) -> loadLink(t).dcSide()),

        new Codec<>("inverter_dc", io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.DcSide.class, (d, t) -> saveInverter(d.link(), t),
            (id, t) -> loadInverter(t).dcSide()),

        new Codec<>("inverter_ac", io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.AcSide.class, (d, t) -> saveInverter(d.link(), t),
            (id, t) -> loadInverter(t).acSide()),

        new Codec<>("three_phase_motor", io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("VA", d.ratedVa());
            t.putDouble("RatedRpm", d.ratedRpm());
            t.putDouble("Hz", d.ratedHz());
            t.putDouble("Rpm", d.rpm());
        }, (id, t) -> {
            var d = new io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice(id, t.getDouble("V"), t.getDouble("VA"), t.getDouble("RatedRpm"), t.getDouble("Hz"));
            d.setRpm(t.getDouble("Rpm"));
            return d;
        }),

        new Codec<>("board", BoardDevice.class, (d, t) -> {
            t.putString("Design", d.design().encode());
            t.putBoolean("Burnt", d.burnt());
            t.putBoolean("PinTerminals", true); // one terminal per pin (see BoardDevice#legacyTerminal)
        }, (id, t) -> new BoardDevice(id, decodeDesign(t.getString("Design")), t.getBoolean("Burnt"))),

        new Codec<>("relay_coil", RelayLink.Coil.class, (d, t) -> saveRelay(d.link(), t),
            (id, t) -> loadRelay(t).coil()),

        new Codec<>("relay_contact", RelayLink.Contact.class, (d, t) -> saveRelay(d.link(), t),
            (id, t) -> loadRelay(t).contact()),

        new Codec<>("rod_drive", RodDriveDevice.class, (d, t) -> {
            t.putDouble("Carriage", d.carriage());
            t.putDouble("Rod", d.rod());
            t.putBoolean("Holds", d.holds());
            t.putDouble("I", d.heldAmps());
        }, (id, t) -> {
            RodDriveDevice d = new RodDriveDevice(id);
            d.restore(t.getDouble("Carriage"), t.getDouble("Rod"), t.getBoolean("Holds"), t.getDouble("I"));
            return d;
        }),

        new Codec<>("slide_wire", SlideWireDevice.class, (d, t) -> t.putDouble("Place", d.place()), (id, t) -> {
            SlideWireDevice d = new SlideWireDevice(id);
            d.setPlace(t.getDouble("Place"));
            return d;
        }),

        new Codec<>("signal_source", SignalSourceDevice.class, (d, t) -> {
            t.put("Wave", saveWave(d.waveform()));
            t.putDouble("R", d.resistance());
            t.putBoolean("Connected", d.isConnected());
            t.putBoolean("Keyed", d.isKeyed());
            t.putDouble("Weight", d.frequencyWeight());
            t.putString("Domain", d.domain().name());
        }, (id, t) -> {
            SignalSourceDevice d = new SignalSourceDevice(id, loadWave(t.getCompound("Wave")), t.getDouble("R"),
                Device.Domain.valueOf(t.getString("Domain")));
            d.setConnected(t.getBoolean("Connected"));
            d.setKeyed(t.getBoolean("Keyed"));
            d.setFrequencyWeight(t.getDouble("Weight"));
            return d;
        }),

        new Codec<>("three_phase_source", ThreePhaseSourceDevice.class, (d, t) -> {
            t.putDouble("V", d.lineVoltage());
            t.putDouble("Hz", d.frequency());
            t.putDouble("Phase", d.phase());
            t.putDouble("R", d.resistance());
            t.putBoolean("Reversed", d.isReversed());
            t.putBoolean("Connected", d.isConnected());
        }, (id, t) -> {
            ThreePhaseSourceDevice d = new ThreePhaseSourceDevice(id, t.getDouble("V"), t.getDouble("Hz"),
                t.getDouble("Phase"), t.getDouble("R"));
            d.configure(t.getDouble("V"), t.getDouble("Hz"), t.getDouble("Phase"), t.getDouble("R"),
                t.getBoolean("Reversed"), t.getBoolean("Connected"));
            return d;
        }),

        new Codec<>("current_source", CurrentSourceDevice.class, (d, t) -> {
            t.put("Wave", saveWave(d.waveform()));
            t.putDouble("Compliance", d.compliance());
            t.putBoolean("Enabled", d.isEnabled());
        }, (id, t) -> {
            CurrentSourceDevice d = new CurrentSourceDevice(id, loadWave(t.getCompound("Wave")),
                t.getDouble("Compliance"));
            d.setEnabled(t.getBoolean("Enabled"));
            return d;
        }),

        new Codec<>("electronic_load", ElectronicLoadDevice.class, (d, t) -> {
            t.putString("Mode", d.mode().name());
            t.putDouble("R", d.setResistance());
            t.putDouble("I", d.setCurrent());
            t.putDouble("P", d.setPower());
            t.putBoolean("Enabled", d.isEnabled());
        }, (id, t) -> {
            ElectronicLoad.Mode mode = ElectronicLoad.Mode.valueOf(t.getString("Mode"));
            ElectronicLoadDevice d = new ElectronicLoadDevice(id, mode, t.getDouble("R"), t.getDouble("I"),
                t.getDouble("P"));
            d.configure(mode, t.getDouble("R"), t.getDouble("I"), t.getDouble("P"), t.getBoolean("Enabled"));
            return d;
        })
    );

    private static CompoundTag saveWave(Waveform w) {
        CompoundTag t = new CompoundTag();
        t.putString("Shape", w.shape.name());
        t.putDouble("F", w.frequency);
        t.putDouble("A", w.amplitude);
        t.putDouble("Offset", w.offset);
        t.putDouble("Duty", w.duty);
        t.putDouble("Phase", w.phase);
        t.putString("Mod", w.modulation.name());
        t.putDouble("ModF", w.modFrequency);
        t.putDouble("Depth", w.modDepth);
        t.putDouble("Dev", w.deviation);
        return t;
    }

    private static Waveform loadWave(CompoundTag t) {
        Waveform w = new Waveform();
        try {
            w.shape = Waveform.Shape.valueOf(t.getString("Shape"));
            w.modulation = Waveform.Modulation.valueOf(t.getString("Mod"));
        } catch (IllegalArgumentException e) {
            w.shape = Waveform.Shape.DC;
        }
        w.frequency = t.getDouble("F");
        w.amplitude = t.getDouble("A");
        w.offset = t.getDouble("Offset");
        w.duty = t.getDouble("Duty");
        w.phase = t.getDouble("Phase");
        w.modFrequency = t.getDouble("ModF");
        w.modDepth = t.getDouble("Depth");
        w.deviation = t.getDouble("Dev");
        return w;
    }

    /**
     * The two halves of a rectifier are saved separately but must share one link:
     * the first half loaded creates it and the second picks it up.
     */
    private static final Map<Long, RectifierLink> PENDING_LINKS = new HashMap<>();
    private static final Map<Long, RelayLink> PENDING_RELAYS = new HashMap<>();
    private static final Map<Long, io.github.bernasdzn.voltaic.solver.grid.device.InverterLink> PENDING_INVERTERS = new HashMap<>();
    /** Selectors read so far, by the exchange they stand in. */
    private static final Map<Long, SolarChargerLink> PENDING_CHARGERS = new HashMap<>();
    private static final Map<Long, ControlRoomLink> PENDING_CONTROL_ROOMS = new HashMap<>();
    private static final Map<Long, List<LineSelectorDevice>> PENDING_EXCHANGES = new HashMap<>();

    private static void saveLink(RectifierLink link, CompoundTag t) {
        t.putLong("AcId", link.acSide().id());
        t.putLong("DcId", link.dcSide().id());
        t.putDouble("Vac", link.ratedAcVoltage());
        t.putDouble("Vdc", link.ratedDcVoltage());
        t.putDouble("W", link.ratedWatts());
    }

    private static synchronized RectifierLink loadLink(CompoundTag t) {
        long ac = t.getLong("AcId");
        RectifierLink link = PENDING_LINKS.remove(ac);
        if (link == null) {
            link = new RectifierLink(ac, t.getLong("DcId"), t.getDouble("Vac"), t.getDouble("Vdc"), t.getDouble("W"));
            PENDING_LINKS.put(ac, link);
        }
        return link;
    }

    private static void saveInverter(io.github.bernasdzn.voltaic.solver.grid.device.InverterLink link, CompoundTag t) {
        var ac = link.acSide();
        t.putLong("DcId", link.dcSide().id());
        t.putLong("AcId", ac.id());
        t.putString("Duty", link.duty().name());
        t.putDouble("Joules", link.dcSide().joules());
        t.putDouble("Charge", link.dcSide().chargeVolts());
        t.putDouble("TempC", ac.temperatureC());
        t.putDouble("Angle", ac.state().angle);
        t.putDouble("Hz", ac.signedHertz());
        t.putDouble("Peak", ac.state().peak);
        t.putBoolean("Closed", ac.state().closed);
        t.putDouble("SetHz", ac.setHertz());
        t.putBoolean("On", ac.isOn());
    }

    private static synchronized io.github.bernasdzn.voltaic.solver.grid.device.InverterLink loadInverter(CompoundTag t) {
        long dc = t.getLong("DcId");
        var link = PENDING_INVERTERS.remove(dc);
        if (link == null) {
            link = new io.github.bernasdzn.voltaic.solver.grid.device.InverterLink(dc, t.getLong("AcId"), io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.Duty.valueOf(t.getString("Duty")));
            link.acSide().setHertz(t.getDouble("SetHz"));
            link.acSide().setOn(t.getBoolean("On"));
            link.dcSide().setChargeVolts(t.getDouble("Charge"));
            link.restore(t.getDouble("Joules"), t.getDouble("TempC"), t.getDouble("Angle"), t.getDouble("Hz"), t.getDouble("Peak"),
                t.getBoolean("Closed"));
            PENDING_INVERTERS.put(dc, link);
        }
        return link;
    }

    private static void saveControlRoom(ControlRoomLink link, CompoundTag t) {
        t.putLong("LineId", link.line().id());
        t.putLong("SupplyId", link.supply().id());
        t.putDouble("Reserve", link.supply().reserve());
        t.putIntArray("Stations", link.line().stations().stream().flatMapToInt(s -> java.util.stream.IntStream.of(s.number(), s.serial())).toArray());
    }

    private static synchronized ControlRoomLink loadControlRoom(CompoundTag t) {
        long line = t.getLong("LineId");
        ControlRoomLink link = PENDING_CONTROL_ROOMS.remove(line);
        if (link == null) {
            link = new ControlRoomLink(line, t.getLong("SupplyId"));
            link.supply().restore(t.getDouble("Reserve"));
            int[] s = t.getIntArray("Stations");
            for (int i = 0; i + 1 < s.length; i += 2) {
                link.line().remember(s[i], s[i + 1]);
            }
            PENDING_CONTROL_ROOMS.put(line, link);
        }
        return link;
    }

    private static void saveCharger(SolarChargerLink link, CompoundTag t) {
        t.putLong("PanelId", link.panelSide().id());
        t.putLong("BatteryId", link.batterySide().id());
        t.putDouble("Joules", link.batterySide().joules());
        t.putDouble("Charge", link.batterySide().chargeVolts());
        t.putBoolean("Floats", link.batterySide().floats());
        t.putBoolean("On", link.batterySide().isOn());
    }

    private static synchronized SolarChargerLink loadCharger(CompoundTag t) {
        long panels = t.getLong("PanelId");
        SolarChargerLink link = PENDING_CHARGERS.remove(panels);
        if (link == null) {
            link = new SolarChargerLink(panels, t.getLong("BatteryId"));
            link.batterySide().setChargeVolts(t.getDouble("Charge"));
            link.batterySide().setOn(t.getBoolean("On"));
            link.batterySide().restore(t.getDouble("Joules"), t.getBoolean("Floats"));
            PENDING_CHARGERS.put(panels, link);
        }
        return link;
    }

    /** A design from saved text, or an empty one (which never runs) if the text is damaged. */
    public static BoardDesign decodeDesign(String text) {
        try {
            return BoardDesign.decode(text);
        } catch (IllegalArgumentException e) {
            return new BoardDesign();
        }
    }

    private static void saveRelay(RelayLink link, CompoundTag t) {
        t.putLong("CoilId", link.coil().id());
        t.putLong("ContactId", link.contact().id());
        t.putDouble("CoilV", link.coilVoltage());
        t.putDouble("CoilW", link.coilWatts());
        t.putDouble("Tau", link.timeConstant());
        t.putDouble("Rating", link.contactRating());
        t.putBoolean("NC", link.contact().isNormallyClosed());
        t.putBoolean("CutOut", link.contact().isCutOut());
        t.putBoolean("Picked", link.isPickedUp());
        t.putBoolean("Welded", link.contact().isWelded());
        t.putDouble("Heat", link.contact().heat());
    }

    /** Like {@link #loadLink}: the coil and the contact of a relay share one link. */
    private static synchronized RelayLink loadRelay(CompoundTag t) {
        long coil = t.getLong("CoilId");
        RelayLink link = PENDING_RELAYS.remove(coil);
        if (link == null) {
            link = new RelayLink(coil, t.getLong("ContactId"), t.getDouble("CoilV"), t.getDouble("CoilW"),
                t.getDouble("Tau"), t.getDouble("Rating"), t.getBoolean("NC"));
            link.contact().setCutOut(t.getBoolean("CutOut"));
            link.contact().restore(t.getBoolean("Welded"), t.getDouble("Heat"));
            link.restorePickedUp(t.getBoolean("Picked"));
            PENDING_RELAYS.put(coil, link);
        }
        return link;
    }

    private static synchronized LineSelectorDevice loadSelector(long id, CompoundTag t) {
        LineSelectorDevice d = new LineSelectorDevice(id, t.getInt("Number"));
        PENDING_EXCHANGES.computeIfAbsent(t.getLong("Exchange"), k -> new ArrayList<>()).add(d);
        return d;
    }

    /**
     * To call once a save has been read: puts selectors together to their exchanges again, and forgets halves whose other half never came (its entry
     * was damaged), which the next world opened could otherwise take for its own.
     */
    static synchronized void finishLoading() {
        PENDING_EXCHANGES.values().forEach(Exchange::of);
        PENDING_EXCHANGES.clear();
        PENDING_LINKS.clear();
        PENDING_INVERTERS.clear();
        PENDING_CHARGERS.clear();
        PENDING_CONTROL_ROOMS.clear();
        PENDING_RELAYS.clear();
    }

    private DeviceCodecs() {}

    /** Saves a device, or returns null if its type has no codec. */
    public static CompoundTag save(Device device) {
        for (Codec<?> c : CODECS) {
            if (c.type() == device.getClass()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("Type", c.key());
                tag.putLong("Id", device.id());
                c.write(device, tag);
                if (device.frame() != null) {
                    Frame f = device.frame();
                    CompoundTag ft = new CompoundTag();
                    ft.putDouble("V", f.ratedVolts());
                    ft.putDouble("Moisture", f.moisture());
                    ft.putDouble("Damage", f.damage());
                    ft.putInt("Fault", f.faultConductor());
                    tag.put("Frame", ft);
                }
                return tag;
            }
        }
        return null;
    }

    /** Loads a device, or returns null for an unknown type. */
    public static Device load(CompoundTag tag) {
        String key = tag.getString("Type");
        for (Codec<?> c : CODECS) {
            if (c.key().equals(key)) {
                Device d = c.load().apply(tag.getLong("Id"), tag);
                if (tag.contains("Frame")) {
                    CompoundTag ft = tag.getCompound("Frame");
                    Frame.fit(d, ft.getDouble("V")).restore(ft.getDouble("Moisture"), ft.getDouble("Damage"),
                        ft.getInt("Fault"));
                }
                return d;
            }
        }
        return null;
    }
}
