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
package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.Buses;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.LedScreenPayload;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import java.util.BitSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** One block of a screen. The one at the top left has what the whole of it shows, for the players. */
public class LedScreenBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** The brightness of a lit screen in its news; of what players see, a step is less than they could tell. */
    private static final int FULL = 200, STEP = 3;

    /** Blocks across and down while this one stands for a screen on a bus, else 0. */
    private int across, down;
    /** The {@link LedScreen#PLACE} bytes of every place, row by row. */
    private byte[] picture = new byte[0];
    private int brightness;
    /** Server: the screen of the bus that is shown. */
    @Nullable
    private LedScreen shown;
    /** Client: the places that changed since the picture was last drawn, and what draws it. */
    private final BitSet undrawn = new BitSet();
    @Nullable
    private AutoCloseable drawing;

    public LedScreenBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public int across() {
        return across;
    }

    public int down() {
        return down;
    }

    public int columns() {
        return across * LedScreen.CHARACTERS;
    }

    public int rows() {
        return down * LedScreen.CHARACTERS;
    }

    public byte[] picture() {
        return picture;
    }

    /** How bright it is, 1 as it is made to be. */
    public float brightness() {
        return Math.min(1.1f, (float) brightness / FULL);
    }

    // ---- what the bus's screen shows ---------------------------------------------------------

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel && screen() == null) {
            LedScreenBlock.changed(level, worldPosition); // (a bus put together while this wasn't loaded has no screen here)
        }
    }

    /** Server: the screen this block stands for, or null. */
    @Nullable
    public LedScreen screen() {
        return level instanceof ServerLevel server && LevelGrid.get(server).buses().fitting(worldPosition) instanceof LedScreen s ? s : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        LedScreen now = screen();
        if (now != shown) {
            shown = now;
            across = now == null ? 0 : now.columns() / LedScreen.CHARACTERS;
            down = now == null ? 0 : now.rows() / LedScreen.CHARACTERS;
            picture = new byte[columns() * rows() * LedScreen.PLACE];
            for (int row = 0; row < rows(); row++) {
                System.arraycopy(now.picture(), row * LedScreen.ROW * LedScreen.PLACE, picture, row * columns() * LedScreen.PLACE,
                    columns() * LedScreen.PLACE);
            }
            brightness = now == null ? 0 : brightness(now);
            if (now != null) {
                now.takeChanged();
            }
            sendData();
            return;
        }
        if (now == null) {
            return;
        }
        BitSet changed = now.takeChanged();
        int light = brightness(now);
        if (changed.isEmpty() && Math.abs(light - brightness) < STEP && (light == 0) == (brightness == 0)) {
            return;
        }
        brightness = light;
        int[] places = new int[changed.cardinality()];
        byte[] bytes = new byte[places.length * LedScreen.PLACE];
        int n = 0;
        for (int at = changed.nextSetBit(0); at >= 0; at = changed.nextSetBit(at + 1)) {
            places[n] = at / LedScreen.ROW * columns() + at % LedScreen.ROW;
            System.arraycopy(now.picture(), at * LedScreen.PLACE, bytes, n++ * LedScreen.PLACE, LedScreen.PLACE);
        }
        take(places, bytes);
        PacketDistributor.sendToPlayersTrackingChunk(server, new ChunkPos(worldPosition), new LedScreenPayload(worldPosition, brightness, places, bytes));
    }

    private static int brightness(LedScreen s) {
        return Math.min(255, Math.round(s.brightness() * FULL));
    }

    private void take(int[] places, byte[] bytes) {
        for (int i = 0; i < places.length; i++) {
            if (places[i] >= 0 && (places[i] + 1) * LedScreen.PLACE <= picture.length) {
                System.arraycopy(bytes, i * LedScreen.PLACE, picture, places[i] * LedScreen.PLACE, LedScreen.PLACE);
                undrawn.set(places[i]);
            }
        }
    }

    // ---- client -----------------------------------------------------------------------------

    public void receive(LedScreenPayload news) {
        brightness = news.brightness();
        take(news.places(), news.bytes());
    }

    /** The places that changed since the last call. */
    public BitSet takeUndrawn() {
        BitSet b = (BitSet) undrawn.clone();
        undrawn.clear();
        return b;
    }

    /** What the client draws it with, to be closed with the block. */
    @Nullable
    public AutoCloseable drawing() {
        return drawing;
    }

    public void drawing(@Nullable AutoCloseable d) {
        if (drawing != null && drawing != d) {
            try {
                drawing.close();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        drawing = d;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        drawing(null);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket && across > 0) {
            tag.putInt("Across", across);
            tag.putInt("Down", down);
            tag.putByteArray("Picture", picture.clone());
            tag.putInt("Brightness", brightness);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            across = tag.getInt("Across");
            down = tag.getInt("Down");
            picture = java.util.Arrays.copyOf(tag.getByteArray("Picture"), columns() * rows() * LedScreen.PLACE);
            brightness = tag.getInt("Brightness");
            undrawn.set(0, columns() * rows());
        }
    }

    // ---- goggles ------------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        LedScreenBlock.Whole whole = LedScreenBlock.whole(level, worldPosition, getBlockState());
        MutableComponent line;
        if (whole == null) {
            line = Component.translatable("voltaic.goggles.screen_shape", LedScreen.MOST_ACROSS, LedScreen.MOST_DOWN).withStyle(ChatFormatting.GOLD);
        } else if (level.getBlockEntity(whole.home()) instanceof LedScreenBlockEntity home && home.across > 0) {
            line = Component.translatable("voltaic.goggles.screen_size", home.columns(), home.rows()).withStyle(ChatFormatting.AQUA);
        } else {
            line = Component.translatable("voltaic.goggles.no_bus").withStyle(ChatFormatting.GOLD);
        }
        tooltip.add(Component.literal("     ").append(line));
        return true;
    }
}
