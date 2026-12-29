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
package io.github.bernasdzn.voltaic.client.television;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.television.BlockLook;
import io.github.bernasdzn.voltaic.content.television.EntityLook;
import io.github.bernasdzn.voltaic.network.LookAskPayload;
import io.github.bernasdzn.voltaic.network.LookTellPayload;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * Tells the server what blocks and creatures look like: it has them drawn once, but keeps the corners instead of drawing them,
 * and reads the textures they would be drawn with. So a television camera sees what the player sees, whatever mods and
 * resource packs there are.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID, value = Dist.CLIENT)
public final class LookTeller {
    /** Time for it in a tick, ns; and how long textures are kept in case more is asked, ticks. */
    private static final long BUDGET = 3_000_000;
    private static final int KEPT = 200;
    /** Larger textures are read from a smaller copy of themselves. */
    private static final int LARGEST = 4096;
    /** Far from anywhere, so that what a block entity does as it comes to be stays there. */
    private static final BlockPos STAGE = new BlockPos(20_000_000, 64, 20_000_000);

    private static final ArrayDeque<Integer> BLOCKS = new ArrayDeque<>();
    private static final Map<Long, byte[]> ENTITIES = new LinkedHashMap<>();
    private static final Map<Integer, Texture> TEXTURES = new HashMap<>();
    private static int unused;

    private LookTeller() {}

    public static void asked(LookAskPayload ask) {
        for (int state : ask.states()) {
            BLOCKS.add(state);
        }
        ENTITIES.putAll(ask.entities());
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        BLOCKS.clear();
        ENTITIES.clear();
        TEXTURES.clear();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || BLOCKS.isEmpty() && ENTITIES.isEmpty()) {
            if (!TEXTURES.isEmpty() && ++unused > KEPT) {
                TEXTURES.clear();
            }
            return;
        }
        unused = 0;
        long until = System.nanoTime() + BUDGET;
        Map<Integer, BlockLook> blocks = new HashMap<>();
        Map<Long, EntityLook> entities = new HashMap<>();
        while (!BLOCKS.isEmpty() && System.nanoTime() < until) {
            int id = BLOCKS.poll();
            BlockLook look;
            try {
                look = block(mc, Block.stateById(id));
            } catch (Exception | LinkageError e) {
                Voltaic.LOGGER.debug("Couldn't look at {}", Block.stateById(id), e);
                look = BlockLook.NONE; // the server's guess stands
            }
            blocks.put(id, look);
        }
        var it = ENTITIES.entrySet().iterator();
        if (it.hasNext() && blocks.isEmpty()) {
            var e = it.next();
            it.remove();
            try {
                EntityLook look = entity(mc, e.getValue());
                if (look != null) {
                    entities.put(e.getKey(), look);
                }
            } catch (Exception | LinkageError x) {
                Voltaic.LOGGER.debug("Couldn't look at a creature", x);
            }
        }
        if (!blocks.isEmpty() || !entities.isEmpty()) {
            PacketDistributor.sendToServer(new LookTellPayload(blocks, entities));
        }
    }

    // ---- what would be drawn ---------------------------------------------------------

    /** Four corners with a place each on a texture, and the colour they are drawn over with. */
    private static final class Quad {
        final float[] at = new float[12], uv = new float[8];
        int texture;
        int colour = -1;
    }

    /** Keeps what is drawn with one render type. */
    private static final class Kept implements VertexConsumer {
        final List<Quad> quads = new ArrayList<>();
        private Quad quad;
        private int corner = 4;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (corner >= 4) {
                quads.add(quad = new Quad());
                corner = 0;
            }
            quad.at[corner * 3] = x;
            quad.at[corner * 3 + 1] = y;
            quad.at[corner * 3 + 2] = z;
            corner++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            quad.colour = (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            quad.uv[corner * 2 - 2] = u;
            quad.uv[corner * 2 - 1] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private static final class Keeper implements MultiBufferSource {
        final Map<RenderType, Kept> all = new LinkedHashMap<>();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return all.computeIfAbsent(type, t -> new Kept());
        }

        /** All that has a texture and isn't lettering, lines or a sheen. */
        List<Quad> quads() {
            List<Quad> out = new ArrayList<>();
            all.forEach((type, kept) -> {
                VertexFormat f = type.format();
                if (type.mode() != VertexFormat.Mode.QUADS || f != DefaultVertexFormat.NEW_ENTITY && f != DefaultVertexFormat.BLOCK || kept.quads.isEmpty()) {
                    return;
                }
                type.setupRenderState();
                int texture = RenderSystem.getShaderTexture(0);
                type.clearRenderState();
                for (Quad q : kept.quads) {
                    q.texture = texture;
                    out.add(q);
                }
            });
            return out;
        }
    }

    /** How bright a texture is, texel by texel; 0 where it is clear. */
    private record Texture(int width, int height, byte[] shades) {
        int at(float u, float v) {
            int x = Math.max(0, Math.min(width - 1, (int) (u * width))), y = Math.max(0, Math.min(height - 1, (int) (v * height)));
            return shades[y * width + x] & 255;
        }
    }

    private static Texture texture(int id) {
        return TEXTURES.computeIfAbsent(id, i -> {
            GlStateManager._bindTexture(i);
            int width = 0, height = 0, level = 0;
            for (; level < 5; level++) {
                width = GlStateManager._getTexLevelParameter(0x0DE1, level, 0x1000);
                height = GlStateManager._getTexLevelParameter(0x0DE1, level, 0x1001);
                if (Math.max(width, height) <= LARGEST) {
                    break;
                }
            }
            if (width <= 0 || height <= 0 || Math.max(width, height) > LARGEST) {
                return new Texture(1, 1, new byte[] {110});
            }
            byte[] shades = new byte[width * height];
            try (NativeImage im = new NativeImage(width, height, false)) {
                im.downloadTexture(level, false);
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        int c = im.getPixelRGBA(x, y);
                        shades[y * width + x] = (byte) ((c >>> 24) < 26 ? 0 : Math.max(1, BlockLook.shade(c & 255, c >> 8 & 255, c >> 16 & 255)));
                    }
                }
            }
            return new Texture(width, height, shades);
        });
    }

    /** The shade of a quad at {@code a} of the way along its first side and {@code b} along its last; 0 where it is clear. */
    private static int shade(Quad q, Texture texture, float a, float b) {
        float[] uv = q.uv;
        float u = (uv[0] * (1 - a) + uv[2] * a) * (1 - b) + (uv[6] * (1 - a) + uv[4] * a) * b;
        float v = (uv[1] * (1 - a) + uv[3] * a) * (1 - b) + (uv[7] * (1 - a) + uv[5] * a) * b;
        int shade = texture.at(u, v);
        if (shade == 0 || q.colour >>> 24 < 26) {
            return 0;
        }
        return q.colour == -1 ? shade : Math.max(1, shade * BlockLook.shade(q.colour >> 16 & 255, q.colour >> 8 & 255, q.colour & 255) / 255);
    }

    private static float at(Quad q, int axis, float a, float b) {
        return (q.at[axis] * (1 - a) + q.at[3 + axis] * a) * (1 - b) + (q.at[9 + axis] * (1 - a) + q.at[6 + axis] * a) * b;
    }

    private static float length(Quad q, int from, int to) {
        float x = q.at[to * 3] - q.at[from * 3], y = q.at[to * 3 + 1] - q.at[from * 3 + 1], z = q.at[to * 3 + 2] - q.at[from * 3 + 2];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    // ---- blocks -----------------------------------------------------------------------

    private static BlockLook block(Minecraft mc, BlockState state) {
        List<Quad> quads = new ArrayList<>();
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        if (model != mc.getModelManager().getMissingModel() && state.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL) {
            int atlas = mc.getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS).getId();
            RandomSource random = RandomSource.create();
            for (int side = 0; side <= 6; side++) {
                random.setSeed(42);
                for (BakedQuad b : model.getQuads(state, side == 6 ? null : Direction.from3DDataValue(side), random, ModelData.EMPTY, null)) {
                    Quad q = new Quad();
                    int[] raw = b.getVertices();
                    int n = raw.length / 4;
                    for (int k = 0; k < 4; k++) {
                        for (int i = 0; i < 3; i++) {
                            q.at[k * 3 + i] = Float.intBitsToFloat(raw[k * n + i]);
                        }
                        q.uv[k * 2] = Float.intBitsToFloat(raw[k * n + 4]);
                        q.uv[k * 2 + 1] = Float.intBitsToFloat(raw[k * n + 5]);
                    }
                    q.texture = atlas;
                    if (b.isTinted()) {
                        q.colour = 0xFF000000 | mc.getBlockColors().getColor(state, mc.level, mc.player.blockPosition(), b.getTintIndex());
                    }
                    quads.add(q);
                }
            }
        }
        if (state.hasBlockEntity()) {
            quads.addAll(entityOf(mc, state));
        }
        return look(quads);
    }

    /** What a block's entity draws, fresh from the workshop. */
    private static <T extends BlockEntity> List<Quad> entityOf(Minecraft mc, BlockState state) {
        SchematicLevel stage = new SchematicLevel(STAGE, mc.level);
        stage.renderMode = true;
        stage.setBlock(STAGE, state, 0);
        @SuppressWarnings("unchecked")
        T be = (T) stage.getBlockEntity(STAGE);
        BlockEntityRenderer<T> renderer = be == null ? null : mc.getBlockEntityRenderDispatcher().getRenderer(be);
        if (renderer == null) {
            return List.of();
        }
        Keeper keeper = new Keeper();
        renderer.render(be, 1, new PoseStack(), keeper, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        return keeper.quads();
    }

    static BlockLook look(List<Quad> quads) {
        if (quads.isEmpty()) {
            return BlockLook.NONE;
        }
        byte[] cube = cube(quads);
        if (cube != null) {
            return new BlockLook(BlockLook.CUBE, cube);
        }
        byte[] all = new byte[BlockLook.VOXELS_SIZE];
        boolean any = false;
        for (Quad q : quads) {
            Texture t = texture(q.texture);
            // a little inward of its face, so that it is the block's own sixteenth that is painted
            Vector3f n = new Vector3f(q.at[3] - q.at[0], q.at[4] - q.at[1], q.at[5] - q.at[2])
                .cross(q.at[9] - q.at[0], q.at[10] - q.at[1], q.at[11] - q.at[2]);
            if (n.lengthSquared() < 1e-12f) {
                continue;
            }
            n.normalize(-0.01f);
            int across = steps(Math.max(length(q, 0, 1), length(q, 3, 2))), down = steps(Math.max(length(q, 0, 3), length(q, 1, 2)));
            for (int j = 0; j < down; j++) {
                for (int i = 0; i < across; i++) {
                    float a = (i + 0.5f) / across, b = (j + 0.5f) / down;
                    int x = sixteenth(at(q, 0, a, b) + n.x), y = sixteenth(at(q, 1, a, b) + n.y), z = sixteenth(at(q, 2, a, b) + n.z);
                    if (x < 0 || y < 0 || z < 0) {
                        continue;
                    }
                    int shade = shade(q, t, a, b);
                    if (shade > 0) {
                        all[BlockLook.voxel(x, y, z)] = (byte) shade;
                        any = true;
                    }
                }
            }
        }
        return any ? new BlockLook(BlockLook.VOXELS, all) : BlockLook.NONE;
    }

    private static int steps(float length) {
        return Math.max(1, Math.min(64, (int) Math.ceil(length * 32)));
    }

    private static int sixteenth(float x) {
        return x < 0 || x >= 1 ? -1 : (int) (x * 16);
    }

    /** The six faces of a block all of which is on them, each of them there; else null. */
    @Nullable
    private static byte[] cube(List<Quad> quads) {
        byte[] out = new byte[BlockLook.CUBE_SIZE];
        int there = 0;
        for (Quad q : quads) {
            int side = -1;
            for (int s = 0; s < 6; s++) {
                int axis = s < 2 ? 1 : s < 4 ? 2 : 0;
                float wall = s & 1;
                boolean on = true;
                for (int k = 0; k < 4; k++) {
                    on &= Math.abs(q.at[k * 3 + axis] - wall) < 0.005f;
                }
                if (on) {
                    side = s;
                }
            }
            if (side < 0) {
                return null;
            }
            there |= 1 << side;
            Texture t = texture(q.texture);
            int across = steps(length(q, 0, 1)), down = steps(length(q, 0, 3));
            for (int j = 0; j < down; j++) {
                for (int i = 0; i < across; i++) {
                    float a = (i + 0.5f) / across, b = (j + 0.5f) / down;
                    int shade = shade(q, t, a, b);
                    if (shade > 0) {
                        out[BlockLook.texel(side, whole(at(q, 0, a, b)), whole(at(q, 1, a, b)), whole(at(q, 2, a, b)))] = (byte) shade;
                    }
                }
            }
        }
        return there == 63 ? out : null;
    }

    private static int whole(float x) {
        return Math.max(0, Math.min(15, (int) (x * 16)));
    }

    // ---- creatures --------------------------------------------------------------------

    /** What {@code what} (see {@link io.github.bernasdzn.voltaic.content.television.Looks}) is about, drawn standing, striding, and with its head turned and bent. */
    @Nullable
    private static EntityLook entity(Minecraft mc, byte[] what) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(what), mc.level.registryAccess());
        var kind = BuiltInRegistries.ENTITY_TYPE.byId(buf.readVarInt());
        Entity e;
        if (buf.readBoolean()) {
            UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
            e = new RemotePlayer(mc.level, new GameProfile(id, buf.readUtf()));
        } else {
            e = kind.create(mc.level);
        }
        if (e == null) {
            return null;
        }
        List<SynchedEntityData.DataValue<?>> told = new ArrayList<>();
        int id;
        while ((id = buf.readUnsignedByte()) != 255) {
            told.add(SynchedEntityData.DataValue.read(buf, id));
        }
        e.getEntityData().assignValues(told);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            if (e instanceof LivingEntity l && !worn.isEmpty()) {
                l.setItemSlot(slot, worn);
            }
        }
        if (e instanceof Mob m) {
            m.setNoAi(true);
        }
        e.setPos(mc.player.position());
        e.setOldPosAndRot();
        List<Quad> still = drawn(mc, e, 0, 0, 0), stride = null, turned = null, bent = null;
        if (still.isEmpty()) {
            return null;
        }
        if (e instanceof LivingEntity) {
            stride = like(still, drawn(mc, e, 0.5f, 0, 0));
            turned = like(still, drawn(mc, e, 0, 30, 0));
            bent = like(still, drawn(mc, e, 0, 0, 30));
        }
        int count = Math.min(2500, still.size());
        boolean[] head = new boolean[count];
        float[] shape = new float[count * EntityLook.NUMBERS];
        byte[] across = new byte[count], down = new byte[count];
        double sin = 0.5, cos = Math.sqrt(0.75), neckZ = 0, neckY = 0;
        int points = 0;
        for (int i = 0; i < count && turned != null; i++) {
            head[i] = apart(still.get(i), turned.get(i)) > 0.01;
            for (int k = 0; k < 12 && head[i]; k += 3) {
                neckZ += still.get(i).at[k + 2] + (turned.get(i).at[k] - still.get(i).at[k] * cos) / sin;
                points++;
            }
        }
        neckZ /= Math.max(1, points);
        for (int i = 0; i < count && bent != null; i++) {
            for (int k = 0; k < 12 && head[i]; k += 3) {
                double y = still.get(i).at[k + 1], z = still.get(i).at[k + 2] - neckZ;
                neckY += (bent.get(i).at[k + 1] - y * cos + z * sin) / (1 - cos) / points;
            }
        }
        java.io.ByteArrayOutputStream texels = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < count; i++) {
            Quad q = still.get(i);
            sides(q, shape, i * EntityLook.NUMBERS);
            if (stride != null) {
                float[] then = new float[9];
                sides(stride.get(i), then, 0);
                for (int k = 0; k < 9; k++) {
                    shape[i * EntityLook.NUMBERS + 9 + k] = then[k] - shape[i * EntityLook.NUMBERS + k];
                }
            }
            Texture t = texture(q.texture);
            across[i] = texels(q, t, 0, 1);
            down[i] = texels(q, t, 0, 3);
            for (int y = 0; y < down[i]; y++) {
                for (int x = 0; x < across[i]; x++) {
                    texels.write(shade(q, t, (x + 0.5f) / across[i], (y + 0.5f) / down[i]));
                }
            }
        }
        return new EntityLook(count, shape, head, across, down, texels.toByteArray(), (float) neckY, (float) neckZ);
    }

    @SuppressWarnings("unchecked")
    private static List<Quad> drawn(Minecraft mc, Entity e, float speed, float turned, float bent) {
        e.setYRot(0);
        e.yRotO = 0;
        e.setXRot(bent);
        e.xRotO = bent;
        if (e instanceof LivingEntity l) {
            l.yBodyRot = l.yBodyRotO = 0;
            l.yHeadRot = l.yHeadRotO = turned;
            l.walkAnimation.setSpeed(speed);
        }
        Keeper keeper = new Keeper();
        EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) mc.getEntityRenderDispatcher().getRenderer(e);
        PoseStack ms = new PoseStack();
        var offset = renderer.getRenderOffset(e, 1);
        ms.translate(offset.x, offset.y, offset.z);
        renderer.render(e, 0, 1, ms, keeper, LightTexture.FULL_BRIGHT);
        return keeper.quads();
    }

    /** {@code then} if it has the same parts, else nothing moved. */
    private static List<Quad> like(List<Quad> still, List<Quad> then) {
        return then.size() == still.size() ? then : still;
    }

    private static double apart(Quad a, Quad b) {
        double most = 0;
        for (int k = 0; k < 12; k++) {
            most = Math.max(most, Math.abs(a.at[k] - b.at[k]));
        }
        return most;
    }

    /** A corner, and the sides to the second and the last one from it. */
    private static void sides(Quad q, float[] out, int from) {
        for (int k = 0; k < 3; k++) {
            out[from + k] = q.at[k];
            out[from + 3 + k] = q.at[3 + k] - q.at[k];
            out[from + 6 + k] = q.at[9 + k] - q.at[k];
        }
    }

    private static byte texels(Quad q, Texture t, int from, int to) {
        float u = Math.abs(q.uv[to * 2] - q.uv[from * 2]) * t.width, v = Math.abs(q.uv[to * 2 + 1] - q.uv[from * 2 + 1]) * t.height;
        return (byte) Math.max(1, Math.min(EntityLook.SIDE, Math.round(Math.max(u, v))));
    }
}
