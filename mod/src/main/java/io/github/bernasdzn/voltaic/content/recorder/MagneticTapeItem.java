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
package io.github.bernasdzn.voltaic.content.recorder;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A reel of magnetic tape for a tape recorder. Name it on an anvil to know which is which. */
public class MagneticTapeItem extends Item {
    public MagneticTapeItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        TapeRecording recording = stack.get(VoltaicDataComponents.TAPE_RECORDING.get());
        String reel = TapeRecording.clock(MagneticTape.LENGTH);
        tooltip.add((recording == null ? Component.translatable("item.voltaic.magnetic_tape.blank", reel)
            : Component.translatable("item.voltaic.magnetic_tape.recorded", TapeRecording.clock(recording.used()), reel))
            .withStyle(ChatFormatting.GRAY));
    }
}
