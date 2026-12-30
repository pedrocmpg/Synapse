package dev.pedrocmpg.synapse.gametest;

import java.util.List;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.energy.EnergyNetwork;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bundle e Sparking Energy Axon, usando blocos do Mekanism como consumidores e fontes (só pelo ID de
 * registro). O limite é sempre o do axon Sparking (1.000 FE/t por conexão); a curva dos axons
 * fica em {@code TierGameTests}.
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class EnergyConduitGameTests {
    private static final String TEMPLATE = "empty_9x4x9";

    /** Gerador, dois axons, Energy Cube e Energized Smelter; depois quebra e recoloca o axon do meio. */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void generatorFeedsMekanismMachines(GameTestHelper helper) {
        SimpleGeneratorBlockEntity generator = fullGenerator(helper, new BlockPos(1, 1, 1));
        placeAxon(helper, new BlockPos(2, 1, 1));
        placeAxon(helper, new BlockPos(3, 1, 1));
        BlockPos cube = new BlockPos(4, 1, 1);
        placeMekanism(helper, cube, "basic_energy_cube");
        BlockPos smelter = new BlockPos(2, 1, 2);
        placeMekanism(helper, smelter, "energized_smelter");

        int[] before = new int[2];
        helper.runAtTickTime(10, () -> {
            before[0] = stored(helper, cube, Direction.WEST);
            before[1] = generator.getEnergyStorage().getEnergyStored();
        });
        helper.runAtTickTime(20, () -> {
            int gained = stored(helper, cube, Direction.WEST) - before[0];
            int spent = before[1] - generator.getEnergyStorage().getEnergyStored();
            helper.assertTrue(stored(helper, cube, Direction.WEST) > 0, "cube received nothing");
            helper.assertTrue(stored(helper, smelter, Direction.NORTH) > 0, "smelter received nothing");
            helper.assertTrue(gained <= 10_000 && spent <= 10_000,
                    "more than the axon limit (1000 FE/t): gained " + gained + ", spent " + spent);
            helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
        });
        helper.runAtTickTime(25, () -> before[0] = stored(helper, cube, Direction.WEST));
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(stored(helper, cube, Direction.WEST) == before[0], "energy crossed a broken line");
            placeAxon(helper, new BlockPos(3, 1, 1));
        });
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(stored(helper, cube, Direction.WEST) > before[0], "flow did not resume");
            helper.succeed();
        });
    }

    /**
     * O gerador não tem limite próprio. Pelo axon, o empurrado e o puxado juntos passam na velocidade dele; um
     * vizinho encostado leva o buffer inteiro num tick.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void onlyTheAxonLimitsTheGenerator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 2);
        SimpleGeneratorBlockEntity generator = fullGenerator(helper, pos);
        placeAxon(helper, pos.east());
        IEnergyStorage east = TestEnergyBlocks.bigSink(helper, pos.east(2));

        int[] before = new int[2];
        helper.runAtTickTime(10, () -> {
            before[0] = generator.getEnergyStorage().getEnergyStored();
            before[1] = east.getEnergyStored();
        });
        helper.runAtTickTime(30, () -> {
            int expected = 20 * SynapseConfig.energyAxonRate(SynapseTier.SPARKING);
            helper.assertTrue(east.getEnergyStored() - before[1] == expected,
                    "through the axon: " + (east.getEnergyStored() - before[1]));
            helper.assertTrue(before[0] - generator.getEnergyStorage().getEnergyStored() == expected, "spent");

            generator.getEnergyStorage().setEnergy(Integer.MAX_VALUE);
            before[0] = generator.getEnergyStorage().getEnergyStored();
            before[1] = east.getEnergyStored();
            IEnergyStorage west = TestEnergyBlocks.bigSink(helper, pos.west());
            generator.serverTick(helper.getLevel(), generator.getBlockPos(), generator.getBlockState());
            helper.assertTrue(generator.getEnergyStorage().getEnergyStored() == 0
                    && west.getEnergyStored() + east.getEnergyStored() - before[1] == before[0]
                    && west.getEnergyStored() >= before[0] / 2, "pushed only " + west.getEnergyStored());
            helper.succeed();
        });
    }

    /** Uma fonte e três cubos: divisão igual. Depois, duas fontes e dois cubos: as duas entradas somam. */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void splitsEvenlyAndLimitsEachConnection(GameTestHelper helper) {
        fullGenerator(helper, new BlockPos(1, 1, 5));
        BlockPos[] cubes = new BlockPos[3];
        for (int i = 0; i < cubes.length; i++) {
            BlockPos axon = new BlockPos(2 + i, 1, 5);
            placeAxon(helper, axon);
            // Em cima do axon: a face da frente do cubo (norte) é só saída.
            cubes[i] = axon.above();
            placeMekanism(helper, cubes[i], "basic_energy_cube");
        }

        int[] before = new int[3];
        helper.runAtTickTime(10, () -> {
            for (int i = 0; i < cubes.length; i++) {
                before[i] = stored(helper, cubes[i], Direction.WEST);
            }
        });
        helper.runAtTickTime(20, () -> {
            int[] gained = new int[3];
            for (int i = 0; i < cubes.length; i++) {
                gained[i] = stored(helper, cubes[i], Direction.WEST) - before[i];
            }
            helper.assertTrue(Math.abs(gained[0] - gained[1]) <= 100 && Math.abs(gained[1] - gained[2]) <= 100
                            && gained[0] > 2500 && gained[0] + gained[1] + gained[2] <= 10_000,
                    "uneven split: " + gained[0] + " " + gained[1] + " " + gained[2]);
            helper.setBlock(cubes[2], Blocks.AIR);
            fullGenerator(helper, new BlockPos(3, 1, 4));
        });
        helper.runAtTickTime(25, () -> {
            before[0] = stored(helper, cubes[0], Direction.WEST);
            before[1] = stored(helper, cubes[1], Direction.WEST);
        });
        helper.runAtTickTime(35, () -> {
            int first = stored(helper, cubes[0], Direction.WEST) - before[0];
            int second = stored(helper, cubes[1], Direction.WEST) - before[1];
            // Dois geradores por axons diferentes: 1000 FE/t de cada um, e no máximo isso por saída.
            helper.assertTrue(first + second > 18_000 && first <= 10_000 && second <= 10_000,
                    "expected up to 2000 FE/t, got in 10 ticks: " + first + " " + second);
            helper.succeed();
        });
    }

    /** A saída de um cubo alimenta outro pelo axon; NBT e drops do bundle. */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void cubeOutputSaveAndDrops(GameTestHelper helper) {
        BlockPos source = new BlockPos(6, 1, 3);
        placeMekanism(helper, source, "basic_energy_cube");
        IEnergyStorage sourceInput = energy(helper, source, Direction.WEST);
        for (int i = 0; i < 100; i++) {
            sourceInput.receiveEnergy(1_000_000, false);
        }
        // Ao norte do cubo, ou seja, na face da frente (a de saída).
        BlockPos axon = source.north();
        placeAxon(helper, axon);
        BlockPos target = axon.east();
        placeMekanism(helper, target, "basic_energy_cube");

        ConduitBundleBlockEntity bundle = (ConduitBundleBlockEntity) helper.getBlockEntity(axon);
        helper.assertTrue(!bundle.canAdd(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get()), "accepted the same kind twice");

        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(bundle.getBlockPos(), bundle.getBlockState(),
                bundle.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof ConduitBundleBlockEntity copy
                        && copy.conduit(ConduitKind.ENERGY) == ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get(),
                "conduit lost on save/load");

        var drops = Block.getDrops(bundle.getBlockState(), helper.getLevel(), bundle.getBlockPos(), bundle);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get()),
                "wrong drops: " + drops);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(stored(helper, target, Direction.WEST) > 0, "cube output did not reach the other cube");
            helper.succeed();
        });
    }

    /** Colocação pelo item, como um jogador, e água encostada. */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void itemPlacesBundlesThatSurviveWater(GameTestHelper helper) {
        BlockPos floor = new BlockPos(7, 1, 7);
        helper.setBlock(floor, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get(), 8);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        BlockPos first = floor.above();
        useOnTop(helper, player, stack, floor);
        helper.assertTrue(helper.getBlockEntity(first) instanceof ConduitBundleBlockEntity bundle
                        && bundle.conduit(ConduitKind.ENERGY) != null && stack.getCount() == 7,
                "item did not place a bundle with its conduit");
        useOnTop(helper, player, stack, first);
        helper.assertTrue(helper.getBlockEntity(first.above()) instanceof ConduitBundleBlockEntity
                && stack.getCount() == 6, "using on a bundle did not place the next one");
        useOnTop(helper, player, stack, floor);
        helper.assertTrue(stack.getCount() == 6, "consumed an item without placing anything");

        helper.setBlock(first.west(), Blocks.WATER);
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(helper.getBlockState(first).is(ModBlocks.CONDUIT_BUNDLE.get()),
                    "water washed the bundle away");
            helper.succeed();
        });
    }

    /** A rede guarda a lista de conexões e só a refaz quando um vizinho ou um bundle muda. */
    // Batch próprio: a lista de conexões é da rede, e um axon colocado por outro teste ao lado recriaria a rede.
    @GameTest(template = TEMPLATE, timeoutTicks = 200, batch = "connectionList")
    public static void connectionListIsCachedUntilSomethingChanges(GameTestHelper helper) {
        BlockPos axon = new BlockPos(2, 1, 2);
        placeAxon(helper, axon);
        placeAxon(helper, axon.east());
        BlockPos cube = axon.above();

        List<?>[] seen = new List<?>[1];
        helper.runAtTickTime(5, () -> {
            seen[0] = connections(helper, axon);
            helper.assertTrue(seen[0].isEmpty(), "connections without neighbours: " + seen[0]);
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(connections(helper, axon) == seen[0], "list rebuilt without any change");
            placeMekanism(helper, cube, "basic_energy_cube");
        });
        helper.runAtTickTime(15, () -> {
            seen[0] = connections(helper, axon);
            helper.assertTrue(seen[0].size() == 1, "new neighbour not listed: " + seen[0]);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(connections(helper, axon) == seen[0], "list rebuilt without any change");
            helper.setBlock(cube, Blocks.AIR);
        });
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(connections(helper, axon).isEmpty(), "removed neighbour still listed");
            placeMekanism(helper, axon.east().above(), "basic_energy_cube");
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(connections(helper, axon).size() == 1, "neighbour of the other bundle not listed");
            helper.setBlock(axon.east(), Blocks.AIR);
        });
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(connections(helper, axon).isEmpty(), "broken bundle still listed");
            helper.succeed();
        });
    }

    private static List<EnergyNetwork.Connection> connections(GameTestHelper helper, BlockPos pos) {
        return ((EnergyNetwork) ConduitNetworkManager.get(helper.getLevel())
                .networkAt(ConduitKind.ENERGY, helper.absolutePos(pos))).connections();
    }

    private static void placeAxon(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get());
        ((ConduitBundleBlockEntity) helper.getBlockEntity(pos)).add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
    }

    private static SimpleGeneratorBlockEntity fullGenerator(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.SIMPLE_GENERATOR.get());
        SimpleGeneratorBlockEntity generator = (SimpleGeneratorBlockEntity) helper.getBlockEntity(pos);
        generator.getEnergyStorage().setEnergy(Integer.MAX_VALUE);
        return generator;
    }

    private static void placeMekanism(GameTestHelper helper, BlockPos pos, String name) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mekanism", name));
        helper.assertTrue(block != Blocks.AIR, "Mekanism is not loaded: mekanism:" + name);
        helper.setBlock(pos, block);
        // O Mekanism só configura os lados pelos componentes do item, como na colocação por um jogador.
        // Sem isto, todas as faces devolvem capability nula.
        BlockEntity blockEntity = helper.getBlockEntity(pos);
        blockEntity.applyComponentsFromItemStack(new ItemStack(block));
        blockEntity.invalidateCapabilities();
    }

    private static IEnergyStorage energy(GameTestHelper helper, BlockPos pos, Direction side) {
        IEnergyStorage storage = helper.getLevel()
                .getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
        helper.assertTrue(storage != null, "no energy capability at " + pos + " " + side);
        return storage;
    }

    private static int stored(GameTestHelper helper, BlockPos pos, Direction side) {
        return energy(helper, pos, side).getEnergyStored();
    }

    private static void useOnTop(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(
                Vec3.atCenterOf(absolute).relative(Direction.UP, 0.5), Direction.UP, absolute, false)));
    }
}
