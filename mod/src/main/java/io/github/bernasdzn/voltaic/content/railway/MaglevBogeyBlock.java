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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlock;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlockEntity;
import com.simibubi.create.content.trains.bogey.BogeySizes;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a maglev carriage stands on: two skids with magnets that reach round the guideway's windings. Moving over
 * the coils the magnets stir up currents there that push them away again, so the train floats from a few blocks a second on;
 * slower than that it slides. Made from train casing, like Create's bogeys, on {@link MaglevTrackBlock maglev track}.
 */
public class MaglevBogeyBlock extends AbstractBogeyBlock<MaglevBogeyBlock.Entity> implements IBE<MaglevBogeyBlock.Entity> {
    public static final BogeyStyle STYLE = new BogeyStyle.Builder(Voltaic.asResource("maglev"), Voltaic.asResource("maglev"))
        .displayName(Component.translatable("voltaic.bogey.maglev"))
        .soundEvent(VoltaicSounds.MAGLEV)
        .contactParticle(ParticleTypes.ELECTRIC_SPARK)
        .size(BogeySizes.SMALL, () -> VoltaicBlocks.MAGLEV_BOGEY.get(),
            () -> () -> io.github.bernasdzn.voltaic.client.render.MaglevBogeyRenderer.size())
        .build();

    public MaglevBogeyBlock(Properties properties) {
        super(properties, BogeySizes.SMALL);
    }

    @Override
    public TrackMaterial.TrackType getTrackType(BogeyStyle style) {
        return MaglevTrackBlock.TYPE;
    }

    @Override
    public double getWheelPointSpacing() {
        return 2;
    }

    @Override
    public double getWheelRadius() {
        return 6.5 / 16;
    }

    /** The pin in the jaws at the ends of the skids' frame, 11 px over the guideway's foot: art/tools/kit/maglev.py. */
    @Override
    protected Vec3 getConnectorAnchorOffset() {
        return new Vec3(0, (11 - 16) / 16.0, 1);
    }

    @Override
    public BogeyStyle getDefaultStyle() {
        return STYLE;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return AllBlocks.RAILWAY_CASING.asStack();
    }

    @Override
    public Class<Entity> getBlockEntityClass() {
        return Entity.class;
    }

    @Override
    public BlockEntityType<? extends Entity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MAGLEV_BOGEY.get();
    }

    public static class Entity extends AbstractBogeyBlockEntity {
        public Entity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        public BogeyStyle getDefaultStyle() {
            return STYLE;
        }
    }
}
