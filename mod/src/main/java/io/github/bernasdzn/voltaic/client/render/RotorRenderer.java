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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Renders a rotating electrical machine: Create's shaft through the block along its
 * facing axis, plus the machine's own armature partial spinning with it.
 */
public class RotorRenderer<T extends KineticBlockEntity> extends SafeBlockEntityRenderer<T> {
    private final PartialModel rotor;
    /** How far the machine extends past its block, for multiblock machines. */
    private final int extent;

    // Factories for the block entity registrations. They are referenced as method references,
    // not lambdas, so a dedicated server never has to load this client-only class.
    public static <T extends KineticBlockEntity> RotorRenderer<T> dynamo(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.DYNAMO_ROTOR);
    }

    public static <T extends KineticBlockEntity> RotorRenderer<T> stationDynamo(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.STATION_DYNAMO_ROTOR, 2);
    }

    public static <T extends KineticBlockEntity> RotorRenderer<T> dcMotor(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.DC_MOTOR_ROTOR);
    }

    public static <T extends KineticBlockEntity> RotorRenderer<T> inductionMotor(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.INDUCTION_MOTOR_ROTOR);
    }

    public static <T extends KineticBlockEntity> RotorRenderer<T> threePhaseMotor(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.THREE_PHASE_MOTOR_ROTOR);
    }

    public static <T extends KineticBlockEntity> RotorRenderer<T> alternator(BlockEntityRendererProvider.Context ctx) {
        return new RotorRenderer<>(ctx, io.github.bernasdzn.voltaic.client.VoltaicPartialModels.ALTERNATOR_ROTOR, 2);
    }

    public RotorRenderer(BlockEntityRendererProvider.Context context, PartialModel rotor) {
        this(context, rotor, 0);
    }

    public RotorRenderer(BlockEntityRendererProvider.Context context, PartialModel rotor, int extent) {
        this.rotor = rotor;
        this.extent = extent;
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return extent > 0;
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(extent);
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        BlockState state = be.getBlockState();
        // small machines point any way (FACING); multiblock ones stand level (HORIZONTAL_FACING)
        boolean directional = state.hasProperty(DirectionalKineticBlock.FACING);
        Direction facing = directional ? state.getValue(DirectionalKineticBlock.FACING)
            : state.getValue(HorizontalKineticBlock.HORIZONTAL_FACING);
        Direction.Axis axis = facing.getAxis();
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());

        KineticBlockEntityRenderer.renderRotatingKineticBlock(be, KineticBlockEntityRenderer.shaft(axis), ms, solid,
            light);

        // the rotor is modelled facing north, spinning about +Z; turn it to the block's facing
        // the same way the blockstate turns the housing: tip about X for up/down, then turn about Y
        float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis);
        float xRot = 0;
        if (facing == Direction.UP) {
            xRot = (float) Math.toRadians(90); // model +Z ends up pointing down
            angle = -angle;
        } else if (facing == Direction.DOWN) {
            xRot = (float) Math.toRadians(-90); // model +Z ends up pointing up
        } else if (facing == Direction.EAST || facing == Direction.SOUTH) {
            angle = -angle; // model +Z ends up pointing along the negative world axis
        }
        float yRot = axis.isVertical() ? 0 : Facing.yRotRadians(facing);
        SuperByteBuffer buf = CachedBuffers.partial(rotor, state);
        buf.rotateCentered(yRot, Direction.UP)
            .rotateCentered(xRot, Direction.EAST)
            .rotateCentered(angle, Direction.SOUTH)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
