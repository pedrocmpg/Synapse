package dev.pedrocmpg.synapse.gametest;

import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.resonance.ChamberStatus;
import dev.pedrocmpg.synapse.resonance.ChamberStructure;
import dev.pedrocmpg.synapse.resonance.ResonancePylonBlock;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlockEntity;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Resonance Chamber: estrutura, tier efetivo, receitas, energia, automação e crafting. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ResonanceGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos CORE = new BlockPos(4, 1, 4);

    /** Usa os ticks do próprio servidor, então também prova que os pilares avisam o Core. */
    @GameTest(template = TEMPLATE)
    public static void structureFormsAndBreaks(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.SPARKING);
        BlockPos missing = ChamberStructure.column(CORE, Direction.EAST).get(2);
        helper.setBlock(missing, Blocks.AIR);

        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(core.status() == ChamberStatus.INCOMPLETE, "formed with 11 pylons");
                    helper.assertTrue(core.structure().tier() == null, "tier without the structure");
                    helper.assertTrue(core.structure().columns().get(1).missing() == 1, "east column not reported");
                    helper.setBlock(missing, pylon(SynapseTier.SPARKING));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(core.structure().tier() == SynapseTier.SPARKING, "did not form");
                    helper.setBlock(missing, Blocks.AIR);
                    helper.setBlock(ChamberStructure.column(CORE, Direction.EAST).get(1), Blocks.STONE);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(core.status() == ChamberStatus.INCOMPLETE, "still formed after breaking");
                    helper.assertTrue(core.structure().columns().get(1).missing() == 2, "expected 2 missing");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void lowestPylonSetsTheTier(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.CASCADING);
        tick(helper, core);
        helper.assertTrue(core.structure().tier() == SynapseTier.CASCADING, "not cascading");
        helper.assertTrue(core.structure().limitingSides().isEmpty(), "nothing should limit");

        helper.setBlock(ChamberStructure.column(CORE, Direction.WEST).get(1), pylon(SynapseTier.PULSING));
        helper.setBlock(ChamberStructure.column(CORE, Direction.NORTH).get(0), pylon(SynapseTier.SURGING));
        tick(helper, core);
        helper.assertTrue(core.structure().tier() == SynapseTier.PULSING, "effective " + core.structure().tier());
        helper.assertTrue(core.structure().limitingSides().equals(List.of(Direction.WEST)),
                "limiting " + core.structure().limitingSides());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void everyTierResonatesInItsTime(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        SynapseTier previous = null;
        for (SynapseOre ore : SynapseOre.values()) {
            SynapseTier tier = ore.tier();
            build(helper, tier);
            load(core, ore, previous);
            int ticks = SynapseConfig.resonanceTicks(tier);
            long spent = 0;
            for (int i = 0; i < ticks - 1; i++) {
                spent += refill(core);
                tick(helper, core);
            }
            helper.assertTrue(output(core).isEmpty(), tier + " finished early");
            spent += refill(core);
            tick(helper, core);
            spent -= core.getEnergyStorage().getEnergyStored();

            helper.assertTrue(output(core).is(ModItems.ENGRAMS.get(tier).get()) && output(core).getCount() == 1,
                    tier + " gave " + output(core));
            helper.assertTrue(spent == SynapseConfig.resonanceEnergy(tier), tier + " spent " + spent);
            helper.assertTrue(core.getInventory().getStackInSlot(ResonatorCoreBlockEntity.BASE_SLOT).isEmpty()
                    && core.getInventory().getStackInSlot(ResonatorCoreBlockEntity.CATALYST_SLOT).isEmpty(),
                    tier + " left ingredients");
            core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
            core.getEnergyStorage().consume(Integer.MAX_VALUE);
            previous = tier;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void lowChamberRefusesHigherRecipes(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.SPARKING);
        load(core, SynapseOre.AXONITE, SynapseTier.SPARKING);
        refill(core);
        int before = core.getEnergyStorage().getEnergyStored();
        for (int i = 0; i < 20; i++) {
            tick(helper, core);
        }
        helper.assertTrue(core.status() == ChamberStatus.TIER_TOO_LOW, "status " + core.status());
        helper.assertTrue(core.getEnergyStorage().getEnergyStored() == before, "spent energy");

        // A câmara maior faz também as receitas menores.
        build(helper, SynapseTier.CASCADING);
        load(core, SynapseOre.DENDRITE, null);
        tick(helper, core);
        helper.assertTrue(core.status() == ChamberStatus.WORKING, "status " + core.status());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void slowEnergyAndPausesKeepProgress(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.SPARKING);
        load(core, SynapseOre.DENDRITE, null);
        int total = SynapseConfig.resonanceEnergy(SynapseTier.SPARKING);

        for (int i = 0; i < 10; i++) {
            core.getEnergyStorage().receiveEnergy(30, false);
            tick(helper, core);
        }
        helper.assertTrue(core.energyUsed() == 300, "used " + core.energyUsed());
        tick(helper, core);
        helper.assertTrue(core.status() == ChamberStatus.NO_ENERGY && core.energyUsed() == 300, "lost without energy");

        BlockPos pylon = ChamberStructure.column(CORE, Direction.SOUTH).get(0);
        helper.setBlock(pylon, Blocks.AIR);
        refill(core);
        tick(helper, core);
        helper.assertTrue(core.status() == ChamberStatus.INCOMPLETE && core.energyUsed() == 300, "lost when broken");
        helper.setBlock(pylon, pylon(SynapseTier.SPARKING));

        // Devagar demora mais que o tempo mínimo, mas termina com o mesmo custo.
        core.getEnergyStorage().consume(Integer.MAX_VALUE);
        int ticks = 0;
        while (output(core).isEmpty() && ticks < 2000) {
            core.getEnergyStorage().receiveEnergy(30, false);
            tick(helper, core);
            ticks++;
        }
        helper.assertTrue(ticks == (total - 300 + 29) / 30, "took " + ticks + " ticks");
        helper.succeed();
    }

    /** A redstone pausa a câmara sem perder o progresso nem gastar energia. */
    @GameTest(template = TEMPLATE)
    public static void redstonePausesWithoutLosingProgress(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.SPARKING);
        load(core, SynapseOre.DENDRITE, null);
        refill(core);
        tick(helper, core);
        int used = core.energyUsed();
        helper.assertTrue(used > 0, "did not start");

        core.setConfig(core.config().withRedstone(dev.pedrocmpg.synapse.conduit.RedstoneMode.ON));
        int stored = core.getEnergyStorage().getEnergyStored();
        tick(helper, core);
        helper.assertTrue(core.status() == ChamberStatus.REDSTONE_OFF && core.energyUsed() == used
                && core.getEnergyStorage().getEnergyStored() == stored, "status " + core.status());

        helper.setBlock(CORE.north(), Blocks.REDSTONE_BLOCK);
        tick(helper, core);
        helper.assertTrue(core.status() == ChamberStatus.WORKING && core.energyUsed() > used,
                "did not resume: " + core.status());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void neonFollowsTheWork(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        build(helper, SynapseTier.SPARKING);
        load(core, SynapseOre.DENDRITE, null);
        refill(core);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    assertLit(helper, true);
                    helper.setBlock(ChamberStructure.column(CORE, Direction.NORTH).get(2), Blocks.AIR);
                })
                .thenIdle(3)
                .thenExecute(() -> assertLit(helper, false))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void automationInsertsIngredientsAndTakesOnlyResults(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = placeCore(helper);
        Level level = helper.getLevel();
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CORE),
                Direction.UP);
        helper.assertTrue(items != null, "no item capability");
        Item raw = ModItems.RAW_MATERIALS.get(SynapseOre.AXONITE).get();
        Item engram = ModItems.ENGRAMS.get(SynapseTier.SPARKING).get();

        helper.assertTrue(insert(items, new ItemStack(raw, 64)).isEmpty(), "raw refused");
        helper.assertTrue(insert(items, new ItemStack(raw, 8)).getCount() == 8, "raw spilled into another slot");
        helper.assertTrue(insert(items, new ItemStack(engram, 4)).isEmpty(), "engram refused");
        helper.assertTrue(insert(items, new ItemStack(Items.COBBLESTONE)).getCount() == 1, "took cobblestone");
        helper.assertTrue(core.getInventory().getStackInSlot(ResonatorCoreBlockEntity.CATALYST_SLOT).is(engram),
                "engram not in the catalyst slot");
        helper.assertTrue(items.extractItem(ResonatorCoreBlockEntity.BASE_SLOT, 1, false).isEmpty()
                && items.extractItem(ResonatorCoreBlockEntity.CATALYST_SLOT, 1, false).isEmpty(), "took an input");

        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT, new ItemStack(engram, 2));
        helper.assertTrue(items.extractItem(ResonatorCoreBlockEntity.OUTPUT_SLOT, 2, false).getCount() == 2,
                "could not take the result");

        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(CORE),
                Direction.DOWN);
        helper.assertTrue(energy != null && energy.canReceive() && !energy.canExtract(), "energy port");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void chamberPartsAreCraftable(GameTestHelper helper) {
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        ItemStack dendrite = new ItemStack(ModItems.RAW_MATERIALS.get(SynapseOre.DENDRITE).get());
        assertCraft(helper, 3, List.of(iron, redstone, iron, redstone, dendrite, redstone, iron, redstone, iron),
                ModItems.RESONATOR_CORE.get());

        ItemStack material = dendrite;
        for (SynapseOre ore : SynapseOre.values()) {
            ItemStack none = ItemStack.EMPTY;
            ItemStack steel = new ItemStack(ModItems.ALLOY_INGOTS.get(SynapseAlloy.NEURAL_STEEL).get());
            boolean first = ore == SynapseOre.DENDRITE;
            assertCraft(helper, first ? 1 : 3, first ? List.of(material, material, material)
                    : List.of(none, material, none, steel, material, steel, none, material, none),
                    ModItems.PYLONS.get(ore.tier()).get());
            material = new ItemStack(ModItems.ENGRAMS.get(ore.tier()).get());
            helper.assertTrue(material.is(ModItems.engramTag(ore.tier())), "engram tag of " + ore.tier());
        }
        helper.succeed();
    }

    private static ResonatorCoreBlockEntity placeCore(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.RESONATOR_CORE.get());
        return helper.getBlockEntity(CORE);
    }

    private static BlockState pylon(SynapseTier tier) {
        return ModBlocks.PYLONS.get(tier).get().defaultBlockState();
    }

    private static void build(GameTestHelper helper, SynapseTier tier) {
        for (Direction side : ChamberStructure.SIDES) {
            for (BlockPos pos : ChamberStructure.column(CORE, side)) {
                helper.setBlock(pos, pylon(tier));
            }
        }
    }

    /** Um bruto no slot de base e, se houver, o Engram do tier anterior no de catalisador. */
    private static void load(ResonatorCoreBlockEntity core, SynapseOre ore, SynapseTier catalyst) {
        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.BASE_SLOT,
                new ItemStack(ModItems.RAW_MATERIALS.get(ore).get()));
        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.CATALYST_SLOT,
                catalyst == null ? ItemStack.EMPTY : new ItemStack(ModItems.ENGRAMS.get(catalyst).get()));
    }

    /** Enche o buffer e devolve quanto entrou. */
    private static int refill(ResonatorCoreBlockEntity core) {
        return core.getEnergyStorage().generate(Integer.MAX_VALUE);
    }

    private static void tick(GameTestHelper helper, ResonatorCoreBlockEntity core) {
        core.serverTick(helper.getLevel(), core.getBlockPos(), helper.getLevel().getBlockState(core.getBlockPos()));
    }

    private static ItemStack output(ResonatorCoreBlockEntity core) {
        return core.getInventory().getStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT);
    }

    private static ItemStack insert(IItemHandler items, ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(items, stack, false);
    }

    private static void assertLit(GameTestHelper helper, boolean lit) {
        helper.assertTrue(helper.getBlockState(CORE).getValue(MachineBlock.LIT) == lit, "core lit should be " + lit);
        for (Direction side : ChamberStructure.SIDES) {
            for (BlockPos pos : ChamberStructure.column(CORE, side)) {
                BlockState state = helper.getBlockState(pos);
                helper.assertTrue(!(state.getBlock() instanceof ResonancePylonBlock)
                        || state.getValue(ResonancePylonBlock.ACTIVE) == lit, pos + " active should be " + lit);
            }
        }
    }

    private static void assertCraft(GameTestHelper helper, int width, List<ItemStack> grid, Item result) {
        CraftingInput input = CraftingInput.of(width, grid.size() / width, grid);
        Level level = helper.getLevel();
        ItemStack crafted = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(crafted.is(result), "expected " + result + ", got " + crafted);
    }
}
