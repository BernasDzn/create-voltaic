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
package io.github.bernasdzn.voltaic.client.television;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.television.BeamTrace;
import io.github.bernasdzn.voltaic.content.television.SetBlockEntity;
import io.github.bernasdzn.voltaic.network.TelevisionPicturePayload;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/** The picture tubes in view, by where they stand. Render thread only. */
@EventBusSubscriber(modid = Voltaic.MOD_ID, value = Dist.CLIENT)
public final class Tubes {
    /** After this long without a beam nothing is left on the glass, ticks. */
    private static final int DARK = 25;
    private static final Map<BlockPos, Tube> ALL = new HashMap<>();
    private static final Map<SetBlockEntity, Tube> OWN = new IdentityHashMap<>();

    private Tubes() {}

    public static void receive(TelevisionPicturePayload news) {
        ALL.computeIfAbsent(news.pos(), p -> new Tube()).draw(BeamTrace.unpack(news.trace()));
    }

    /** What is on the glass of the tube at {@code pos}; null if it is dark. */
    @Nullable
    public static Tube at(BlockPos pos) {
        return ALL.get(pos);
    }

    /** The tube of a set in the world, or of one on a page of the guide. */
    @Nullable
    static Tube of(SetBlockEntity set) {
        byte[] trace = set.takeTrace();
        if (trace != null) {
            OWN.computeIfAbsent(set, s -> new Tube()).draw(BeamTrace.unpack(trace));
        }
        Tube own = OWN.get(set);
        return own != null ? own : at(set.getBlockPos());
    }

    private static boolean gone(Tube t) {
        if (t.idle() > DARK) {
            t.close();
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        ALL.values().removeIf(Tubes::gone);
        OWN.values().removeIf(Tubes::gone);
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ALL.values().forEach(Tube::close);
        ALL.clear();
    }
}
