package dev.pedrocmpg.synapse.conduit.bundle;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import dev.pedrocmpg.synapse.conduit.ConduitItem;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * O que um bundle mostra: cada conduit e as faces em que ele tem um braço. A mesma geometria serve ao
 * modelo e à caixa de seleção. Medidas em pixels (0 a 16).
 */
public record BundleLayout(List<Segment> segments) {
    /** Espessura do tubo de um conduit. */
    public static final float TUBE = 4;

    private static final Map<BundleLayout, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    /** @param connections um bit por {@link Direction}, na ordem do ordinal */
    public record Segment(ConduitItem conduit, int connections) {
        public boolean connects(Direction direction) {
            return (connections & 1 << direction.ordinal()) != 0;
        }
    }

    /** Um conduit do bundle e uma face dele. */
    public record Target(ConduitItem conduit, Direction side) {}

    public record Box(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        boolean contains(Vec3 point) {
            double margin = 0.01;
            return point.x >= minX - margin && point.x <= maxX + margin && point.y >= minY - margin
                    && point.y <= maxY + margin && point.z >= minZ - margin && point.z <= maxZ + margin;
        }

        VoxelShape shape() {
            return Block.box(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }

    /** Cubo central do conduit de índice {@code index}. */
    public Box core(int index) {
        float min = 8 + offset(index) - TUBE / 2;
        float max = min + TUBE;
        return new Box(min, min, min, max, max, max);
    }

    /** Braço do cubo central até a borda do bloco, na direção dada. */
    public Box arm(int index, Direction direction) {
        Box core = core(index);
        return switch (direction) {
            case DOWN -> new Box(core.minX, 0, core.minZ, core.maxX, core.minY, core.maxZ);
            case UP -> new Box(core.minX, core.maxY, core.minZ, core.maxX, 16, core.maxZ);
            case NORTH -> new Box(core.minX, core.minY, 0, core.maxX, core.maxY, core.minZ);
            case SOUTH -> new Box(core.minX, core.minY, core.maxZ, core.maxX, core.maxY, 16);
            case WEST -> new Box(0, core.minY, core.minZ, core.minX, core.maxY, core.maxZ);
            case EAST -> new Box(core.maxX, core.minY, core.minZ, 16, core.maxY, core.maxZ);
        };
    }

    /**
     * O que um clique acertou: um braço vale pela face para onde ele vai; o centro, pela face clicada (é assim
     * que se configura uma face sem braço).
     *
     * @param point posição do clique dentro do bloco, em pixels
     */
    public Optional<Target> targetAt(Vec3 point, Direction clickedFace) {
        for (int i = 0; i < segments.size(); i++) {
            for (Direction direction : Direction.values()) {
                if (segments.get(i).connects(direction) && arm(i, direction).contains(point)) {
                    return Optional.of(new Target(segments.get(i).conduit(), direction));
                }
            }
        }
        for (int i = 0; i < segments.size(); i++) {
            if (core(i).contains(point)) {
                return Optional.of(new Target(segments.get(i).conduit(), clickedFace));
            }
        }
        return Optional.empty();
    }

    public VoxelShape shape() {
        return SHAPES.computeIfAbsent(this, BundleLayout::buildShape);
    }

    private VoxelShape buildShape() {
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < segments.size(); i++) {
            shape = Shapes.or(shape, core(i).shape());
            for (Direction direction : Direction.values()) {
                if (segments.get(i).connects(direction)) {
                    shape = Shapes.or(shape, arm(i, direction).shape());
                }
            }
        }
        return shape;
    }

    // Os conduits se espalham na diagonal do bloco, para não se sobreporem em nenhum dos três eixos.
    // Um conduit sozinho fica no centro.
    private float offset(int index) {
        int count = segments.size();
        return count < 2 ? 0 : (index - (count - 1) / 2.0F) * Math.min(TUBE, (16 - TUBE) / (count - 1));
    }
}
