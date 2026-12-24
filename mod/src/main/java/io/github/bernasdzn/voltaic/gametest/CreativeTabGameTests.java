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
package io.github.bernasdzn.voltaic.gametest;

import io.github.bernasdzn.voltaic.CreativeSection;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicCreativeTabs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreativeTabGameTests {
    private CreativeTabGameTests() {}

    /** Every item of the tab stands in exactly one section, in its order, and each section fills whole rows. */
    @GameTest(template = "bench")
    public static void creativeTabSections(GameTestHelper h) {
        if (RadioGameTests.skip(h, "creativeTabSections")) {
            return;
        }
        CreativeModeTab tab = VoltaicCreativeTabs.MAIN.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(), true,
            h.getLevel().registryAccess()));
        List<ItemStack> shown = List.copyOf(tab.getDisplayItems());
        List<ItemStack> homeless = shown.stream().filter(s -> CreativeSection.of(s) == null).toList();
        h.assertTrue(homeless.isEmpty(), "in no section: " + homeless);

        List<Item> planned = new ArrayList<>();
        for (CreativeSection section : CreativeSection.values()) {
            planned.addAll(section.items());
            String title = "itemGroup.voltaic.section." + section.id();
            h.assertTrue(Language.getInstance().has(title), "no title: " + title);
        }
        Set<Item> once = new HashSet<>();
        List<Item> twice = planned.stream().filter(i -> !once.add(i)).toList();
        h.assertTrue(twice.isEmpty(), "in two sections: " + twice);
        List<Item> order = shown.stream().map(ItemStack::getItem).toList();
        Set<Item> missing = planned.stream().filter(i -> !order.contains(i)).collect(Collectors.toSet());
        h.assertTrue(missing.isEmpty(), "in a section but not in the tab: " + missing);
        h.assertTrue(order.equals(planned), "the tab is not in the order of its sections");
        h.assertTrue(tab.getSearchTabDisplayItems().stream().map(ItemStack::getItem).toList().equals(planned),
            "the search tab is not in the order of the sections");

        CreativeSection.Layout layout = CreativeSection.Layout.of(shown);
        h.assertTrue(layout.banners().size() == CreativeSection.values().length, layout.banners().size() + " banners");
        h.assertTrue(layout.slots().stream().filter(s -> !s.isEmpty()).toList().equals(shown),
            "laying the sections out lost an item");
        CreativeSection under = null;
        for (int i = 0; i < layout.slots().size(); i++) {
            ItemStack stack = layout.slots().get(i);
            CreativeSection banner = layout.banners().get(stack);
            if (banner != null) {
                h.assertTrue(i % CreativeSection.ROW == 0, banner + "'s banner starts in the middle of a row");
                under = banner;
            } else if (!stack.isEmpty()) {
                h.assertTrue(CreativeSection.of(stack) == under, stack + " stands under " + under);
            }
        }
        h.succeed();
    }
}
