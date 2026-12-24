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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * A machine that ships with the mod as a schematic, {@code data/voltaic/structure/machines/<name>.nbt}.
 * It is read from the mod's own file, so that the client has it on any server.
 */
public final class MachineFile {
    private static final String EXTENSION = ".nbt";

    /** One of its blocks, counted from its corner, with what its block entity holds. */
    public record Placed(BlockPos pos, BlockState state, @Nullable CompoundTag data) {}

    public final String name;
    public final List<Placed> blocks = new ArrayList<>();
    /** Blocks it asks for that aren't in the game. */
    public final List<String> unknown = new ArrayList<>();

    private MachineFile(String name) {
        this.name = name;
    }

    private static Path folder() {
        return ModList.get().getModFileById(Voltaic.MOD_ID).getFile()
            .findResource("data", Voltaic.MOD_ID, "structure", "machines");
    }

    /** Every machine there is. */
    public static List<String> names() throws IOException {
        try (Stream<Path> files = Files.list(folder())) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(EXTENSION))
                .map(n -> n.substring(0, n.length() - EXTENSION.length())).sorted().toList();
        }
    }

    /** The schematic as it is in the mod's file. */
    public static byte[] bytes(String name) throws IOException {
        return Files.readAllBytes(folder().resolve(name + EXTENSION));
    }

    public static MachineFile read(String name) {
        Path file = folder().resolve(name + EXTENSION);
        if (!Files.exists(file)) {
            throw new GuideException("there is no machine '" + name + "'");
        }
        MachineFile out = new MachineFile(name);
        CompoundTag tag;
        try (InputStream in = Files.newInputStream(file)) {
            tag = NbtIo.readCompressed(in, NbtAccounter.create(8L << 20));
        } catch (IOException e) {
            throw new GuideException("the machine '" + name + "' can't be read: " + e.getMessage());
        }
        List<BlockState> palette = new ArrayList<>();
        for (Tag t : tag.getList("palette", Tag.TAG_COMPOUND)) {
            CompoundTag state = (CompoundTag) t;
            ResourceLocation id = ResourceLocation.tryParse(state.getString("Name"));
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
                out.unknown.add(state.getString("Name"));
            }
            palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), state));
        }
        for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            ListTag at = b.getList("pos", Tag.TAG_INT);
            out.blocks.add(new Placed(new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2)),
                palette.get(b.getInt("state")), b.contains("nbt") ? b.getCompound("nbt") : null));
        }
        return out;
    }

    /** What a circuit board of a machine was made of, or null if this block is none. */
    @Nullable
    public static BoardDesign board(Placed p) {
        String text = p.data() == null ? "" : p.data().getCompound("Card").getCompound("components")
            .getString(String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(VoltaicDataComponents.BOARD_DESIGN.get())));
        return text.isEmpty() ? null : BoardDesign.decode(text);
    }
}
