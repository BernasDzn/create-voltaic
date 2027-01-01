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

import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrolysisRecipe;
import io.github.bernasdzn.voltaic.guide.Numbers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** The recipes the player's world has, by what they make and what they use. */
final class Recipes {
    /** A slot of a recipe as drawn: what may lie in it, with a note under the item's own tooltip. */
    record Slot(List<ItemStack> any, List<Component> notes, String amount) {
        static Slot of(Ingredient i) {
            return new Slot(Arrays.asList(i.getItems()), List.of(), "");
        }

        static final Slot EMPTY = new Slot(List.of(), List.of(), "");
    }

    /** A recipe as drawn: {@code across} slots to a row, the machine, and what comes out. */
    record Shown(int across, List<Slot> in, ItemStack machine, Component how, List<Component> needs, List<Slot> out) {}

    private static Map<Item, List<Recipe<?>>> making;
    private static Map<Item, Set<Item>> using;

    private Recipes() {}

    /** Forgets what it knew, for a world or data pack with other recipes. */
    static void forget() {
        making = null;
        using = null;
    }

    private static void index() {
        if (making != null) {
            return;
        }
        making = new HashMap<>();
        using = new HashMap<>();
        Minecraft mc = Minecraft.getInstance();
        List<RecipeHolder<?>> all = new ArrayList<>(mc.level.getRecipeManager().getRecipes());
        all.sort(Comparator.comparing(h -> h.id().toString()));
        for (RecipeHolder<?> h : all) {
            Recipe<?> r = h.value();
            List<ItemStack> out = new ArrayList<>();
            if (r instanceof ProcessingRecipe<?, ?> p) {
                p.getRollableResults().forEach(o -> out.add(o.getStack()));
                p.getFluidResults().forEach(f -> out.add(new ItemStack(f.getFluid().getBucket())));
            } else {
                out.add(r.getResultItem(mc.level.registryAccess()));
            }
            out.removeIf(ItemStack::isEmpty);
            if (out.isEmpty()) {
                continue;
            }
            for (ItemStack s : out) {
                List<Recipe<?>> known = making.computeIfAbsent(s.getItem(), i -> new ArrayList<>());
                if (!known.contains(r)) {
                    known.add(r);
                }
            }
            if (out.stream().noneMatch(s -> ours(s.getItem()))) {
                continue;
            }
            Set<Item> used = new LinkedHashSet<>();
            ingredients(r).forEach(i -> Arrays.stream(i.getItems()).forEach(s -> used.add(s.getItem())));
            if (r instanceof ProcessingRecipe<?, ?> p) {
                p.getFluidIngredients().forEach(f ->
                    Arrays.stream(f.getFluids()).forEach(s -> used.add(s.getFluid().getBucket())));
            }
            for (Item i : used) {
                for (ItemStack s : out) {
                    if (ours(s.getItem())) {
                        using.computeIfAbsent(i, k -> new LinkedHashSet<>()).add(s.getItem());
                    }
                }
            }
        }
    }

    /** What a recipe takes. Create's assembly in steps lists nothing itself: its steps do, each after the piece in the making. */
    private static List<Ingredient> ingredients(Recipe<?> r) {
        if (!(r instanceof SequencedAssemblyRecipe s)) {
            return r.getIngredients();
        }
        List<Ingredient> out = new ArrayList<>();
        out.add(s.getIngredient());
        s.getSequence().forEach(step -> step.getRecipe().getIngredients().stream().skip(1).forEach(i -> {
            for (int n = 0; n < s.getLoops(); n++) {
                out.add(i);
            }
        }));
        return out;
    }

    private static boolean ours(Item i) {
        return BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(Voltaic.MOD_ID);
    }

    /** Every way to make {@code item}, at most {@code most}. */
    static List<Shown> making(Item item, int most) {
        index();
        return making.getOrDefault(item, List.of()).stream().limit(most).map(Recipes::show).toList();
    }

    /** The mod's items that {@code item} goes into. */
    static Set<Item> uses(Item item) {
        index();
        return using.getOrDefault(item, Set.of());
    }

    private static Shown show(Recipe<?> r) {
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(r.getType());
        String kind = type == null ? "" : type.getPath();
        List<Slot> in = new ArrayList<>();
        List<Slot> out = new ArrayList<>();
        List<Component> needs = new ArrayList<>();
        int across = 3;
        if (r instanceof ShapedRecipe s) {
            across = s.getWidth();
        }
        for (Ingredient i : ingredients(r)) {
            in.add(i.isEmpty() ? Slot.EMPTY : Slot.of(i));
        }
        if (r instanceof ProcessingRecipe<?, ?> p) {
            in = merged(in);
            for (SizedFluidIngredient f : p.getFluidIngredients()) {
                in.add(fluid(Arrays.asList(f.getFluids())));
            }
            for (ProcessingOutput o : p.getRollableResults()) {
                out.add(new Slot(List.of(o.getStack()), o.getChance() >= 1 ? List.of()
                    : List.of(Component.translatable("voltaic.guide.chance", Math.round(100 * o.getChance()))),
                    o.getChance() >= 1 ? "" : Math.round(100 * o.getChance()) + "%"));
            }
            p.getFluidResults().forEach(f -> out.add(fluid(List.of(f))));
            if (p.getRequiredHeat() != HeatCondition.NONE) {
                needs.add(Component.translatable("create." + p.getRequiredHeat().getTranslationKey())
                    .withStyle(s -> s.withColor(p.getRequiredHeat().getColor())));
            }
            if (p instanceof ElectrolysisRecipe e) {
                needs.add(Component.translatable("voltaic.guide.charge", Numbers.of(e.charge(), "C")));
                if (e.field() > 0) {
                    needs.add(Component.translatable("voltaic.guide.field", Numbers.of(e.field(), "T")));
                }
            }
        } else {
            if (r instanceof SequencedAssemblyRecipe s) {
                in = merged(in);
                s.getSequence().forEach(step -> needs.add(step.getAsAssemblyRecipe().getDescriptionForAssembly().copy()));
                if (s.getLoops() > 1) {
                    needs.add(Component.translatable("voltaic.guide.rounds", s.getLoops()));
                }
            }
            out.add(new Slot(List.of(r.getResultItem(Minecraft.getInstance().level.registryAccess())), List.of(), ""));
        }
        ItemStack machine = switch (kind) {
            case "mixing" -> item("create:mechanical_mixer");
            case "compacting", "pressing" -> item("create:mechanical_press");
            case "crushing" -> item("create:crushing_wheel");
            case "milling" -> item("create:millstone");
            case "cutting" -> item("create:mechanical_saw");
            case "deploying", "sequenced_assembly" -> item("create:deployer");
            case "filling" -> item("create:spout");
            case "emptying" -> item("create:item_drain");
            case "splashing", "haunting" -> item("create:encased_fan");
            case "electrolysis" -> item("voltaic:electrodes");
            case "magnetic_separation" -> item("voltaic:electromagnet");
            default -> r.getToastSymbol();
        };
        String name = switch (kind) {
            case "compacting" -> "create.recipe.packing";
            case "filling" -> "create.recipe.spout_filling";
            case "emptying" -> "create.recipe.draining";
            case "cutting" -> "create.recipe.sawing";
            case "electrolysis", "magnetic_separation" -> "voltaic.guide.recipe." + kind;
            default -> "create.recipe." + kind;
        };
        Component how = kind.equals("crafting") ? Component.translatable(r instanceof ShapedRecipe
            ? "voltaic.guide.recipe.shaped" : "voltaic.guide.recipe.shapeless")
            : I18n.exists(name) ? Component.translatable(name) : machine.getHoverName();
        return new Shown(across, in, machine, how, needs, out);
    }

    /** Create writes "three of these" as three ingredients; one slot with a count reads better. */
    private static List<Slot> merged(List<Slot> in) {
        List<Slot> out = new ArrayList<>();
        List<Integer> count = new ArrayList<>();
        for (Slot s : in) {
            int at = -1;
            for (int i = 0; i < out.size() && at < 0; i++) {
                at = same(out.get(i), s) ? i : -1;
            }
            if (at < 0) {
                out.add(s);
                count.add(1);
            } else {
                count.set(at, count.get(at) + 1);
            }
        }
        for (int i = 0; i < out.size(); i++) {
            int n = count.get(i);
            Slot s = out.get(i);
            out.set(i, new Slot(s.any.stream().map(k -> k.copyWithCount(n)).toList(), s.notes, ""));
        }
        return new ArrayList<>(out);
    }

    private static boolean same(Slot a, Slot b) {
        if (a.any.size() != b.any.size()) {
            return false;
        }
        for (int i = 0; i < a.any.size(); i++) {
            if (!ItemStack.isSameItemSameComponents(a.any.get(i), b.any.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static Slot fluid(List<FluidStack> any) {
        FluidStack first = any.isEmpty() ? FluidStack.EMPTY : any.get(0);
        return new Slot(any.stream().map(f -> new ItemStack(f.getFluid().getBucket()))
            .filter(s -> !s.isEmpty()).toList(),
            List.of(first.getHoverName().copy().append(" " + first.getAmount() + " mB")),
            first.getAmount() >= 1000 && first.getAmount() % 1000 == 0 ? first.getAmount() / 1000 + " B"
                : first.getAmount() + "");
    }

    private static ItemStack item(String id) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return new ItemStack(i == Items.AIR ? Items.CRAFTING_TABLE : i);
    }
}
