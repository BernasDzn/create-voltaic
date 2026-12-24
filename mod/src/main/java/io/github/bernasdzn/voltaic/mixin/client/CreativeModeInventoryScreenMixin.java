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
package io.github.bernasdzn.voltaic.mixin.client;

import io.github.bernasdzn.voltaic.CreativeSection;
import io.github.bernasdzn.voltaic.VoltaicCreativeTabs;
import io.github.bernasdzn.voltaic.client.creative.SectionBanners;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lays the mod's creative tab out in sections, each under a banner. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin
    extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {

    @Shadow private static CreativeModeTab selectedTab;

    /** The tab as laid out, or null while another tab is open. */
    @Unique private CreativeSection.Layout voltaic$sections;

    private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory,
                                             Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "selectTab", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;scrollTo(F)V"))
    private void voltaic$openSections(CreativeModeTab tab, CallbackInfo ci) {
        voltaic$layOut();
    }

    // before the scroll position is worked out, which goes by the number of rows
    @Inject(method = "refreshCurrentTabContents", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;getScrollForRowIndex(I)F"))
    private void voltaic$refreshSections(CallbackInfo ci) {
        voltaic$layOut();
    }

    @Unique
    private void voltaic$layOut() {
        voltaic$sections = null;
        if (selectedTab == VoltaicCreativeTabs.MAIN.get()) {
            voltaic$sections = CreativeSection.Layout.of(menu.items);
            menu.items.clear();
            menu.items.addAll(voltaic$sections.slots());
        }
    }

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void voltaic$drawBanners(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (voltaic$sections != null) {
            SectionBanners.draw(graphics, font, menu, voltaic$sections);
        }
    }
}
