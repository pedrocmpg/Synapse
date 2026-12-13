package dev.pedrocmpg.synapse.client;

import dev.pedrocmpg.synapse.conduit.FaceMode;

/** As cores dos modos de face, iguais na GUI da máquina e no mundo. */
final class FaceColors {
    private FaceColors() {}

    static int rgb(FaceMode mode) {
        return switch (mode) {
            case INPUT -> 0x3A7BFF;
            case OUTPUT -> 0xFF9020;
            case BOTH -> 0x3DBE5A;
            case DISABLED -> 0x6A6E78;
        };
    }
}
