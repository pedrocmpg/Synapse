package dev.pedrocmpg.synapse.gametest;

import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlockEntity;
import dev.pedrocmpg.synapse.machine.side.MachineConfig;
import dev.pedrocmpg.synapse.machine.side.MachineFace;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlockEntity;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Faces, auto-eject e redstone das máquinas. Uma máquina colocada pelo teste olha para o norte: a esquerda
 * dela (de quem olha para a frente) é o leste e a direita, o oeste.
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class MachineSideGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    // ---------------------------------------------------------------- modos por face

    /** Os padrões de cada máquina e o que cada modo deixa a capability da face fazer. */
    @GameTest(template = TEMPLATE)
    public static void capabilitiesFollowTheFaceModes(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = place(helper, CENTER, ModBlocks.RESONATOR_CORE.get());
        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT, new ItemStack(Items.DIAMOND, 8));
        ItemStack ingredient = new ItemStack(ModItems.RAW_MATERIALS.values().iterator().next().get());
        for (RelativeSide side : RelativeSide.values()) {
            helper.assertTrue(core.mode(MachineResource.ENERGY, side) == FaceMode.INPUT, "core energy default");
            helper.assertTrue(core.mode(MachineResource.ITEMS, side) == FaceMode.BOTH, "core items default");
        }

        // BOTH: entra e sai. Depois o ciclo: input, output, desligado.
        assertItems(helper, CENTER, Direction.EAST, true, true, ingredient);
        core.cycleMode(MachineResource.ITEMS, RelativeSide.LEFT);
        assertItems(helper, CENTER, Direction.EAST, true, false, ingredient);
        core.cycleMode(MachineResource.ITEMS, RelativeSide.LEFT);
        assertItems(helper, CENTER, Direction.EAST, false, true, ingredient);
        core.cycleMode(MachineResource.ITEMS, RelativeSide.LEFT);
        helper.assertTrue(items(helper, CENTER, Direction.EAST) == null, "disabled face still has items");
        helper.assertTrue(items(helper, CENTER, Direction.WEST) != null, "another face changed");
        helper.assertTrue(items(helper, CENTER, null) != null, "no-side query blocked");
        core.cycleMode(MachineResource.ITEMS, RelativeSide.LEFT);
        helper.assertTrue(core.config().equals(MachineConfig.DEFAULT), "a full cycle is not the default config");

        // A energia do Core só alterna entre input e desligado.
        helper.assertTrue(energy(helper, CENTER, Direction.UP).canReceive(), "core does not receive");
        core.cycleMode(MachineResource.ENERGY, RelativeSide.TOP);
        helper.assertTrue(energy(helper, CENTER, Direction.UP) == null, "disabled face still has energy");
        core.cycleMode(MachineResource.ENERGY, RelativeSide.TOP);
        helper.assertTrue(energy(helper, CENTER, Direction.UP) != null, "did not come back");

        // Geradores: energia em output; o Engram Burner só aceita frascos.
        for (GeneratorType type : GeneratorType.values()) {
            MachineBlockEntity generator = place(helper, new BlockPos(1, 1, 1 + type.ordinal()),
                    ModBlocks.GENERATORS.get(type).get(SynapseTier.SPARKING).get());
            helper.assertTrue(generator.allowedModes(MachineResource.ENERGY)
                    .equals(List.of(FaceMode.OUTPUT, FaceMode.DISABLED)), "generator energy modes " + type);
            helper.assertTrue(generator.allowedModes(MachineResource.ITEMS)
                    .equals(type == GeneratorType.ENGRAM_BURNER ? List.of(FaceMode.INPUT, FaceMode.DISABLED)
                            : List.of()), "generator item modes " + type);
            helper.assertTrue(!generator.canAutoEject(), "generator with auto-eject " + type);
        }
        SimpleGeneratorBlockEntity simple = place(helper, new BlockPos(7, 1, 1), ModBlocks.SIMPLE_GENERATOR.get());
        helper.assertTrue(simple.mode(MachineResource.ITEMS, RelativeSide.FRONT) == FaceMode.BOTH
                && simple.mode(MachineResource.ENERGY, RelativeSide.FRONT) == FaceMode.OUTPUT, "simple defaults");
        helper.succeed();
    }

    /** A configuração é relativa à frente: gira com o bloco, inclusive quando viaja no item. */
    @GameTest(template = TEMPLATE)
    public static void configTurnsWithTheFacing(GameTestHelper helper) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(RelativeSide.FRONT.toWorld(facing) == facing
                    && RelativeSide.BACK.toWorld(facing) == facing.getOpposite(), "front/back of " + facing);
            for (Direction world : Direction.values()) {
                helper.assertTrue(RelativeSide.of(facing, world).toWorld(facing) == world, "round trip " + world);
            }
        }

        SimpleGeneratorBlockEntity north = place(helper, CENTER, ModBlocks.SIMPLE_GENERATOR.get());
        north.cycleMode(MachineResource.ENERGY, RelativeSide.FRONT);
        helper.assertTrue(energy(helper, CENTER, Direction.NORTH) == null
                && energy(helper, CENTER, Direction.EAST) != null, "front of a north machine");

        ItemStack carried = north.wrenchItems().getFirst();
        BlockPos other = CENTER.west(2);
        helper.setBlock(other, ModBlocks.SIMPLE_GENERATOR.get().defaultBlockState()
                .setValue(MachineBlock.FACING, Direction.EAST));
        SimpleGeneratorBlockEntity east = helper.getBlockEntity(other);
        east.applyComponentsFromItemStack(carried);
        helper.assertTrue(energy(helper, other, Direction.EAST) == null
                && energy(helper, other, Direction.NORTH) != null, "the config did not turn with the block");
        helper.succeed();
    }

    /** Wrench e silk touch guardam a configuração; uma máquina sem mudanças não ganha o componente. */
    @GameTest(template = TEMPLATE)
    public static void wrenchAndSilkTouchKeepTheConfig(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = place(helper, CENTER, ModBlocks.RESONATOR_CORE.get());
        helper.assertTrue(!core.wrenchItems().getFirst().has(ModDataComponents.MACHINE_CONFIG.get()),
                "an untouched machine got the component");

        core.cycleMode(MachineResource.ITEMS, RelativeSide.BACK);
        core.toggleAutoEject(RelativeSide.TOP);
        core.cycleRedstone();
        MachineConfig config = core.config();
        helper.assertTrue(!config.equals(MachineConfig.DEFAULT), "setup");
        helper.assertTrue(config.equals(core.wrenchItems().getFirst().get(ModDataComponents.MACHINE_CONFIG.get())),
                "the wrench lost the config");

        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        helper.assertTrue(config.equals(drop(helper, core, silk).get(ModDataComponents.MACHINE_CONFIG.get())),
                "silk touch lost the config");
        helper.assertTrue(!drop(helper, core, new ItemStack(Items.IRON_PICKAXE))
                .has(ModDataComponents.MACHINE_CONFIG.get()), "kept without silk touch");

        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(core.getBlockPos(), core.getBlockState(),
                core.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof ResonatorCoreBlockEntity copy && copy.config().equals(config),
                "lost on save/load");

        // O que vai para o cliente, inclusive a volta ao padrão.
        ResonatorCoreBlockEntity client = new ResonatorCoreBlockEntity(core.getBlockPos(), core.getBlockState());
        client.handleUpdateTag(core.getUpdateTag(registries), registries);
        helper.assertTrue(client.config().equals(config), "update tag");
        core.setConfig(MachineConfig.DEFAULT);
        client.handleUpdateTag(core.getUpdateTag(registries), registries);
        helper.assertTrue(client.config().equals(MachineConfig.DEFAULT), "reset not sent to the client");
        helper.succeed();
    }

    /** Uma face desligada não empurra energia e o axon solta o braço. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void disabledFaceStopsEnergyAndDropsTheArm(GameTestHelper helper) {
        SimpleGeneratorBlockEntity generator = place(helper, CENTER, ModBlocks.SIMPLE_GENERATOR.get());
        generator.getEnergyStorage().setEnergy(Integer.MAX_VALUE);
        IEnergyStorage west = TestEnergyBlocks.bigSink(helper, CENTER.west());
        helper.setBlock(CENTER.east(), ModBlocks.CONDUIT_BUNDLE.get());
        ConduitBundleBlockEntity bundle = helper.getBlockEntity(CENTER.east());
        bundle.add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
        IEnergyStorage beyond = TestEnergyBlocks.bigSink(helper, CENTER.east(2));
        int[] before = new int[2];

        helper.runAtTickTime(10, () -> {
            helper.assertTrue(west.getEnergyStored() > 0 && beyond.getEnergyStored() > 0, "setup");
            helper.assertTrue(bundle.layout().segments().getFirst().connects(Direction.WEST), "no arm");
            generator.cycleMode(MachineResource.ENERGY, RelativeSide.LEFT);
        });
        helper.runAtTickTime(15, () -> {
            before[0] = beyond.getEnergyStored();
            before[1] = west.getEnergyStored();
        });
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(beyond.getEnergyStored() == before[0], "energy through a disabled face");
            helper.assertTrue(west.getEnergyStored() > before[1], "the other face stopped");
            helper.assertTrue(!bundle.layout().segments().getFirst().connects(Direction.WEST), "arm still there");
            generator.cycleMode(MachineResource.ENERGY, RelativeSide.LEFT);
        });
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(beyond.getEnergyStored() > before[0], "did not resume");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- auto-eject

    /** Só pela face ligada e que entrega, no ritmo da config; combustível não sai, o balde vazio sim. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void autoEjectPushesResultsAtTheConfiguredRate(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = place(helper, CENTER, ModBlocks.RESONATOR_CORE.get());
        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT, new ItemStack(Items.DIAMOND, 64));
        Container left = chest(helper, CENTER.east());
        Container right = chest(helper, CENTER.west());

        SimpleGeneratorBlockEntity simple = place(helper, new BlockPos(1, 1, 1), ModBlocks.SIMPLE_GENERATOR.get());
        // Cheio: o gerador não queima o carvão do teste.
        simple.getEnergyStorage().setEnergy(Integer.MAX_VALUE);
        Container buckets = chest(helper, new BlockPos(2, 1, 1));
        simple.getInventory().setStackInSlot(SimpleGeneratorBlockEntity.FUEL_SLOT, new ItemStack(Items.COAL, 5));
        simple.toggleAutoEject(RelativeSide.LEFT);

        int rate = SynapseConfig.AUTO_EJECT_PER_TICK.get();
        int[] before = new int[1];
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(count(left) == 0 && count(right) == 0, "ejected without auto-eject");
            helper.assertTrue(count(buckets) == 0, "fuel ejected");
            simple.getInventory().setStackInSlot(SimpleGeneratorBlockEntity.FUEL_SLOT, new ItemStack(Items.BUCKET));
            core.toggleAutoEject(RelativeSide.LEFT);
        });
        helper.runAtTickTime(7, () -> before[0] = count(left));
        helper.runAtTickTime(12, () -> {
            helper.assertTrue(count(left) - before[0] == 5 * rate, "ejected " + (count(left) - before[0]));
            helper.assertTrue(count(right) == 0, "ejected through the wrong face");
            helper.assertTrue(count(left) + core.getInventory()
                    .getStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT).getCount() == 64, "items lost");
            helper.assertTrue(count(buckets) == 1, "empty bucket not ejected");
            // Numa face de input o auto-eject não faz nada.
            core.cycleMode(MachineResource.ITEMS, RelativeSide.LEFT);
            before[0] = count(left);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(left) == before[0], "an input face ejected");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- redstone

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void redstoneModesControlGeneration(GameTestHelper helper) {
        SimpleGeneratorBlockEntity generator = place(helper, CENTER, ModBlocks.SIMPLE_GENERATOR.get());
        generator.getInventory().setStackInSlot(SimpleGeneratorBlockEntity.FUEL_SLOT, new ItemStack(Items.COAL, 5));
        redstone(generator, RedstoneMode.ON);
        int[] seen = new int[1];
        IEnergyStorage[] sink = new IEnergyStorage[1];

        helper.runAtTickTime(5, () -> {
            helper.assertTrue(stored(generator) == 0 && fuel(generator) == 5, "ON worked without a signal");
            helper.assertTrue(!lit(helper), "lit while paused");
            helper.setBlock(CENTER.north(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(stored(generator) > 0 && lit(helper), "ON did not work with a signal");
            redstone(generator, RedstoneMode.OFF);
        });
        helper.runAtTickTime(12, () -> {
            seen[0] = stored(generator);
            helper.assertTrue(!lit(helper), "OFF lit with a signal");
        });
        helper.runAtTickTime(17, () -> {
            helper.assertTrue(stored(generator) == seen[0], "OFF worked with a signal");
            // Parado pela redstone, o que já está guardado continua saindo.
            sink[0] = TestEnergyBlocks.bigSink(helper, CENTER.south());
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(sink[0].getEnergyStored() > 0, "stored energy stuck while paused");
            TestEnergyBlocks.remove(helper, CENTER.south());
            helper.setBlock(CENTER.north(), Blocks.AIR);
        });
        helper.runAtTickTime(22, () -> seen[0] = stored(generator));
        helper.runAtTickTime(27, () -> {
            helper.assertTrue(stored(generator) > seen[0], "OFF did not work without a signal");
            redstone(generator, RedstoneMode.NEVER);
        });
        helper.runAtTickTime(29, () -> seen[0] = stored(generator));
        helper.runAtTickTime(34, () -> {
            helper.assertTrue(stored(generator) == seen[0], "NEVER worked");
            redstone(generator, RedstoneMode.ALWAYS);
        });
        helper.runAtTickTime(39, () -> {
            helper.assertTrue(stored(generator) > seen[0], "ALWAYS did not work");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- menu

    /** Os botões da aba editam a máquina e os dados do menu mostram o resultado. */
    @GameTest(template = TEMPLATE)
    public static void menuButtonsEditTheMachine(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = place(helper, CENTER, ModBlocks.RESONATOR_CORE.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = (MachineMenu) core.createMenu(1, player.getInventory(), player);

        helper.assertTrue(menu.hasResource(MachineResource.ITEMS) && menu.hasResource(MachineResource.ENERGY)
                && menu.canAutoEject(), "resources");
        menu.clickMenuButton(player, MachineMenu.modeButton(MachineResource.ITEMS, RelativeSide.BOTTOM));
        menu.clickMenuButton(player, MachineMenu.modeButton(MachineResource.ENERGY, RelativeSide.BACK));
        menu.clickMenuButton(player, MachineMenu.ejectButton(RelativeSide.RIGHT));
        menu.clickMenuButton(player, MachineMenu.REDSTONE_BUTTON);
        helper.assertTrue(menu.mode(MachineResource.ITEMS, RelativeSide.BOTTOM) == FaceMode.INPUT
                && core.mode(MachineResource.ITEMS, RelativeSide.BOTTOM) == FaceMode.INPUT, "items button");
        helper.assertTrue(menu.mode(MachineResource.ENERGY, RelativeSide.BACK) == FaceMode.DISABLED, "energy button");
        helper.assertTrue(menu.autoEject(RelativeSide.RIGHT) && !menu.autoEject(RelativeSide.LEFT), "eject button");
        helper.assertTrue(menu.redstone() == RedstoneMode.ON, "redstone button");
        helper.assertTrue(!menu.clickMenuButton(player, MachineMenu.REDSTONE_BUTTON + 1), "unknown button");

        MachineBlockEntity siphon = place(helper, CENTER.east(2),
                ModBlocks.GENERATORS.get(GeneratorType.NERVE_SIPHON).get(SynapseTier.SPARKING).get());
        MachineMenu energyOnly = (MachineMenu) siphon.createMenu(2, player.getInventory(), player);
        helper.assertTrue(energyOnly.hasResource(MachineResource.ENERGY)
                && !energyOnly.hasResource(MachineResource.ITEMS) && !energyOnly.canAutoEject(), "siphon resources");
        helper.succeed();
    }

    // ---------------------------------------------------------------- utilidades

    private static <T extends BlockEntity> T place(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos);
    }

    private static Container chest(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, Blocks.CHEST) instanceof Container container ? container : null;
    }

    private static int count(Container container) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            total += container.getItem(i).getCount();
        }
        return total;
    }

    private static IItemHandler items(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), side);
    }

    private static IEnergyStorage energy(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
    }

    /** Se a face deixa inserir o ingrediente e retirar da saída (sempre simulado). */
    private static void assertItems(GameTestHelper helper, BlockPos pos, Direction side, boolean inserts,
            boolean extracts, ItemStack ingredient) {
        IItemHandler handler = items(helper, pos, side);
        boolean inserted = handler.insertItem(ResonatorCoreBlockEntity.BASE_SLOT, ingredient, true).isEmpty();
        boolean extracted = !handler.extractItem(ResonatorCoreBlockEntity.OUTPUT_SLOT, 1, true).isEmpty();
        helper.assertTrue(inserted == inserts && extracted == extracts,
                side + ": inserts " + inserted + ", extracts " + extracted);
    }

    private static ItemStack drop(GameTestHelper helper, BlockEntity machine, ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(machine.getBlockState(), helper.getLevel(), machine.getBlockPos(),
                machine, null, tool);
        helper.assertTrue(drops.size() == 1, "drops: " + drops);
        return drops.getFirst();
    }

    private static void redstone(MachineBlockEntity machine, RedstoneMode mode) {
        machine.setConfig(machine.config().withRedstone(mode));
    }

    private static int stored(MachineBlockEntity machine) {
        return machine.getEnergyStorage().getEnergyStored();
    }

    private static int fuel(SimpleGeneratorBlockEntity generator) {
        return generator.getInventory().getStackInSlot(SimpleGeneratorBlockEntity.FUEL_SLOT).getCount();
    }

    private static boolean lit(GameTestHelper helper) {
        return helper.getBlockState(CENTER).getValue(MachineBlock.LIT);
    }
}
