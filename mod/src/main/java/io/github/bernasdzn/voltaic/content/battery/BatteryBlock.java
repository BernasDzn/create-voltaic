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
package io.github.bernasdzn.voltaic.content.battery;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.element.BatteryRating;
import io.github.bernasdzn.voltaic.solver.element.BatteryState;
import io.github.bernasdzn.voltaic.solver.element.Chemistry;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A 120 V lead-acid battery: sixty cells in an oak crate. Batteries placed one behind the
 * other with the same facing are strapped together in parallel by busbars, forming a bank.
 * The charge travels with the item when the battery is broken.
 */
public class BatteryBlock extends Block implements IBE<BatteryBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** Sixty lead cells at about 2.5 m&Omega; each, and what the acid adds. */
    public static final BatteryRating LEAD_ACID = new BatteryRating(Chemistry.LEAD_ACID, 60, 40, 0.15, 2000);
    /** Ninety-five of Edison's cells: 114 V, and it wants 144 V to fill. */
    public static final BatteryRating NICKEL_IRON = new BatteryRating(Chemistry.NICKEL_IRON, 95, 30, 0.35, 2000);

    /** Charge of a freshly crafted battery. */
    public static final double NEW_CHARGE = 0.5;
    /** Item data key holding the state of charge. */
    public static final String CHARGE_KEY = "VoltaicCharge";
    /** Item data keys for what a battery has suffered: only there once it has. */
    static final String SULPHATE_KEY = "VoltaicSulphate", WEAR_KEY = "VoltaicWear", WATER_KEY = "VoltaicWater";
    /** What new plates are made of: zinc ingots, and lead ones where another mod has them. */
    public static final TagKey<Item> PLATES = TagKey.create(Registries.ITEM, Voltaic.asResource("battery_plates"));
    /** Ingots a set of new plates takes. */
    static final int PLATE_INGOTS = 2;
    static final int BUCKET = 1000, BOTTLE = 250;

    private final BatteryRating rating;

    public BatteryBlock(Properties properties, BatteryRating rating) {
        super(properties);
        this.rating = rating;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public BatteryRating rating() {
        return rating;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // terminals face the player
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new BatteryDevice(id, rating, new BatteryState(NEW_CHARGE));
    }

    /** The red (+) and blue-black (-) caps of the brass terminal posts on the lid. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal == 0 ? placement().pixel(state, 5, 18, 4) : placement().pixel(state, 11, 18, 4);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the two terminal posts
        return placement().pixel(state, 8, 18, 4);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(BatteryBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean bucket = stack.is(Items.WATER_BUCKET);
        boolean bottle = stack.is(Items.POTION)
            && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
        boolean plates = stack.is(PLATES) && rating.chemistry().sulphates();
        BatteryBlockEntity battery = bucket || bottle || plates ? getBlockEntity(level, pos) : null;
        if (battery == null) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (plates) {
            if (battery.health() > 0.95) {
                tell(player, "voltaic.battery.plates_good");
            } else if (!player.getAbilities().instabuild && stack.getCount() < PLATE_INGOTS) {
                tell(player, "voltaic.battery.needs_plates", PLATE_INGOTS);
            } else {
                stack.consume(PLATE_INGOTS, player);
                battery.replate();
                level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.4f);
            }
            return ItemInteractionResult.CONSUME;
        }
        int ml = bucket ? BUCKET : BOTTLE;
        if (battery.waterRoom() < ml) {
            tell(player, "voltaic.battery.no_room", battery.waterRoom());
            return ItemInteractionResult.CONSUME;
        }
        battery.addWater(ml);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player,
            new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE)));
        level.playSound(null, pos, bucket ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS,
            0.7f, 1.1f);
        return ItemInteractionResult.CONSUME;
    }

    private static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    /** Bubbles over the filler caps while it gasses. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BatteryBlockEntity battery = getBlockEntity(level, pos);
        if (battery == null || random.nextFloat() > battery.gassing() * 1.5f) {
            return;
        }
        Vec3 at = Vec3.atLowerCornerOf(pos).add(0.2 + 0.6 * random.nextDouble(), 1.02, 0.2 + 0.6 * random.nextDouble());
        level.addParticle(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 0, 0.02, 0);
        if (random.nextInt(6) == 0) {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25f,
                0.8f + 0.4f * random.nextFloat(), false);
        }
    }

    /** The charge stored on a battery item, or {@link #NEW_CHARGE}. */
    public static double chargeOf(ItemStack stack) {
        return stored(stack, CHARGE_KEY, NEW_CHARGE);
    }

    private static double stored(ItemStack stack, String key, double otherwise) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        return tag.contains(key) ? tag.getDouble(key) : otherwise;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.battery.tooltip.rating",
            figure(rating.nominalVolts()), figure(rating.ampHours())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltaic.battery.tooltip.charge",
            figure(chargeOf(stack) * 100)).withStyle(ChatFormatting.GOLD));
        double health = (1 - stored(stack, SULPHATE_KEY, 0)) * (1 - stored(stack, WEAR_KEY, 0));
        if (health < 0.98) {
            tooltip.add(Component.translatable("voltaic.battery.health", figure(health * 100)).withStyle(ChatFormatting.GRAY));
        }
        double water = stored(stack, WATER_KEY, 1);
        if (water < 0.98) {
            tooltip.add(Component.translatable("voltaic.battery.water", figure(water * 100)).withStyle(ChatFormatting.GRAY));
        }
    }

    static String figure(double x) {
        return String.format(Locale.ROOT, "%.0f", x);
    }

    @Override
    public Class<BatteryBlockEntity> getBlockEntityClass() {
        return BatteryBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BatteryBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.BATTERY.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
