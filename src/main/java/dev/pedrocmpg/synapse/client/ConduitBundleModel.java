package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.bundle.BundleLayout;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Modelo do bundle, montado a partir do {@link BundleLayout} que vem no {@link ModelData}: tubo grafite
 * com uma linha neon emissiva na cor do tier, que segue pelos braços e atravessa o centro. O núcleo de energia é
 * uma linha contínua; o de itens, uma linha tracejada animada (o sprite tem 4 quadros, com os traços correndo).
 * Os outros tipos ganham o desenho deles nas respectivas etapas.
 */
public class ConduitBundleModel implements IDynamicBakedModel {
    private static final float NEON_HALF_WIDTH = 0.75F;
    private static final float[] CASING_UV = {6, 6, 10, 10};
    /** Afastamento do neon em relação à carcaça, para as faces não brigarem. */
    private static final float NEON_LIFT = 0.02F;

    private final FaceBakery faceBakery = new FaceBakery();
    private final Map<BundleLayout, List<BakedQuad>> cache = new ConcurrentHashMap<>();
    private final TextureAtlasSprite casing;
    private final TextureAtlasSprite neon;
    private final TextureAtlasSprite dashedNeon;

    public ConduitBundleModel(TextureAtlasSprite casing, TextureAtlasSprite neon, TextureAtlasSprite dashedNeon) {
        this.casing = casing;
        this.neon = neon;
        this.dashedNeon = dashedNeon;
    }

    /** O neon tracejado tem pixels transparentes. */
    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data,
            RenderType renderType) {
        BundleLayout layout = data.get(ConduitBundleBlockEntity.LAYOUT);
        // Nenhuma face encosta na borda de um jeito que permita culling: tudo vai no grupo sem lado.
        if (side != null || layout == null) {
            return List.of();
        }
        return cache.computeIfAbsent(layout, this::bake);
    }

    private List<BakedQuad> bake(BundleLayout layout) {
        List<BakedQuad> quads = new ArrayList<>();
        for (int i = 0; i < layout.segments().size(); i++) {
            BundleLayout.Segment segment = layout.segments().get(i);
            ExtraFaceData glow = new ExtraFaceData(segment.conduit().tier().argb(), 15, 15, false);
            boolean dashed = segment.conduit().kind() == ConduitKind.ITEM;
            bakeCore(quads, layout.core(i), segment, glow, dashed);
            for (Direction direction : Direction.values()) {
                if (segment.connects(direction)) {
                    bakeArm(quads, layout.arm(i, direction), direction, glow, dashed);
                }
            }
        }
        return List.copyOf(quads);
    }

    private void bakeCore(List<BakedQuad> quads, BundleLayout.Box core, BundleLayout.Segment segment,
            ExtraFaceData glow, boolean dashed) {
        Vector3f from = new Vector3f(core.minX(), core.minY(), core.minZ());
        Vector3f to = new Vector3f(core.maxX(), core.maxY(), core.maxZ());
        Vector3f center = new Vector3f(from).add(to).div(2);
        for (Direction face : Direction.values()) {
            // A face coberta por um braço nunca é vista.
            if (segment.connects(face)) {
                continue;
            }
            quads.add(casingQuad(from, to, face));
            // Um quadrado no meio da face e, para cada braço ao lado dela, um traço até a borda.
            Vector3f min = new Vector3f(center).sub(NEON_HALF_WIDTH, NEON_HALF_WIDTH, NEON_HALF_WIDTH);
            Vector3f max = new Vector3f(center).add(NEON_HALF_WIDTH, NEON_HALF_WIDTH, NEON_HALF_WIDTH);
            quads.add(neonQuad(min, max, from, to, face, glow, dashed));
            for (Direction towards : Direction.values()) {
                if (towards.getAxis() == face.getAxis() || !segment.connects(towards)) {
                    continue;
                }
                int axis = towards.getAxis().ordinal();
                Vector3f lineMin = new Vector3f(min);
                Vector3f lineMax = new Vector3f(max);
                if (towards.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
                    lineMin.setComponent(axis, max.get(axis));
                    lineMax.setComponent(axis, to.get(axis));
                } else {
                    lineMin.setComponent(axis, from.get(axis));
                    lineMax.setComponent(axis, min.get(axis));
                }
                quads.add(neonQuad(lineMin, lineMax, from, to, face, glow, dashed));
            }
        }
    }

    private void bakeArm(List<BakedQuad> quads, BundleLayout.Box arm, Direction direction, ExtraFaceData glow,
            boolean dashed) {
        Vector3f from = new Vector3f(arm.minX(), arm.minY(), arm.minZ());
        Vector3f to = new Vector3f(arm.maxX(), arm.maxY(), arm.maxZ());
        int axis = direction.getAxis().ordinal();
        for (Direction face : Direction.values()) {
            // As pontas encostam no centro e no vizinho.
            if (face.getAxis() == direction.getAxis()) {
                continue;
            }
            quads.add(casingQuad(from, to, face));
            // Traço no meio da face, no comprimento inteiro do braço.
            Vector3f min = new Vector3f(from).add(to).div(2).sub(NEON_HALF_WIDTH, NEON_HALF_WIDTH, NEON_HALF_WIDTH);
            Vector3f max = new Vector3f(min).add(2 * NEON_HALF_WIDTH, 2 * NEON_HALF_WIDTH, 2 * NEON_HALF_WIDTH);
            min.setComponent(axis, from.get(axis));
            max.setComponent(axis, to.get(axis));
            quads.add(neonQuad(min, max, from, to, face, glow, dashed));
        }
    }

    private BakedQuad casingQuad(Vector3f from, Vector3f to, Direction face) {
        return quad(from, to, face, casing, ExtraFaceData.DEFAULT, true, CASING_UV, 0);
    }

    /**
     * Achata o retângulo contra a face {@code face} da caixa {@code boxFrom}..{@code boxTo}. No neon tracejado
     * o sprite é girado para os traços correrem ao longo do lado maior do retângulo.
     */
    private BakedQuad neonQuad(Vector3f min, Vector3f max, Vector3f boxFrom, Vector3f boxTo, Direction face,
            ExtraFaceData glow, boolean dashed) {
        int normal = face.getAxis().ordinal();
        float plane = face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? boxTo.get(normal) + NEON_LIFT : boxFrom.get(normal) - NEON_LIFT;
        Vector3f from = new Vector3f(min).setComponent(normal, plane);
        Vector3f to = new Vector3f(max).setComponent(normal, plane);
        if (!dashed) {
            return quad(from, to, face, neon, glow, false, CASING_UV, 0);
        }
        // Eixo horizontal da textura em cada face: x em cima, embaixo, norte e sul; z em leste e oeste.
        int textureAxis = face.getAxis() == Direction.Axis.X ? 2 : 0;
        int verticalAxis = 3 - normal - textureAxis;
        float acrossTexture = Math.abs(max.get(textureAxis) - min.get(textureAxis));
        float downTexture = Math.abs(max.get(verticalAxis) - min.get(verticalAxis));
        boolean alongTexture = acrossTexture >= downTexture;
        float length = alongTexture ? acrossTexture : downTexture;
        // As linhas 7 e 8 do sprite têm os traços.
        return quad(from, to, face, dashedNeon, glow, false, new float[] {0, 7, length, 9},
                alongTexture ? 0 : 90);
    }

    private BakedQuad quad(Vector3f from, Vector3f to, Direction face, TextureAtlasSprite sprite, ExtraFaceData data,
            boolean shade, float[] uv, int rotation) {
        BlockElementFace element = new BlockElementFace(null, BlockElementFace.NO_TINT, "",
                new BlockFaceUV(uv, rotation), data, new org.apache.commons.lang3.mutable.MutableObject<>());
        // O bakeQuad altera os vetores que recebe.
        return faceBakery.bakeQuad(new Vector3f(from), new Vector3f(to), element, sprite, face, BlockModelRotation.X0_Y0,
                null, shade);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return casing;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
