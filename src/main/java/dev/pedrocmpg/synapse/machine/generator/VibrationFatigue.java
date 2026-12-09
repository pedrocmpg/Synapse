package dev.pedrocmpg.synapse.machine.generator;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;

/**
 * Lembra por um tempo de onde vieram as vibrações: a mesma posição repetida rende cada vez menos. Não é
 * salvo, então recarregar o mundo zera a memória.
 */
final class VibrationFatigue {
    private final Map<BlockPos, Deque<Long>> recent = new HashMap<>();

    /** Registra uma vibração e devolve quantas outras vieram da mesma posição dentro de {@code memory} ticks. */
    int register(BlockPos origin, long now, int memory) {
        // Limpa tudo o que venceu, para o mapa não crescer para sempre.
        recent.values().removeIf(times -> {
            while (!times.isEmpty() && now - times.peekFirst() >= memory) {
                times.removeFirst();
            }
            return times.isEmpty();
        });
        Deque<Long> times = recent.computeIfAbsent(origin.immutable(), key -> new ArrayDeque<>());
        int before = times.size();
        times.addLast(now);
        return before;
    }
}
