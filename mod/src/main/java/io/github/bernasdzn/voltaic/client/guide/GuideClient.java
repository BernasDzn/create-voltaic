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

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Either;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.board.DraftingTableScreen;
import io.github.bernasdzn.voltaic.client.board.LayoutsScreen;
import io.github.bernasdzn.voltaic.client.board.RomEditorScreen;
import io.github.bernasdzn.voltaic.client.creative.CreativeSourceScreen;
import io.github.bernasdzn.voltaic.client.scope.OscilloscopeScreen;
import io.github.bernasdzn.voltaic.client.telegraph.TapeScreen;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.guide.Curve;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.createmod.ponder.foundation.ui.AbstractPonderScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The guide's ways in, and what it keeps between visits. Its key opens it on whatever is in
 * hand: the item under the mouse in any screen, the screen itself, the block the player looks
 * at, the item they hold.
 */
public final class GuideClient {
    public static final KeyMapping KEY = new KeyMapping("key.voltaic.guide", InputConstants.KEY_H,
        "key.categories.voltaic");

    /** The page about each of the mod's own screens. */
    private static final Map<Class<? extends Screen>, String> SCREENS = new HashMap<>();

    private static GuideBook book;
    private static GuideState state;
    private static final Map<String, CompletableFuture<List<Curve.Line>>> CURVES = new LinkedHashMap<>();
    private static final ExecutorService LAB = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Voltaic guide curves");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** The item whose tooltip is on screen, and when it was last drawn. */
    private static ItemStack hovered = ItemStack.EMPTY;
    private static long hoveredAt;
    @Nullable
    private static GuideScreen away;

    private GuideClient() {}

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        modEventBus.addListener((RegisterClientReloadListenersEvent e) ->
            e.registerReloadListener((ResourceManagerReloadListener) resources -> forget()));
        NeoForge.EVENT_BUS.addListener(GuideClient::onTick);
        NeoForge.EVENT_BUS.addListener(GuideClient::onKey);
        NeoForge.EVENT_BUS.addListener(GuideClient::onScreen);
        NeoForge.EVENT_BUS.addListener(GuideClient::onClosing);
        NeoForge.EVENT_BUS.addListener(GuideClient::onTooltip);
        NeoForge.EVENT_BUS.addListener((RecipesUpdatedEvent e) -> Recipes.forget());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> Recipes.forget());
        SCREENS.put(DraftingTableScreen.class, "boards/drafting_table");
        SCREENS.put(LayoutsScreen.class, "boards/drafting_table");
        SCREENS.put(RomEditorScreen.class, "parts/prom");
        SCREENS.put(OscilloscopeScreen.class, "instruments/oscilloscope");
        SCREENS.put(TapeScreen.class, "radio/tape");
        SCREENS.put(CreativeSourceScreen.class, "bench/index");
    }

    private static void forget() {
        book = null;
        CURVES.clear();
    }

    static GuideBook book() {
        if (book == null) {
            Minecraft mc = Minecraft.getInstance();
            book = GuideBook.load(mc.getResourceManager(), mc.getLanguageManager().getSelected());
            book.problems().forEach((path, what) -> Voltaic.LOGGER.warn("guide {}: {}", path, what));
        }
        return book;
    }

    static GuideState state() {
        if (state == null) {
            state = GuideState.load();
        }
        return state;
    }

    /** A page's curve, measured once and kept until the resources reload. */
    static CompletableFuture<List<Curve.Line>> measured(String key, Curve curve) {
        return CURVES.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(curve::measure, LAB)
            .whenComplete((lines, e) -> {
                if (e != null) {
                    CurvePlot.failed(k, e);
                }
            }));
    }

    // ---- ways in --------------------------------------------------------------------------

    /** Opens the guide where it was last left, or at {@code page}. */
    public static void open(@Nullable String page, @Nullable BlockPos lookedAt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !(mc.screen instanceof GuideScreen)) {
            mc.setScreen(new GuideScreen(mc.screen, page, lookedAt));
        }
    }

    @Nullable
    private static GuidePage pageFor(ItemStack stack) {
        return stack.isEmpty() ? null : book().pageFor(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.screen != null || mc.player == null) {
                continue;
            }
            if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = MachineFrameBlock.resolve(mc.level, hit.getBlockPos());
                pos = pos == null ? hit.getBlockPos() : pos;
                GuidePage p = pageFor(new ItemStack(mc.level.getBlockState(pos).getBlock()));
                if (p != null && Voltaic.MOD_ID.equals(
                    BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).getNamespace())) {
                    open(p.id, pos);
                    continue;
                }
            }
            GuidePage held = pageFor(mc.player.getMainHandItem());
            held = held != null ? held : pageFor(mc.player.getOffhandItem());
            open(held == null ? null : held.id, null);
        }
    }

    /** The key in another screen: the item under the mouse, else the screen itself if it is one of the mod's. */
    private static void onKey(ScreenEvent.KeyPressed.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof GuideScreen || !KEY.matches(event.getKeyCode(), event.getScanCode())
            || screen.getFocused() instanceof EditBox box && box.canConsumeInput()) {
            return;
        }
        GuidePage p = System.currentTimeMillis() - hoveredAt < 200 ? pageFor(hovered) : null;
        String page = p == null ? SCREENS.get(screen.getClass()) : p.id;
        if (page != null) {
            open(page, null);
            event.setCanceled(true);
        }
    }

    /** A "?" in the corner of every screen of the mod's. */
    private static void onScreen(ScreenEvent.Init.Post event) {
        String page = SCREENS.get(event.getScreen().getClass());
        if (page != null) {
            event.addListener(new HelpButton(event.getScreen().width - 20, 4, page));
        }
    }

    /** The guide was left for Ponder, which closes to the game and not to where it was opened from. */
    static void away(GuideScreen from) {
        away = from;
    }

    private static void onClosing(ScreenEvent.Closing event) {
        if (away == null || !(event.getScreen() instanceof AbstractPonderScreen)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen instanceof AbstractPonderScreen) {
                return; // from one scene to the next
            }
            if (mc.screen == null && away != null && mc.level != null) {
                mc.setScreen(away);
            }
            away = null;
        });
    }

    private static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || Minecraft.getInstance().screen == null) {
            return;
        }
        hovered = stack;
        hoveredAt = System.currentTimeMillis();
        if (!(Minecraft.getInstance().screen instanceof GuideScreen) && pageFor(stack) != null
            && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Voltaic.MOD_ID) && !KEY.isUnbound()) {
            FormattedText hint = Component.translatable("voltaic.guide.hint",
                KEY.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.GRAY)).withStyle(ChatFormatting.DARK_GRAY);
            event.getTooltipElements().add(Math.min(1, event.getTooltipElements().size()), Either.left(hint));
        }
    }
}
