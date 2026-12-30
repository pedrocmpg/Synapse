package dev.pedrocmpg.synapse.machine.processing;

/** O que a máquina está fazendo, para a GUI. Com vários slots paralelos vale o de maior ordem. */
public enum ProcessingStatus {
    IDLE,
    OUTPUT_FULL,
    REDSTONE_OFF,
    NO_ENERGY,
    WORKING,
    /** Desligada pelo Hyperexcitation, até se recuperar. */
    SHUTDOWN
}
