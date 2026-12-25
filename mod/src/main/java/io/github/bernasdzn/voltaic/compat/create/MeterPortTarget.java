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

package io.github.bernasdzn.voltaic.compat.create;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import io.github.bernasdzn.voltaic.content.bus.MeterPortBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.BusPort;
import io.github.bernasdzn.voltaic.solver.board.MeterPort;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A computer's Meter Port as what a Display Link writes on: thirty-two lines, METER(1) the first. */
public class MeterPortTarget extends DisplayTarget {
    @Override
    public void acceptText(int line, List<MutableComponent> text, DisplayLinkContext context) {
        if (!(context.getTargetBlockEntity() instanceof MeterPortBlockEntity port)) {
            return;
        }
        for (int i = 0; i < text.size() && line + i < MeterPort.LINES; i++) {
            if (i > 0 && isReserved(line + i, port, context)) {
                break;
            }
            reserve(line + i, port, context);
            port.show(line + i, text.get(i).getString());
        }
    }

    @Override
    public DisplayTargetStats provideStats(DisplayLinkContext context) {
        return new DisplayTargetStats(MeterPort.LINES, BusPort.LETTERS, this);
    }

    @Override
    public Component getLineOptionText(int line) {
        return Component.translatable("voltaic.display_target.meter", line + 1);
    }
}
