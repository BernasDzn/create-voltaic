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

import io.github.bernasdzn.voltaic.VoltaicSounds;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Held in a hand it clicks for what flies through its tube, and shows how much that is and how much its holder has had. */
public class GeigerCounterItem extends Item {
    /** Clicks a second for a rate of 1 mSv/h; the tube is dead for a while after each. */
    private static final double CLICKS = 6, DEAD = 0.05;
    /** There is always a little. */
    private static final double BACKGROUND = 1.2e-7;

    private static final Map<Player, Double> RADON = new WeakHashMap<>();

    public GeigerCounterItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!(holder instanceof ServerPlayer p) || !selected && p.getOffhandItem() != stack) {
            return;
        }
        if (level.getGameTime() % 20 == 0 || !RADON.containsKey(p)) {
            RADON.put(p, Radiation.radon(level, p.blockPosition()));
        }
        double rate = Radiation.rate(p) + RADON.get(p) + BACKGROUND;
        double hertz = CLICKS * rate * 1000 + 0.3;
        hertz /= 1 + hertz * DEAD;
        // as chance has it, never evenly
        if (level.random.nextDouble() < 1 - Math.exp(-hertz / 20)) {
            level.playSound(null, p.getX(), p.getEyeY() - 0.4, p.getZ(), VoltaicSounds.GEIGER_CLICK.get(), SoundSource.PLAYERS, 0.35f, 0.95f + 0.1f * level.random.nextFloat());
        }
        if (level.getGameTime() % 10 == 0) {
            double dose = Radiation.dose(p);
            ChatFormatting colour = rate < 1e-4 ? ChatFormatting.GREEN : rate < 0.05 ? ChatFormatting.YELLOW : ChatFormatting.RED;
            Component text = Component.literal(Radiation.text(rate)).withStyle(colour);
            if (dose > 1e-3) {
                text = text.copy().append(Component.translatable("voltaic.geiger.dose",
                    dose < 1 ? String.format(Locale.ROOT, "%.0f mSv", dose * 1000) : String.format(Locale.ROOT, "%.1f Sv", dose))
                    .withStyle(dose < 0.5 ? ChatFormatting.GRAY : ChatFormatting.RED));
            }
            p.displayClientMessage(text, true);
        }
    }
}
