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
package io.github.bernasdzn.voltaic.content.nuclear;

import com.mojang.serialization.Codec;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What is in a fuel assembly that has been in a reactor, and the game time it was taken out: its ash goes on fading while it lies
 * in a chest.
 */
public record Fuelled(List<Double> state, long since) {
    public static final Codec<Fuelled> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
        Codec.DOUBLE.listOf().fieldOf("state").forGetter(Fuelled::state),
        Codec.LONG.fieldOf("since").forGetter(Fuelled::since)).apply(i, Fuelled::new));
    public static final StreamCodec<ByteBuf, Fuelled> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()), Fuelled::state, ByteBufCodecs.VAR_LONG, Fuelled::since, Fuelled::new);

    /** The assembly that an item is, as it is now. */
    public static Fuel of(ItemStack stack, Level level) {
        Fuelled f = stack.get(VoltaicDataComponents.FUELLED.get());
        if (f == null) {
            return Fuel.fresh();
        }
        double[] d = new double[f.state.size()];
        for (int i = 0; i < d.length; i++) {
            d[i] = f.state.get(i);
        }
        Fuel fuel = Fuel.load(d);
        fuel.lie(Math.max(0, level.getGameTime() - f.since) / 20.0);
        return fuel;
    }

    /** An assembly as an item. One that was never used is like any other. */
    public static ItemStack stack(Fuel fuel, Level level) {
        ItemStack stack = VoltaicItems.FUEL_ASSEMBLY.asStack();
        if (fuel.burnup() > 1e-6 || fuel.glow() > 1 || fuel.broken() > 0) {
            List<Double> state = new ArrayList<>();
            for (double x : fuel.save()) {
                state.add(x);
            }
            stack.set(VoltaicDataComponents.FUELLED.get(), new Fuelled(state, level.getGameTime()));
        }
        return stack;
    }
}
