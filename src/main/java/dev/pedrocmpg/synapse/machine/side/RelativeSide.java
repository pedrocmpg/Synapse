package dev.pedrocmpg.synapse.machine.side;

import com.mojang.serialization.Codec;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * Face de uma máquina em relação à frente dela. Esquerda e direita são as de quem olha para a frente.
 * A configuração é guardada nestas faces, então gira junto com o bloco.
 */
public enum RelativeSide implements StringRepresentable {
    FRONT("front"),
    BACK("back"),
    LEFT("left"),
    RIGHT("right"),
    TOP("top"),
    BOTTOM("bottom");

    public static final Codec<RelativeSide> CODEC = StringRepresentable.fromEnum(RelativeSide::values);

    private final String name;

    RelativeSide(String name) {
        this.name = name;
    }

    /** A direção do mundo desta face numa máquina virada para {@code facing} (sempre horizontal). */
    public Direction toWorld(Direction facing) {
        return switch (this) {
            case FRONT -> facing;
            case BACK -> facing.getOpposite();
            case LEFT -> facing.getClockWise();
            case RIGHT -> facing.getCounterClockWise();
            case TOP -> Direction.UP;
            case BOTTOM -> Direction.DOWN;
        };
    }

    public static RelativeSide of(Direction facing, Direction world) {
        for (RelativeSide side : values()) {
            if (side.toWorld(facing) == world) {
                return side;
            }
        }
        throw new IllegalArgumentException("facing " + facing);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
