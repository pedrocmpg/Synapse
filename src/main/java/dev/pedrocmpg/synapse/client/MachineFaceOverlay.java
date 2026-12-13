package dev.pedrocmpg.synapse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.item.SynapticWrenchItem;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/**
 * Com a Synaptic Wrench na mão, pinta as faces da máquina apontada com a cor do modo. Numa máquina com os
 * dois recursos, a metade de cima de cada face é a energia e a de baixo, os itens. No topo, "cima" é o lado
 * de trás; embaixo, o da frente. Sem a wrench, nada é desenhado.
 */
@EventBusSubscriber(modid = Synapse.MODID, value = Dist.CLIENT)
public final class MachineFaceOverlay {
    private static final int ALPHA = 0x90000000;
    private static final float INSET = 1 / 16.0F;
    /** Um pouco para fora do bloco, para não brigar com a textura. */
    private static final float OFFSET = 0.503F;

    private MachineFaceOverlay() {}

    @SubscribeEvent
    public static void render(RenderHighlightEvent.Block event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof SynapticWrenchItem
                || player.getOffhandItem().getItem() instanceof SynapticWrenchItem)) {
            return;
        }
        BlockPos pos = event.getTarget().getBlockPos();
        if (!(player.level().getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return;
        }
        boolean energy = !machine.allowedModes(MachineResource.ENERGY).isEmpty();
        boolean items = !machine.allowedModes(MachineResource.ITEMS).isEmpty();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - camera.x + 0.5, pos.getY() - camera.y + 0.5, pos.getZ() - camera.z + 0.5);
        VertexConsumer buffer = event.getMultiBufferSource().getBuffer(RenderType.debugQuads());
        Direction facing = machine.facing();
        for (Direction face : Direction.values()) {
            RelativeSide side = RelativeSide.of(facing, face);
            Direction up = switch (face) {
                case UP -> facing.getOpposite();
                case DOWN -> facing;
                default -> Direction.UP;
            };
            if (energy) {
                int color = ALPHA | FaceColors.rgb(machine.mode(MachineResource.ENERGY, side));
                quad(pose, buffer, face, up, items ? 0.5F : INSET, 1 - INSET, color);
            }
            if (items) {
                int color = ALPHA | FaceColors.rgb(machine.mode(MachineResource.ITEMS, side));
                quad(pose, buffer, face, up, INSET, energy ? 0.5F : 1 - INSET, color);
            }
        }
        pose.popPose();
    }

    /** Uma faixa da face, de {@code from} a {@code to} na direção {@code up} (0 a 1). */
    private static void quad(PoseStack pose, VertexConsumer buffer, Direction face, Direction up, float from,
            float to, int color) {
        Vec3i across = up.getNormal().cross(face.getNormal());
        float[][] corners = {{INSET, from}, {1 - INSET, from}, {1 - INSET, to}, {INSET, to}};
        for (float[] corner : corners) {
            float a = corner[0] - 0.5F;
            float b = corner[1] - 0.5F;
            buffer.addVertex(pose.last().pose(),
                    face.getStepX() * OFFSET + across.getX() * a + up.getStepX() * b,
                    face.getStepY() * OFFSET + across.getY() * a + up.getStepY() * b,
                    face.getStepZ() * OFFSET + across.getZ() * a + up.getStepZ() * b).setColor(color);
        }
    }
}
