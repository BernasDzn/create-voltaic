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
package io.github.bernasdzn.voltaic.content.lamp;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A lamp socket on a rose, under a wire guard, that takes a {@link LampBulb light bulb}. It is a
 * plain two-terminal load: one wire goes to the red (+) post and one to the black (-) post. It
 * mounts on a ceiling (hanging), a floor (standing) or a wall (bracket); {@link #FACING} is the
 * way the bulb points, away from the mounting surface.
 *
 * <p>Right-click with a bulb to screw it in (the old one comes out); an empty hand takes the bulb
 * out. The bulb's filament is simulated (see {@link LampDevice}): its light level follows the
 * light it actually gives, it wears out faster the harder it is driven, and it burns out (an
 * open circuit) when worn through or far over its voltage. An empty socket is open too.
 *
 * <p>Lamps from before bulbs were separate items load with a 120 V 60 W bulb, which is what
 * they had built in.
 */
public class LampBlock extends Block implements IBE<LampBlockEntity>, ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    public static final EnumProperty<LampBulb> BULB = EnumProperty.create("bulb", LampBulb.class);
    public static final EnumProperty<Filament> FILAMENT = EnumProperty.create("filament", Filament.class);

    /** Terminal posts in the hanging model's pixels: + (red) at low x, - (black) at high x. */
    private static final Vec3 POST_POS = new Vec3(3.5, 12, 8);
    private static final Vec3 POST_NEG = new Vec3(12.5, 12, 8);
    private static final Vec3 PORT_MID = new Vec3(8, 12, 8);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            SHAPES.put(d, Shapes.or(shape(d, 2, 12, 2, 14, 16, 14), shape(d, 3, 3, 3, 13, 12, 13)));
        }
    }

    public LampBlock(Properties properties) {
        super(properties);
        // DOWN (hanging from a ceiling) and a 120 V 60 W bulb are the defaults, so lamps from
        // older saves keep their look and their light
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(LIGHT, 0)
            .setValue(BULB, LampBulb.V120_60W).setValue(FILAMENT, Filament.COLD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT, BULB, FILAMENT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // a new socket comes empty: screw in a bulb rated for the supply
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace()).setValue(BULB, LampBulb.NONE);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(stack.getItem() instanceof LampBulbItem bulbItem)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel serverLevel) {
            ItemStack old = takeBulb(serverLevel, pos, state);
            ItemStack fresh = stack.copyWithCount(1);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            fit(serverLevel, pos, state, bulbItem.bulb(), LampBulbItem.wear(fresh));
            if (!old.isEmpty() && !player.getInventory().add(old)) {
                player.drop(old, false);
            }
            level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.6f, 1.5f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** An empty hand unscrews the bulb. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (state.getValue(BULB) == LampBulb.NONE) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            ItemStack old = takeBulb(serverLevel, pos, state);
            fit(serverLevel, pos, state, LampBulb.NONE, 0);
            if (!player.getInventory().add(old)) {
                player.drop(old, false);
            }
            level.playSound(null, pos, SoundEvents.LANTERN_BREAK, SoundSource.BLOCKS, 0.5f, 1.6f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The bulb in the socket as an item (a burnt-out one if its filament is open), or empty. */
    public static ItemStack takeBulb(ServerLevel level, BlockPos pos, BlockState state) {
        LampBulb bulb = state.getValue(BULB);
        if (bulb == LampBulb.NONE) {
            return ItemStack.EMPTY;
        }
        Device device = LevelGrid.get(level).device(pos);
        boolean burnt = state.getValue(FILAMENT) == Filament.BURNT
            || device instanceof LampDevice lamp && lamp.isBurnt();
        if (burnt) {
            return VoltaicItems.BURNT_OUT_BULB.asStack();
        }
        double wear = device instanceof LampDevice lamp ? lamp.wear() : 0;
        return VoltaicItems.bulb(bulb).stack(wear);
    }

    /** Puts {@code bulb} (with {@code wear} of its life used) in the socket, keeping the wires. */
    public void fit(ServerLevel level, BlockPos pos, BlockState state, LampBulb bulb, double wear) {
        BlockState fresh = state.setValue(BULB, bulb).setValue(FILAMENT, Filament.COLD).setValue(LIGHT, 0);
        level.setBlock(pos, fresh, Block.UPDATE_ALL);
        Device device = createDevice(pos.asLong(), fresh);
        if (device instanceof LampDevice lamp) {
            lamp.restoreWear(wear);
        }
        LevelGrid grid = LevelGrid.get(level);
        grid.ensureDevice(pos, fresh); // a socket set down this very tick has none yet
        grid.replaceDevice(device);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return canSupportCenter(level, pos.relative(facing.getOpposite()), facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            // the bulb comes out with the socket (before the device goes, so its wear is known)
            ItemStack bulb = takeBulb(serverLevel, pos, state);
            if (!bulb.isEmpty()) {
                Block.popResource(level, pos, bulb);
            }
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        LampBulb bulb = state.getValue(BULB);
        if (bulb == LampBulb.NONE) {
            // nothing in the socket: open, like a burnt-out bulb
            return new LampDevice(id, 120, 60, LampDevice.DEFAULT_TIME_CONSTANT, Double.POSITIVE_INFINITY, 0, true);
        }
        return new LampDevice(id, bulb.volts(), bulb.watts(), bulb.timeConstant(), bulb.lifeSeconds(), 0,
            state.getValue(FILAMENT) == Filament.BURNT);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return orient(PORT_MID, state.getValue(FACING));
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return state.getValue(FACING);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return orient(terminal % 2 == 1 ? POST_NEG : POST_POS, state.getValue(FACING));
    }

    /**
     * Maps a point in the hanging (FACING = DOWN) model, in pixels, to block units for
     * {@code facing}, matching the blockstate rotations: UP is x=180, SOUTH x=90, WEST
     * x=90 y=90, NORTH x=90 y=180, EAST x=90 y=270.
     */
    public static Vec3 orient(Vec3 px, Direction facing) {
        double x = px.x / 16 - 0.5, y = px.y / 16 - 0.5, z = px.z / 16 - 0.5;
        if (facing == Direction.UP) {
            y = -y;
            z = -z;
        } else if (facing.getAxis().isHorizontal()) {
            double ny = z, nz = -y; // x=90
            y = ny;
            z = nz;
            int turns = switch (facing) {
                case WEST -> 1;
                case NORTH -> 2;
                case EAST -> 3;
                default -> 0;
            };
            for (int i = 0; i < turns; i++) { // y=90 each: north -> east
                double nx = -z;
                z = x;
                x = nx;
            }
        }
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }

    private static VoxelShape shape(Direction facing, double x1, double y1, double z1, double x2, double y2,
                                    double z2) {
        Vec3 a = orient(new Vec3(x1, y1, z1), facing);
        Vec3 b = orient(new Vec3(x2, y2, z2), facing);
        return Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
            Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    @Override
    public Class<LampBlockEntity> getBlockEntityClass() {
        return LampBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LampBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LAMP.get();
    }
}
