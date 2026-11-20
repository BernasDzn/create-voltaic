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
package io.github.bernasdzn.voltaic.content.wire;

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Insulated wire cutters. Aim at any point along a hanging wire and use them to snip that one
 * wire; its copper comes back as spools. While they are held, the wire they would cut is lit up.
 * Used on a block's terminal with no wire in the way, they cut every wire on that terminal.
 * The handles are insulated, so cutting a live wire only throws a spark.
 */
public class WireCutterItem extends Item implements ElectricalTool {
    /** How close the crosshair must pass to a wire to catch it, in blocks. */
    public static final double CATCH_RADIUS = 0.16;

    /** Above this current (A) a cut draws a visible spark. */
    private static final double SPARK_AMPS = 0.5;

    /** The wires the client knows about; set by the client so it can mark the one in the crosshair. */
    public static volatile Supplier<List<WireGeometry.Span>> clientSpans = List::of;

    public WireCutterItem(Properties properties) {
        super(properties);
    }

    /** Whether either hand holds wire cutters. */
    public static boolean holding(Player player) {
        return player.getMainHandItem().getItem() instanceof WireCutterItem
            || player.getOffhandItem().getItem() instanceof WireCutterItem;
    }

    /**
     * The wire the player's crosshair is on, if it is within reach and in front of any block
     * they're looking at.
     */
    @Nullable
    public static WireGeometry.Hit aim(Level level, Player player, List<WireGeometry.Span> spans, float partialTick) {
        if (spans.isEmpty()) {
            return null;
        }
        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 dir = player.getViewVector(partialTick);
        HitResult block = player.pick(reach, partialTick, false);
        if (block.getType() == HitResult.Type.BLOCK) {
            // wires end on terminals at a block's surface: let the catch radius reach just past it
            reach = Math.min(reach, eye.distanceTo(block.getLocation()) + CATCH_RADIUS);
        }
        return WireGeometry.pick(level, spans, eye, dir, reach, CATCH_RADIUS);
    }

    /** The spans of the server's wires, in the order of {@code links} (busbars are left out). */
    private static List<WireGeometry.Span> spans(List<CableLink> links) {
        List<WireGeometry.Span> out = new ArrayList<>(links.size());
        for (CableLink c : links) {
            out.add(new WireGeometry.Span(c.a(), c.termA(), c.b(), c.termB()));
        }
        return out;
    }

    private static List<CableLink> cuttable(LevelGrid grid) {
        List<CableLink> out = new ArrayList<>();
        for (CableLink c : grid.cables()) {
            if (!c.busbar()) {
                out.add(c);
            }
        }
        return out;
    }

    /** Whether the player is aiming at a wire, on either side (the client uses its synced wires). */
    public static boolean aimingAtWire(Level level, Player player) {
        if (level instanceof ServerLevel server) {
            return aim(level, player, spans(cuttable(LevelGrid.get(server))), 1) != null;
        }
        return aim(level, player, clientSpans.get(), 1) != null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return aim(level, player, clientSpans.get(), 1) != null
                ? InteractionResultHolder.success(stack) : InteractionResultHolder.pass(stack);
        }
        return snip(server, player, hand) ? InteractionResultHolder.success(stack)
            : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = MachineFrameBlock.resolve(level, context.getClickedPos());
        BlockState state = level.getBlockState(pos);
        boolean electrical = state.getBlock() instanceof ElectricalBlock;
        if (!(level instanceof ServerLevel server)) {
            return electrical || aim(level, player, clientSpans.get(), 1) != null
                ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (snip(server, player, context.getHand())) {
            return InteractionResult.SUCCESS;
        }
        if (!(state.getBlock() instanceof ElectricalBlock block)) {
            return InteractionResult.PASS;
        }
        // nothing in the crosshair: cut whatever is on the terminal clicked
        int term = block.terminalAt(level, state, pos, context.getClickLocation());
        LevelGrid grid = LevelGrid.get(server);
        int cut = 0;
        for (CableLink c : grid.cablesAt(pos)) {
            if (c.endsAt(pos.asLong(), term) && !c.busbar()) {
                cut(server, grid, c, player, context.getHand(),
                    WireGeometry.anchor(level, pos, term));
                cut++;
            }
        }
        if (cut == 0) {
            message(player, Component.translatable("voltaic.wire_cutter.nothing",
                WireSpoolItem.terminalName(level, pos, state, block, term)), ChatFormatting.GRAY);
        }
        return InteractionResult.SUCCESS;
    }

    /** Cuts the wire in the player's crosshair; false when there is none. */
    private static boolean snip(ServerLevel level, Player player, InteractionHand hand) {
        LevelGrid grid = LevelGrid.get(level);
        List<CableLink> links = cuttable(grid);
        WireGeometry.Hit hit = aim(level, player, spans(links), 1);
        if (hit == null) {
            return false;
        }
        cut(level, grid, links.get(hit.index()), player, hand, hit.point());
        return true;
    }

    private static void cut(ServerLevel level, LevelGrid grid, CableLink c, Player player, InteractionHand hand,
                            Vec3 at) {
        double amps = Math.abs(c.wire().current());
        grid.disconnect(c);
        if (!player.getAbilities().instabuild) {
            ItemStack refund = new ItemStack(VoltaicItems.spool(c.gauge()), VoltaicItems.spoolsFor(c.length()));
            if (!player.getInventory().add(refund)) {
                player.drop(refund, false);
            }
            player.getItemInHand(hand).hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.8f, 1.3f);
        if (amps > SPARK_AMPS) {
            // the circuit opens under load: a small arc at the jaws
            int sparks = (int) Math.min(24, 4 + amps);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, sparks, 0.05, 0.05, 0.05, 0.4);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.8f);
        }
        message(player, Component.translatable("voltaic.wire_cutter.cut",
            String.format(Locale.ROOT, "%.1f", c.length())), ChatFormatting.GRAY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.wire_cutter.tooltip").withStyle(ChatFormatting.GRAY));
    }

    private static void message(Player player, Component text, ChatFormatting color) {
        player.displayClientMessage(text.copy().withStyle(color), true);
    }
}
