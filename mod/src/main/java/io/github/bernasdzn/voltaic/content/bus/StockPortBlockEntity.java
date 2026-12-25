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

package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.stockTicker.PackageOrder;
import com.simibubi.create.content.logistics.stockTicker.StockCheckingBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.StockPort;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The clerk behind the port's counter: knows the stock of the network it is tuned to, and sends packages from it. */
public class StockPortBlockEntity extends StockCheckingBlockEntity implements IHaveGoggleInformation, StockPort.Clerk {
    private static final Map<Item, String> NAMES = new ConcurrentHashMap<>();

    private final PortSocket<StockPort> socket = new PortSocket<>(this, StockPort.class);
    private StockPort served;
    /** How many kinds of things there are in stock, and the last order. Synced. */
    private int kinds;
    private String last = "";
    private boolean news;

    public StockPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What a program calls an item: the last part of its name in the game's files, "IRON INGOT" for minecraft:iron_ingot. */
    public static String name(Item item) {
        return NAMES.computeIfAbsent(item, i -> spoken(BuiltInRegistries.ITEM.getKey(i).getPath()));
    }

    private static String spoken(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9:]+", " ").strip();
    }

    /** Whether {@code called}, as {@link #spoken}, is this item: its name, with or without the mod's in front ("CREATE:BRASS SHEET"). */
    private static boolean is(Item item, String called) {
        if (called.indexOf(':') < 0) {
            return called.equals(name(item));
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return called.equals(spoken(id.getNamespace()) + ":" + name(item));
    }

    // ---- behind the counter ----------------------------------------------------------------

    /** The stock of what is called this, the largest pile first. */
    private List<BigItemStack> piles(String called) {
        String as = spoken(called);
        InventorySummary there = getAccurateSummary();
        List<BigItemStack> piles = new ArrayList<>();
        there.getItemMap().forEach((item, stacks) -> {
            if (is(item, as)) {
                piles.addAll(stacks);
            }
        });
        piles.sort(Comparator.comparingInt((BigItemStack s) -> s.count).reversed());
        return piles;
    }

    @Override
    public int count(String thing) {
        long sum = 0;
        for (BigItemStack s : piles(thing)) {
            sum += s.count;
        }
        return (int) Math.min(Short.MAX_VALUE, sum);
    }

    @Override
    public int order(String thing, int many, String address) {
        List<BigItemStack> order = new ArrayList<>();
        int left = many;
        for (BigItemStack s : piles(thing)) {
            if (left > 0) {
                int take = Math.min(left, s.count);
                order.add(new BigItemStack(s.stack.copyWithCount(1), take));
                left -= take;
            }
        }
        int sent = order.isEmpty() || !broadcastPackageRequest(RequestType.REDSTONE, new PackageOrder(order), null, address) ? 0 : many - left;
        last = sent + " " + spoken(thing) + " > " + address;
        news = true;
        return sent;
    }

    @Override
    public String name(int n) {
        List<BigItemStack> all = getAccurateSummary().getStacksByCount();
        return n < 1 || n > all.size() ? "" : name(all.get(n - 1).stack.getItem());
    }

    // ---- the port ---------------------------------------------------------------------------

    @Override
    public void initialize() {
        super.initialize();
        socket.initialize();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        serve(null);
    }

    private void serve(StockPort port) {
        if (served != port) {
            if (served != null) {
                served.staff(null);
            }
            served = port;
            if (port != null) {
                port.staff(this);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            return;
        }
        serve(socket.port());
        if (level.getGameTime() % 20 == 0) {
            int now = getRecentSummary().getItemMap().size();
            news |= now != kinds;
            kinds = now;
        }
        socket.tick(news);
        if (level.getGameTime() % 10 == 0) {
            news = false;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Kinds", kinds);
            tag.putString("Last", last);
            socket.write(tag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            kinds = tag.getInt("Kinds");
            last = tag.getString("Last");
            socket.read(tag);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        socket.addToTooltip(tooltip);
        PortSocket.line(tooltip, kinds == 0 ? Component.translatable("voltaic.goggles.stock_port.empty").withStyle(ChatFormatting.GRAY)
            : Component.translatable("voltaic.goggles.stock_port.kinds", kinds).withStyle(ChatFormatting.AQUA));
        if (!last.isEmpty()) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.stock_port.last", last).withStyle(ChatFormatting.GRAY));
        }
        return true;
    }
}
