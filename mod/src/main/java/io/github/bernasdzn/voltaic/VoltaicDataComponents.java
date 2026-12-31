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
package io.github.bernasdzn.voltaic;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item data components. */
public final class VoltaicDataComponents {
    private static final DeferredRegister<DataComponentType<?>> REGISTER =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Voltaic.MOD_ID);

    /** A circuit card's board design, as {@link io.github.bernasdzn.voltaic.solver.board.BoardDesign#encode} text. */
    public static final Supplier<DataComponentType<String>> BOARD_DESIGN = REGISTER.register("board_design",
        () -> DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(65535))
            .build());

    /** Set on a circuit card that burnt out. */
    public static final Supplier<DataComponentType<Boolean>> BURNT = REGISTER.register("burnt",
        () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            .build());

    /**
     * The copper on a circuit card that melted open in service (traces, vias, jumpers), as
     * {@link io.github.bernasdzn.voltaic.content.board.CircuitCardItem#copperKey} keys.
     */
    public static final Supplier<DataComponentType<java.util.List<String>>> MELTED_COPPER = REGISTER.register("melted_copper",
        () -> DataComponentType.<java.util.List<String>>builder().persistent(Codec.STRING.listOf())
            .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

    /** How well each fabrication step went, carried on a board from step to step. */
    public static final Supplier<DataComponentType<io.github.bernasdzn.voltaic.content.board.fab.BoardQuality>> QUALITY =
        REGISTER.register("board_quality", () -> DataComponentType.<io.github.bernasdzn.voltaic.content.board.fab.BoardQuality>builder()
            .persistent(io.github.bernasdzn.voltaic.content.board.fab.BoardQuality.CODEC)
            .networkSynchronized(io.github.bernasdzn.voltaic.content.board.fab.BoardQuality.STREAM_CODEC).build());

    /** Set on a board whose component legend has been screen printed. */
    public static final Supplier<DataComponentType<Boolean>> LEGEND = REGISTER.register("legend",
        () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            .build());

    /** What the test fixture found on a card. */
    public static final Supplier<DataComponentType<io.github.bernasdzn.voltaic.content.board.fab.TestReport>> TEST_REPORT =
        REGISTER.register("test_report", () -> DataComponentType.<io.github.bernasdzn.voltaic.content.board.fab.TestReport>builder()
            .persistent(io.github.bernasdzn.voltaic.content.board.fab.TestReport.CODEC)
            .networkSynchronized(io.github.bernasdzn.voltaic.content.board.fab.TestReport.STREAM_CODEC).build());

    /**
     * The holes in a Morse tape (punched tape, and the tape in a hand perforator): one
     * character a punch, '.' a dot, '-' a dash, ' ' a space.
     */
    public static final Supplier<DataComponentType<String>> TAPE_HOLES = REGISTER.register("tape_holes",
        () -> DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
            .build());

    /** What a Morse register inked on its paper: one character a tick of tape, '1' inked, '0' clean. */
    public static final Supplier<DataComponentType<String>> TAPE_INK = REGISTER.register("tape_ink",
        () -> DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
            .build());

    /** What is on a reel of magnetic tape. */
    public static final Supplier<DataComponentType<io.github.bernasdzn.voltaic.content.recorder.TapeRecording>> TAPE_RECORDING =
        REGISTER.register("tape_recording", () -> DataComponentType.<io.github.bernasdzn.voltaic.content.recorder.TapeRecording>builder()
            .persistent(io.github.bernasdzn.voltaic.content.recorder.TapeRecording.CODEC)
            .networkSynchronized(io.github.bernasdzn.voltaic.content.recorder.TapeRecording.STREAM_CODEC)
            .build());

    /** What is on a magnetic drum that was picked up. */
    public static final Supplier<DataComponentType<io.github.bernasdzn.voltaic.content.bus.DrumRecording>> DRUM_RECORDING =
        REGISTER.register("drum_recording", () -> DataComponentType.<io.github.bernasdzn.voltaic.content.bus.DrumRecording>builder()
            .persistent(io.github.bernasdzn.voltaic.content.bus.DrumRecording.CODEC)
            .networkSynchronized(io.github.bernasdzn.voltaic.content.bus.DrumRecording.STREAM_CODEC)
            .build());

    /** How much of a lamp bulb's filament life is used up, 0 to 1 (absent on a new bulb). */
    public static final Supplier<DataComponentType<Float>> FILAMENT_WEAR = REGISTER.register("filament_wear",
        () -> DataComponentType.<Float>builder().persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT)
            .build());

    /** How much of a thermopile's cells is gone, 0 to 1, molten (absent on a new one). */
    public static final Supplier<DataComponentType<Float>> THERMOPILE_WEAR = REGISTER.register("thermopile_wear",
        () -> DataComponentType.<Float>builder().persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT)
            .build());

    /** Set on a stack of ore that has been through a magnet's field on a belt or depot once. */
    public static final Supplier<DataComponentType<net.minecraft.util.Unit>> MAGNETICALLY_SEPARATED =
        REGISTER.register("magnetically_separated", () -> DataComponentType.<net.minecraft.util.Unit>builder()
            .persistent(net.minecraft.util.Unit.CODEC).networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE))
            .build());

    /** What is in a fuel assembly that has been in a reactor. */
    public static final Supplier<DataComponentType<io.github.bernasdzn.voltaic.content.nuclear.Fuelled>> FUELLED =
        REGISTER.register("fuelled", () -> DataComponentType.<io.github.bernasdzn.voltaic.content.nuclear.Fuelled>builder()
            .persistent(io.github.bernasdzn.voltaic.content.nuclear.Fuelled.CODEC).networkSynchronized(io.github.bernasdzn.voltaic.content.nuclear.Fuelled.STREAM_CODEC)
            .build());

    private VoltaicDataComponents() {}

    static void register(IEventBus bus) {
        REGISTER.register(bus);
    }

}
