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

import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackMaterialFactory;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.tterrag.registrate.util.nullness.NonNullSupplier;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The guideway of maglev trains: laid, bent and switched like Create's tracks, but with the winding of a motor where the rails
 * would be. Only bogeys with magnets run on it, and those run on nothing else: a bogey that is made on this track
 * is a {@link MaglevBogeyBlock}.
 */
public class MaglevTrackBlock extends TrackBlock {
    public static final TrackMaterial.TrackType TYPE = new TrackMaterial.TrackType(Voltaic.asResource("maglev"), MaglevTrackBlock::new);
    public static final TrackMaterial MATERIAL = TrackMaterialFactory.make(Voltaic.asResource("maglev"))
        .lang("Maglev")
        .block(NonNullSupplier.lazy(() -> VoltaicBlocks.MAGLEV_TRACK))
        .particle(Voltaic.asResource("block/machine/maglev_track"))
        .trackType(TYPE)
        .noRecipeGen()
        .customModels(
            () -> () -> io.github.bernasdzn.voltaic.client.VoltaicPartialModels.MAGLEV_TIE,
            () -> () -> io.github.bernasdzn.voltaic.client.VoltaicPartialModels.MAGLEV_RAIL,
            () -> () -> io.github.bernasdzn.voltaic.client.VoltaicPartialModels.MAGLEV_RAIL)
        .build();

    public MaglevTrackBlock(Properties properties, TrackMaterial material) {
        super(properties, material);
    }

    public static boolean isGuideway(TrackEdge edge) {
        return edge.getTrackMaterial().trackType == TYPE;
    }

    @Override
    public BlockState getBogeyAnchor(BlockGetter world, BlockPos pos, BlockState state) {
        return VoltaicBlocks.MAGLEV_BOGEY.getDefaultState()
            .setValue(BlockStateProperties.HORIZONTAL_AXIS, state.getValue(SHAPE) == TrackShape.XO ? Axis.X : Axis.Z);
    }
}
