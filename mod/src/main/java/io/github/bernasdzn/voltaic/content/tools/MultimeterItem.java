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
package io.github.bernasdzn.voltaic.content.tools;

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/** A handheld test meter: use it on any electrical block for a full readout. */
public class MultimeterItem extends Item implements ElectricalTool {
    public MultimeterItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = MachineFrameBlock.resolve(context.getLevel(), context.getClickedPos());
        LevelGrid grid = LevelGrid.get(level);
        Device device = grid.device(pos);
        if (device == null) {
            player.displayClientMessage(Component.translatable("voltaic.multimeter.nothing")
                .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.3f, 1.8f);
        player.sendSystemMessage(Component.literal("— ").append(level.getBlockState(pos).getBlock().getName())
            .append(" —").withStyle(ChatFormatting.GOLD));

        Network network = device.network();
        if (network != null && network.isRunningSlow()) {
            line(player, Component.translatable("voltaic.multimeter.slow",
                String.format(Locale.ROOT, "%.0f", network.simulationSpeed() * 100)).withStyle(ChatFormatting.RED));
        }
        if (network != null && network.isAc()) {
            line(player, Component.translatable("voltaic.multimeter.ac",
                String.format(Locale.ROOT, "%.1f", network.frequency())));
        }
        for (int p = 0; p < device.portCount(); p++) {
            double volts = network == null ? 0
                : network.voltageBetween(device, device.positiveTerminal(p), device.negativeTerminal(p));
            line(player, Component.translatable("voltaic.multimeter.port", p + 1, Units.si(volts, "V")));
        }
        if (device instanceof TwoTerminalDevice<?> two) {
            line(player, Component.translatable("voltaic.multimeter.current", Units.si(two.current(), "A"),
                Units.si(Math.abs(two.power()), "W")));
            if (network != null && network.isAc()) {
                line(player, Component.translatable("voltaic.multimeter.power_factor",
                    String.format(Locale.ROOT, "%.2f", two.powerFactor()),
                    Units.si(two.reactivePower(), "VAr")));
            }
        }
        if (device instanceof RelayLink.Coil coil) {
            line(player, Component.translatable("voltaic.multimeter.coil", Units.si(coil.current(), "A"),
                Units.si(coil.link().ratedCoilCurrent(), "A")));
        }
        if (device instanceof io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice earth) {
            Component soil = Component.literal("?");
            if (level.getBlockEntity(pos) instanceof io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity stake
                && stake.survey() != null) {
                soil = Component.translatable(stake.survey().top().translationKey());
            }
            line(player, Component.translatable("voltaic.multimeter.earth", Units.si(earth.resistance(), "Ω"),
                Units.si(earth.networkResistance(), "Ω"), String.format(Locale.ROOT, "%.2f", earth.length()), soil));
            line(player, Component.translatable("voltaic.multimeter.earth_current", Units.si(earth.earthCurrent(), "A"),
                Units.si(earth.potentialRise(), "V")));
        }
        io.github.bernasdzn.voltaic.solver.grid.Frame frame = device.frame();
        if (frame != null) {
            Component state = frame.isFaulted()
                ? Component.translatable("voltaic.multimeter.frame.faulted").withStyle(ChatFormatting.RED)
                : Component.translatable("voltaic.multimeter.frame.insulation", Units.si(frame.insulationOhms(), "Ω"),
                    String.format(Locale.ROOT, "%.0f", frame.moisture() * 100));
            line(player, Component.translatable("voltaic.multimeter.frame", Units.si(frame.frameVoltage(), "V"),
                Units.si(frame.leakageCurrent(), "A"), state));
        }
        if (device instanceof BatteryDevice battery) {
            line(player, Component.translatable("voltaic.multimeter.charge",
                String.format(Locale.ROOT, "%.1f", battery.stateOfCharge() * 100)));
        }
        List<CableLink> cables = grid.cablesAt(pos);
        double hottest = 0;
        int visible = 0;
        for (CableLink c : cables) {
            if (!c.busbar()) {
                visible++;
            }
            hottest = Math.max(hottest, c.wire().temperatureC());
        }
        if (!cables.isEmpty()) {
            line(player, Component.translatable("voltaic.multimeter.cables", visible,
                String.format(Locale.ROOT, "%.0f", hottest)));
        }
        if (network != null) {
            line(player, Component.translatable("voltaic.multimeter.network", network.devices().size(),
                network.nodeCount(), String.format(Locale.ROOT, "%.0f", network.lastSolveNanos() / 1000.0))
                .withStyle(ChatFormatting.DARK_GRAY));
        }
        return InteractionResult.SUCCESS;
    }

    private static void line(Player player, MutableComponent text) {
        player.sendSystemMessage(Component.literal("  ").append(text.withStyle(s ->
            s.getColor() == null ? s.withColor(ChatFormatting.AQUA) : s)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.multimeter.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
