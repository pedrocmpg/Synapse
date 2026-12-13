package dev.pedrocmpg.synapse.gametest;

import java.util.HashMap;
import java.util.Map;

import dev.pedrocmpg.synapse.Synapse;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * Fontes, consumidores e baterias passivos (que não empurram nem puxam sozinhos) para os testes. São
 * lodestones; só têm energia as posições que um teste registrar aqui.
 */
@EventBusSubscriber(modid = Synapse.MODID)
public final class TestEnergyBlocks {
    private static final Map<BlockPos, EnergyStorage> STORAGES = new HashMap<>();
    private static final int CAPACITY = 100_000;

    private TestEnergyBlocks() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) -> STORAGES.get(pos), Blocks.LODESTONE);
    }

    /** Só fornece. */
    static EnergyStorage source(GameTestHelper helper, BlockPos pos, int energy) {
        return place(helper, pos, new EnergyStorage(CAPACITY, 0, CAPACITY, energy));
    }

    /** Só fornece, sem limite por transferência: serve para medir o limite do conduit. */
    static EnergyStorage bigSource(GameTestHelper helper, BlockPos pos, int energy) {
        return place(helper, pos, new EnergyStorage(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, energy));
    }

    /** Só recebe. */
    static EnergyStorage sink(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, new EnergyStorage(CAPACITY, CAPACITY, 0, 0));
    }

    /** Só recebe, sem limite por transferência nem de capacidade. */
    static EnergyStorage bigSink(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, new EnergyStorage(Integer.MAX_VALUE, Integer.MAX_VALUE, 0, 0));
    }

    /** Recebe e fornece. */
    static EnergyStorage battery(GameTestHelper helper, BlockPos pos, int energy) {
        return place(helper, pos, new EnergyStorage(CAPACITY, CAPACITY, CAPACITY, energy));
    }

    static void remove(GameTestHelper helper, BlockPos pos) {
        STORAGES.remove(helper.absolutePos(pos));
        helper.setBlock(pos, Blocks.AIR);
        // Sem block entity, quem fornece a capability é que precisa avisar.
        helper.getLevel().invalidateCapabilities(helper.absolutePos(pos));
    }

    private static EnergyStorage place(GameTestHelper helper, BlockPos pos, EnergyStorage storage) {
        BlockPos absolute = helper.absolutePos(pos);
        STORAGES.put(absolute, storage);
        helper.setBlock(pos, Blocks.LODESTONE);
        helper.getLevel().invalidateCapabilities(absolute);
        return storage;
    }
}
