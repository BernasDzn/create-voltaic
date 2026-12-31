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
package io.github.bernasdzn.voltaic.content.arcfurnace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What the arc furnace does with an item:
 * <ul>
 *   <li><b>Recycling.</b> Iron and gold tools, armour and hardware melt back into
 *   their metal. A blast furnace returns one nugget; the arc furnace returns
 *   what the item was made of, less the wear: a worn pickaxe gives back less.</li>
 *   <li><b>Bulk smelting.</b> Anything with a blasting recipe (raw and crushed ores,
 *   ore blocks) is smelted at about two items a second, with no fuel.</li>
 *   <li><b>Silicon.</b> Sand with coal in it gives up its oxygen to the coal, which no other furnace is hot enough for.</li>
 * </ul>
 */
public final class ArcFurnaceRecipes {
    /** Energy per ingot recycled and per item smelted, in joules. */
    public static final double JOULES_PER_INGOT = 10_000;
    public static final double JOULES_PER_SMELT = 15_000;
    /** Sand holds on to its oxygen far harder than any ore: only an arc is hot enough to part them. */
    public static final double JOULES_PER_SILICON = 30_000;

    /** A recycling entry: the metal and how many ingots' worth the item holds. */
    private record Scrap(Item ingot, Item nugget, double ingots) {}

    private static final Map<Item, Scrap> SCRAP = new HashMap<>();

    static {
        iron(Items.IRON_HELMET, 5);
        iron(Items.IRON_CHESTPLATE, 8);
        iron(Items.IRON_LEGGINGS, 7);
        iron(Items.IRON_BOOTS, 4);
        iron(Items.IRON_SWORD, 2);
        iron(Items.IRON_PICKAXE, 3);
        iron(Items.IRON_AXE, 3);
        iron(Items.IRON_SHOVEL, 1);
        iron(Items.IRON_HOE, 2);
        iron(Items.SHEARS, 2);
        iron(Items.FLINT_AND_STEEL, 1);
        iron(Items.BUCKET, 3);
        iron(Items.IRON_HORSE_ARMOR, 7);
        iron(Items.CHAINMAIL_HELMET, 2.5);
        iron(Items.CHAINMAIL_CHESTPLATE, 4);
        iron(Items.CHAINMAIL_LEGGINGS, 3.5);
        iron(Items.CHAINMAIL_BOOTS, 2);
        iron(Items.MINECART, 5);
        iron(Items.CAULDRON, 7);
        iron(Items.HOPPER, 5);
        iron(Items.IRON_DOOR, 2);
        iron(Items.IRON_TRAPDOOR, 4);
        iron(Items.IRON_BARS, 3.0 / 8);
        iron(Items.RAIL, 6.0 / 16);
        iron(Items.ANVIL, 31);
        iron(Items.CHIPPED_ANVIL, 21);
        iron(Items.DAMAGED_ANVIL, 10);
        iron(Items.SHIELD, 1);
        gold(Items.GOLDEN_HELMET, 5);
        gold(Items.GOLDEN_CHESTPLATE, 8);
        gold(Items.GOLDEN_LEGGINGS, 7);
        gold(Items.GOLDEN_BOOTS, 4);
        gold(Items.GOLDEN_SWORD, 2);
        gold(Items.GOLDEN_PICKAXE, 3);
        gold(Items.GOLDEN_AXE, 3);
        gold(Items.GOLDEN_SHOVEL, 1);
        gold(Items.GOLDEN_HOE, 2);
        gold(Items.GOLDEN_HORSE_ARMOR, 7);
        gold(Items.CLOCK, 4);
        gold(Items.POWERED_RAIL, 6.0 / 6);
    }

    private static void iron(Item item, double ingots) {
        SCRAP.put(item, new Scrap(Items.IRON_INGOT, Items.IRON_NUGGET, ingots));
    }

    private static void gold(Item item, double ingots) {
        SCRAP.put(item, new Scrap(Items.GOLD_INGOT, Items.GOLD_NUGGET, ingots));
    }

    private ArcFurnaceRecipes() {}

    /** One furnace operation: what it consumes and what it makes. */
    public record Melt(List<ItemStack> outputs, double joules) {}

    /** What melting one of {@code stack} gives, or null if the furnace can't take it. */
    @Nullable
    public static Melt find(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Scrap scrap = SCRAP.get(stack.getItem());
        if (scrap != null) {
            double wear = stack.isDamageableItem() && stack.getMaxDamage() > 0
                ? 1 - (double) stack.getDamageValue() / stack.getMaxDamage() : 1;
            int nuggets = Math.max(1, (int) Math.floor(scrap.ingots() * 9 * wear));
            List<ItemStack> out = new ArrayList<>();
            if (nuggets >= 9) {
                out.add(new ItemStack(scrap.ingot(), nuggets / 9));
            }
            if (nuggets % 9 > 0) {
                out.add(new ItemStack(scrap.nugget(), nuggets % 9));
            }
            return new Melt(out, JOULES_PER_INGOT * Math.max(1, scrap.ingots() * wear));
        }
        if (stack.is(io.github.bernasdzn.voltaic.VoltaicItems.SILICA_CHARGE.get())) {
            return new Melt(List.of(new ItemStack(io.github.bernasdzn.voltaic.VoltaicItems.RAW_SILICON.get())), JOULES_PER_SILICON);
        }
        Optional<RecipeHolder<BlastingRecipe>> blasting = level.getRecipeManager()
            .getRecipeFor(RecipeType.BLASTING, new SingleRecipeInput(stack), level);
        if (blasting.isPresent()) {
            ItemStack result = blasting.get().value().getResultItem(level.registryAccess()).copy();
            if (!result.isEmpty()) {
                return new Melt(List.of(result), JOULES_PER_SMELT);
            }
        }
        return null;
    }
}
