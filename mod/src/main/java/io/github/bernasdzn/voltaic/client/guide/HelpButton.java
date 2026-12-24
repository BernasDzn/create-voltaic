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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Opens the guide on the page about the screen it is on. */
final class HelpButton extends AbstractButton {
    private final String page;

    HelpButton(int x, int y, String page) {
        super(x, y, 16, 16, Component.literal("?"));
        this.page = page;
        setTooltip(Tooltip.create(Component.translatable("voltaic.guide.help", GuideClient.KEY.getTranslatedKeyMessage())));
    }

    @Override
    public void onPress() {
        GuideClient.open(page, null);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.blitSprite(Voltaic.asResource("guide/" + (isHoveredOrFocused() ? "button_hot" : "button")), getX(), getY(),
            width, height);
        g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 6, getY() + 4, Look.BRASS, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
