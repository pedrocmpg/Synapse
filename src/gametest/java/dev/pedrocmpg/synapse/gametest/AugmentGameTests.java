package dev.pedrocmpg.synapse.gametest;

import java.util.List;
import java.util.Set;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.augment.AugmentInventory;
import dev.pedrocmpg.synapse.augment.Stress;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.machine.generator.EngramBurnerBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.generator.SculkTransducerBlockEntity;
import dev.pedrocmpg.synapse.machine.processing.ProcessingBlockEntity;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.machine.processing.ProcessingStatus;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.resonance.ChamberStatus;
import dev.pedrocmpg.synapse.resonance.ChamberStructure;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlockEntity;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Augments: slots, limites, compatibilidade, o efeito de cada um e como viajam com a máquina. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class AugmentGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    // ---------------------------------------------------------------- slots e compatibilidade

    /** Slots por tier, e cada máquina aceita exatamente os augments da tabela. */
    @GameTest(template = TEMPLATE)
    public static void machinesTakeOnlyTheirAugments(GameTestHelper helper) {
        int[] slots = {1, 2, 3, 4, 4};
        for (int i = 0; i < slots.length; i++) {
            SynapseTier tier = SynapseTier.WITH_CONTENT.get(i);
            boolean creative = tier == SynapseTier.EPIPHANIC;
            for (ProcessingMachine type : ProcessingMachine.values()) {
                assertAccepts(helper, ModBlocks.PROCESSING.get(type).get(tier).get(), slots[i],
                        creative ? Set.of(Augment.REUPTAKE) : Set.of(Augment.SPEED, Augment.EFFICIENCY,
                                Augment.CAPACITY, Augment.REUPTAKE, Augment.HYPEREXCITATION));
            }
            for (GeneratorType type : GeneratorType.values()) {
                Set<Augment> own = switch (type) {
                    case SCULK_TRANSDUCER -> Set.of(Augment.ECHO_AMPLIFIER);
                    case NERVE_SIPHON -> Set.of(Augment.PAINLESS, Augment.FRENZY);
                    case ENGRAM_BURNER -> Set.of(Augment.MEMORY_COMPRESSION);
                };
                Set<Augment> expected = new java.util.HashSet<>(own);
                if (!creative) {
                    expected.add(Augment.CAPACITY);
                }
                assertAccepts(helper, ModBlocks.GENERATORS.get(type).get(tier).get(), slots[i], expected);
            }
        }
        assertAccepts(helper, ModBlocks.SIMPLE_GENERATOR.get(), 0, Set.of());
        helper.succeed();
    }

    private static void assertAccepts(GameTestHelper helper, Block block, int slots, Set<Augment> expected) {
        MachineBlockEntity machine = place(helper, block);
        AugmentInventory augments = machine.augments();
        helper.assertTrue(augments.getSlots() == slots && augments.activeSlots() == slots,
                block + " has " + augments.getSlots() + " slots");
        for (Augment augment : Augment.values()) {
            for (int slot = 0; slot < slots; slot++) {
                helper.assertTrue(augments.isItemValid(slot, stack(augment, 1)) == expected.contains(augment),
                        block + " and " + augment);
            }
        }
        helper.assertTrue(slots == 0 || !augments.isItemValid(0, new ItemStack(Items.DIAMOND)), "took a diamond");
    }

    /** Até 8 por slot, um slot por tipo, retorno decrescente, e Painless não convive com Frenzy. */
    @GameTest(template = TEMPLATE)
    public static void stackingLimitsAndConflicts(GameTestHelper helper) {
        AugmentInventory augments = processing(helper, SynapseTier.CASCADING).augments();
        helper.assertTrue(augments.insertItem(0, stack(Augment.SPEED, 20), false).getCount() == 12
                && augments.count(Augment.SPEED) == 8, "more than 8 in a slot");
        helper.assertTrue(augments.insertItem(1, stack(Augment.SPEED, 1), false).getCount() == 1,
                "the same augment in two slots");
        helper.assertTrue(augments.insertItem(1, stack(Augment.EFFICIENCY, 1), false).isEmpty(), "second type");

        double last = 0;
        double lastGain = 1;
        for (int count = 1; count <= Augment.MAX_COUNT; count++) {
            double gain = AugmentEffects.strength(count) - last;
            helper.assertTrue(gain > 0 && gain < lastGain, "no diminishing return at " + count);
            last = AugmentEffects.strength(count);
            lastGain = gain;
        }
        helper.assertTrue(last == 1 && AugmentEffects.strength(0) == 0, "curve ends");
        helper.assertTrue(Math.abs(AugmentEffects.efficiencyEnergy(8) - 0.2) < 1e-9
                && AugmentEffects.efficiencyEnergy(64) == AugmentEffects.efficiencyEnergy(8), "efficiency limit");

        for (Augment first : List.of(Augment.PAINLESS, Augment.FRENZY)) {
            Augment second = first == Augment.PAINLESS ? Augment.FRENZY : Augment.PAINLESS;
            AugmentInventory siphon = generator(helper, GeneratorType.NERVE_SIPHON, SynapseTier.PULSING).augments();
            siphon.setStackInSlot(0, stack(first, 1));
            helper.assertTrue(!siphon.isItemValid(1, stack(second, 1)), first + " with " + second);
            helper.assertTrue(siphon.isItemValid(0, stack(second, 1)), "cannot swap " + first);
            helper.assertTrue(siphon.isItemValid(1, stack(Augment.CAPACITY, 1)), "capacity blocked");
        }
        helper.succeed();
    }

    /** Shift-clique leva o augment ao slot dele e de volta; a automação não o enxerga. */
    @GameTest(template = TEMPLATE)
    public static void menuMovesAugmentsAndAutomationIgnoresThem(GameTestHelper helper) {
        ProcessingBlockEntity machine = processing(helper, SynapseTier.PULSING);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, stack(Augment.CAPACITY, 10));
        MachineMenu menu = (MachineMenu) machine.createMenu(1, player.getInventory(), player);
        int firstPlayerSlot = machine.getInventory().getSlots();
        menu.quickMoveStack(player, firstPlayerSlot);
        helper.assertTrue(machine.augments().count(Augment.CAPACITY) == 8
                && player.getInventory().getItem(9).getCount() == 2, "shift-click in");

        machine.getEnergyStorage().generate(Integer.MAX_VALUE);
        int full = machine.getEnergyStorage().getEnergyStored();
        int augmentSlot = menu.slots.size() - 2;
        // Consultar o limite do slot não pode esvaziá-lo, nem por um instante: a energia extra se perderia.
        menu.getSlot(augmentSlot).getMaxStackSize(stack(Augment.CAPACITY, 1));
        helper.assertTrue(machine.getEnergyStorage().getEnergyStored() == full, "the menu spilled energy");
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(CENTER), Direction.UP);
        helper.assertTrue(items.getSlots() == firstPlayerSlot
                && ProcessingGameTests.insert(items, stack(Augment.SPEED, 1)).getCount() == 1, "automation");

        menu.quickMoveStack(player, augmentSlot);
        helper.assertTrue(machine.augments().count(Augment.CAPACITY) == 0
                && player.getInventory().countItem(item(Augment.CAPACITY)) == 10, "shift-click out");
        helper.succeed();
    }

    // ---------------------------------------------------------------- máquinas de processamento

    /** Speed: ×3 e o dobro da energia. Efficiency: um quinto da energia. Juntos, multiplicam. */
    @GameTest(template = TEMPLATE)
    public static void speedAndEfficiencyChangeTheOperation(GameTestHelper helper) {
        assertOperation(helper, 200, 4_000);
        assertOperation(helper, 67, 8_000, Augment.SPEED);
        assertOperation(helper, 200, 800, Augment.EFFICIENCY);
        assertOperation(helper, 67, 1_600, Augment.SPEED, Augment.EFFICIENCY);
        assertOperation(helper, 40, 4_000, Augment.HYPEREXCITATION);
        assertOperation(helper, 14, 8_000, Augment.HYPEREXCITATION, Augment.SPEED);
        helper.succeed();
    }

    /** Uma operação com slots cheios. No Pulsing (×2 e 150%), convertida para os valores do Sparking. */
    private static void assertOperation(GameTestHelper helper, int sparkingTicks, int sparkingCost,
            Augment... installed) {
        ProcessingBlockEntity machine = processing(helper, SynapseTier.PULSING);
        for (int i = 0; i < installed.length; i++) {
            machine.augments().setStackInSlot(i, stack(installed[i], 8));
        }
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        int ticks = 0;
        long spent = 0;
        while (ProcessingGameTests.count(machine, Items.IRON_INGOT) == 0 && ticks < 500) {
            spent += ProcessingGameTests.tick(helper, machine, true);
            ticks++;
        }
        helper.assertTrue(Math.abs(ticks - sparkingTicks / 2.0) <= 1, List.of(installed) + " took " + ticks);
        helper.assertTrue(spent == sparkingCost * 3L / 2, List.of(installed) + " spent " + spent);
    }

    /** Capacity: ×8 cheio. Tirar corta a energia que não cabe; o buffer volta ao tamanho normal. */
    @GameTest(template = TEMPLATE)
    public static void capacityGrowsTheBuffer(GameTestHelper helper) {
        for (MachineBlockEntity machine : List.of(processing(helper, SynapseTier.SPARKING),
                placeAt(helper, CENTER.east(2), ModBlocks.GENERATORS.get(GeneratorType.ENGRAM_BURNER)
                        .get(SynapseTier.SPARKING).get()))) {
            var energy = machine.getEnergyStorage();
            int base = energy.getMaxEnergyStored();
            machine.augments().setStackInSlot(0, stack(Augment.CAPACITY, 8));
            energy.generate(Integer.MAX_VALUE);
            helper.assertTrue(energy.getEnergyStored() == base * 8, "holds " + energy.getEnergyStored());
            machine.augments().setStackInSlot(0, ItemStack.EMPTY);
            helper.assertTrue(energy.getEnergyStored() == base && energy.getMaxEnergyStored() == base, "not cut");
            machine.augments().setStackInSlot(0, stack(Augment.CAPACITY, 8));
            helper.assertTrue(energy.getEnergyStored() == base, "energy came back from nowhere");
        }
        helper.succeed();
    }

    /** Reuptake: perto de 25% das operações poupam uma unidade; numa receita reversível, nenhuma. */
    @GameTest(template = TEMPLATE)
    public static void reuptakeSparesIngredients(GameTestHelper helper) {
        int spared = reuptake(helper, ProcessingMachine.MITOSIS_CHAMBER, Items.RAW_IRON);
        // 2700 operações: o desvio padrão é 0,8%.
        helper.assertTrue(spared > 2700 * 0.20 && spared < 2700 * 0.30, "spared " + spared + " of 2700");
        helper.assertTrue(reuptake(helper, ProcessingMachine.LYSIS_MILL, Items.QUARTZ_BLOCK) == 0, "quartz");
        helper.assertTrue(reuptake(helper, ProcessingMachine.CATALYST_FURNACE,
                ModItems.DUSTS.values().iterator().next().get()) == 0, "dust");
        helper.succeed();
    }

    /** Quantos ingredientes sobraram a mais em 300 ticks de 9 operações no Epiphanic. */
    private static int reuptake(GameTestHelper helper, ProcessingMachine type, Item input) {
        ProcessingBlockEntity machine = ProcessingGameTests.place(helper, type, SynapseTier.EPIPHANIC);
        machine.augments().setStackInSlot(0, stack(Augment.REUPTAKE, 8));
        int spared = 0;
        for (int i = 0; i < 300; i++) {
            for (int lane = 0; lane < 9; lane++) {
                machine.getInventory().setStackInSlot(lane * 2, new ItemStack(input));
                machine.getInventory().setStackInSlot(lane * 2 + 1, ItemStack.EMPTY);
            }
            ProcessingGameTests.tick(helper, machine, false);
            spared += ProcessingGameTests.count(machine, input);
        }
        return spared;
    }

    /** Hyperexcitation: no limite a máquina desliga, sem perder progresso, e volta depois da recuperação. */
    @GameTest(template = TEMPLATE)
    public static void hyperexcitationShutsTheMachineDown(GameTestHelper helper) {
        ProcessingBlockEntity machine = processing(helper, SynapseTier.SPARKING);
        machine.augments().setStackInSlot(0, stack(Augment.HYPEREXCITATION, 8));
        int limit = SynapseConfig.HYPER_STRESS_TICKS.get();
        int worked = 0;
        while (!machine.stress().shutdown() && worked < limit + 10) {
            // 20 ticks antes do limite começa uma operação de 40, que fica pela metade.
            machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
            machine.getInventory().setStackInSlot(1, ItemStack.EMPTY);
            ProcessingGameTests.tick(helper, machine, true);
            worked++;
        }
        helper.assertTrue(Math.abs(worked - limit) <= 1, "shut down after " + worked);
        helper.assertTrue(ProcessingGameTests.tick(helper, machine, true) == 0
                && machine.status() == ProcessingStatus.SHUTDOWN, "works while shut down");
        helper.assertTrue(!helper.getBlockState(CENTER).getValue(MachineBlock.LIT), "lit while shut down");

        // Nem tirar o augment nem salvar e carregar acordam a máquina antes da hora.
        machine.augments().setStackInSlot(0, ItemStack.EMPTY);
        var registries = helper.getLevel().registryAccess();
        Stress before = machine.stress();
        machine.loadWithComponents(machine.saveWithoutMetadata(registries), registries);
        helper.assertTrue(machine.stress().equals(before), "stress lost on save");
        int resting = 1;
        while (machine.stress().shutdown() && resting < 5000) {
            ProcessingGameTests.tick(helper, machine, true);
            resting++;
        }
        helper.assertTrue(Math.abs(resting - SynapseConfig.HYPER_SHUTDOWN_TICKS.get()) <= 2, "rested " + resting);
        ProcessingGameTests.tick(helper, machine, true);
        helper.assertTrue(machine.status() == ProcessingStatus.WORKING, "did not come back");
        helper.succeed();
    }

    /** Parar antes do limite zera o estresse mais depressa que desligar; menos unidades demoram mais. */
    @GameTest(template = TEMPLATE)
    public static void stressFadesWhileIdle(GameTestHelper helper) {
        ProcessingBlockEntity machine = processing(helper, SynapseTier.SPARKING);
        machine.augments().setStackInSlot(0, stack(Augment.HYPEREXCITATION, 1));
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        for (int i = 0; i < 300; i++) {
            ProcessingGameTests.tick(helper, machine, true);
        }
        double level = machine.stress().level();
        helper.assertTrue(Math.abs(level - AugmentEffects.strength(1) / 2) < 0.01, "stress of one unit: " + level);

        machine.getInventory().setStackInSlot(0, ItemStack.EMPTY);
        int ticks = 0;
        while (machine.stress().level() > 0 && ticks < 1000) {
            ProcessingGameTests.tick(helper, machine, true);
            ticks++;
        }
        helper.assertTrue(Math.abs(ticks - level * SynapseConfig.HYPER_REST_TICKS.get()) <= 2, "faded in " + ticks);
        helper.succeed();
    }

    // ---------------------------------------------------------------- Resonator Core

    /** Slots pelo tier da câmara; Coherence gasta 40%. Perder um pilar desativa sem ejetar nem perder energia. */
    @GameTest(template = TEMPLATE)
    public static void coreSlotsFollowTheChamber(GameTestHelper helper) {
        ResonatorCoreBlockEntity core = (ResonatorCoreBlockEntity) place(helper, ModBlocks.RESONATOR_CORE.get());
        tick(helper, core);
        helper.assertTrue(core.augments().getSlots() == 4 && core.augments().activeSlots() == 0
                && !core.augments().isItemValid(0, stack(Augment.COHERENCE, 1)), "slots without a chamber");
        for (SynapseTier tier : SynapseTier.CRAFTABLE) {
            chamber(helper, tier);
            tick(helper, core);
            helper.assertTrue(core.augments().activeSlots() == MachineBlock.augmentSlots(tier), "slots at " + tier);
        }
        helper.assertTrue(core.augments().isItemValid(3, stack(Augment.CAPACITY, 1))
                && !core.augments().isItemValid(3, stack(Augment.SPEED, 1)), "core augments");

        chamber(helper, SynapseTier.PULSING);
        core.augments().setStackInSlot(0, stack(Augment.COHERENCE, 8));
        core.augments().setStackInSlot(1, stack(Augment.CAPACITY, 8));
        tick(helper, core);
        core.getEnergyStorage().generate(Integer.MAX_VALUE);
        int full = core.getEnergyStorage().getEnergyStored();
        helper.assertTrue(full == 8 * SynapseConfig.RESONATOR_CAPACITY.get(), "buffer " + full);

        BlockPos pylon = ChamberStructure.column(CENTER, Direction.SOUTH).getFirst();
        helper.setBlock(pylon, Blocks.AIR);
        tick(helper, core);
        helper.assertTrue(core.augments().count(Augment.COHERENCE) == 0
                && core.augments().installed(Augment.COHERENCE) == 8
                && core.getEnergyStorage().getEnergyStored() == full / 8, "still active without a chamber");
        helper.setBlock(pylon, ModBlocks.PYLONS.get(SynapseTier.SPARKING).get());
        tick(helper, core);
        helper.assertTrue(core.augments().count(Augment.COHERENCE) == 8
                && core.augments().count(Augment.CAPACITY) == 0, "a Sparking chamber keeps one slot");
        helper.setBlock(pylon, ModBlocks.PYLONS.get(SynapseTier.PULSING).get());
        tick(helper, core);
        helper.assertTrue(core.getEnergyStorage().getEnergyStored() == full, "energy lost with the pylon");

        core.getInventory().setStackInSlot(ResonatorCoreBlockEntity.BASE_SLOT,
                new ItemStack(ModItems.RAW_MATERIALS.get(SynapseOre.DENDRITE).get()));
        int ticks = 0;
        while (core.getInventory().getStackInSlot(ResonatorCoreBlockEntity.OUTPUT_SLOT).isEmpty() && ticks < 1000) {
            tick(helper, core);
            ticks++;
            helper.assertTrue(core.status() == ChamberStatus.WORKING, "status " + core.status());
        }
        int spent = full - core.getEnergyStorage().getEnergyStored();
        helper.assertTrue(spent == SynapseConfig.resonanceEnergy(SynapseTier.SPARKING) * 2 / 5
                && ticks == SynapseConfig.resonanceTicks(SynapseTier.SPARKING), "spent " + spent + " in " + ticks);
        helper.succeed();
    }

    // ---------------------------------------------------------------- geradores

    @GameTest(template = TEMPLATE)
    public static void echoAmplifierWidensTheRadius(GameTestHelper helper) {
        SculkTransducerBlockEntity transducer = (SculkTransducerBlockEntity) generator(helper,
                GeneratorType.SCULK_TRANSDUCER, SynapseTier.SPARKING);
        helper.assertTrue(transducer.getListener().getListenerRadius() == 8, "base radius");
        transducer.augments().setStackInSlot(0, stack(Augment.ECHO_AMPLIFIER, 1));
        helper.assertTrue(transducer.getListener().getListenerRadius() == 10, "one unit");
        transducer.augments().setStackInSlot(0, stack(Augment.ECHO_AMPLIFIER, 8));
        helper.assertTrue(transducer.getListener().getListenerRadius() == 16
                && AugmentEffects.echoRadius(12, 8) == 16, "full slot");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void memoryCompressionDoublesTheExperience(GameTestHelper helper) {
        EngramBurnerBlockEntity burner = (EngramBurnerBlockEntity) generator(helper, GeneratorType.ENGRAM_BURNER,
                SynapseTier.SPARKING);
        burner.augments().setStackInSlot(0, stack(Augment.MEMORY_COMPRESSION, 8));
        burner.burnExperience(10);
        // O teto de 100 FE/t continua: 2000 FE em 20 ticks.
        for (int i = 0; i < 19; i++) {
            tick(helper, burner);
        }
        helper.assertTrue(burner.getEnergyStorage().getEnergyStored() == 1_900, "raised the generation cap");
        for (int i = 0; i < 10; i++) {
            tick(helper, burner);
        }
        helper.assertTrue(burner.getEnergyStorage().getEnergyStored() == 2_000,
                "10 points gave " + burner.getEnergyStorage().getEnergyStored());
        helper.succeed();
    }

    /** Painless: 60% da energia e nenhum dano. Lote próprio: os mobs de outros testes não entram no raio. */
    @GameTest(template = TEMPLATE, batch = "siphon_painless", timeoutTicks = 100)
    public static void painlessDrainsWithoutHurting(GameTestHelper helper) {
        siphon(helper, Augment.PAINLESS, 0, 120);
    }

    /** Frenzy: 4 de dano e 2,5 vezes a energia. */
    @GameTest(template = TEMPLATE, batch = "siphon_frenzy", timeoutTicks = 100)
    public static void frenzyHurtsAndGeneratesMore(GameTestHelper helper) {
        siphon(helper, Augment.FRENZY, 4, 500);
    }

    /** Um pulso sobre uma vaca (10 de vida, 200 FE sem augment). */
    private static void siphon(GameTestHelper helper, Augment augment, float damage, int energy) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
        GeneratorBlockEntity siphon = generator(helper, GeneratorType.NERVE_SIPHON, SynapseTier.SPARKING);
        siphon.augments().setStackInSlot(0, stack(augment, 8));
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth() - damage, "health " + cow.getHealth());
            helper.assertTrue(siphon.getEnergyStorage().getEnergyStored() == energy,
                    "generated " + siphon.getEnergyStorage().getEnergyStored());
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- wrench, silk touch e quebra

    /** Pela wrench os augments, a energia extra e o estresse vão no item e voltam ao recolocar. */
    @GameTest(template = TEMPLATE)
    public static void wrenchKeepsAugmentsEnergyAndStress(GameTestHelper helper) {
        BlockPos floor = CENTER.below();
        helper.setBlock(floor, Blocks.STONE);
        ProcessingBlockEntity machine = processing(helper, SynapseTier.PULSING);
        Stress stress = loadUp(helper, machine);
        int energy = machine.getEnergyStorage().getEnergyStored();

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        player.setShiftKeyDown(true);
        useOnTop(helper, player, wrench, CENTER);
        helper.assertBlockPresent(Blocks.AIR, CENTER);
        helper.assertItemEntityNotPresent(item(Augment.CAPACITY), CENTER, 3.0);
        Item block = ModItems.PROCESSING.get(ProcessingMachine.CATALYST_FURNACE).get(SynapseTier.PULSING).get();
        ItemStack picked = player.getInventory().items.stream().filter(stack -> stack.is(block)).findFirst()
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(!picked.isEmpty(), "machine not in the inventory");

        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked);
        useOnTop(helper, player, picked, floor);
        ProcessingBlockEntity placed = helper.getBlockEntity(CENTER);
        assertLoadedUp(helper, placed, energy, stress);

        // Uma máquina sem augments não ganha o componente e continua empilhando.
        ItemStack plain = processing(helper, SynapseTier.PULSING).wrenchItems().getFirst();
        helper.assertTrue(!plain.has(ModDataComponents.AUGMENTS.get()) && !plain.has(ModDataComponents.STRESS.get()),
                "plain machine got components");
        helper.succeed();
    }

    /** Silk touch leva tudo no item; sem ele, o Engram e cada augment caem à parte. Nunca os dois. */
    @GameTest(template = TEMPLATE)
    public static void minedMachinesDropTheirAugments(GameTestHelper helper) {
        ProcessingBlockEntity machine = processing(helper, SynapseTier.PULSING);
        Stress stress = loadUp(helper, machine);
        int energy = machine.getEnergyStorage().getEnergyStored();

        ItemStack silkTouch = new ItemStack(Items.IRON_PICKAXE);
        silkTouch.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        List<ItemStack> kept = drops(helper, machine, silkTouch);
        List<ItemStack> plain = drops(helper, machine, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(plain.size() == 3 && plain.get(0).is(ModItems.ENGRAMS.get(SynapseTier.PULSING).get())
                && ItemStack.matches(plain.get(1), stack(Augment.HYPEREXCITATION, 5))
                && ItemStack.matches(plain.get(2), stack(Augment.CAPACITY, 8)), "plain drops " + plain);
        helper.assertTrue(kept.size() == 1, "silk touch drops " + kept);

        ProcessingBlockEntity placed = processing(helper, SynapseTier.PULSING);
        placed.applyComponentsFromItemStack(kept.getFirst());
        assertLoadedUp(helper, placed, energy, stress);
        helper.succeed();
    }

    /** Augments, buffer ampliado cheio e um pouco de estresse. */
    private static Stress loadUp(GameTestHelper helper, ProcessingBlockEntity machine) {
        machine.augments().setStackInSlot(0, stack(Augment.HYPEREXCITATION, 5));
        machine.augments().setStackInSlot(1, stack(Augment.CAPACITY, 8));
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 1));
        ProcessingGameTests.tick(helper, machine, true);
        machine.getInventory().setStackInSlot(0, ItemStack.EMPTY);
        machine.getEnergyStorage().generate(Integer.MAX_VALUE);
        helper.assertTrue(machine.stress().level() > 0, "setup: no stress");
        return machine.stress();
    }

    private static void assertLoadedUp(GameTestHelper helper, ProcessingBlockEntity machine, int energy,
            Stress stress) {
        helper.assertTrue(machine.augments().count(Augment.HYPEREXCITATION) == 5
                && machine.augments().count(Augment.CAPACITY) == 8, "augments lost");
        helper.assertTrue(machine.getEnergyStorage().getEnergyStored() == energy,
                "energy " + machine.getEnergyStorage().getEnergyStored() + " of " + energy);
        helper.assertTrue(machine.stress().equals(stress), "stress lost: " + machine.stress());
    }

    // ---------------------------------------------------------------- apoio

    private static Item item(Augment augment) {
        return ModItems.AUGMENTS.get(augment).get();
    }

    private static ItemStack stack(Augment augment, int count) {
        return new ItemStack(item(augment), count);
    }

    private static MachineBlockEntity place(GameTestHelper helper, Block block) {
        return placeAt(helper, CENTER, block);
    }

    private static MachineBlockEntity placeAt(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos);
    }

    private static ProcessingBlockEntity processing(GameTestHelper helper, SynapseTier tier) {
        return ProcessingGameTests.place(helper, ProcessingMachine.CATALYST_FURNACE, tier);
    }

    private static GeneratorBlockEntity generator(GameTestHelper helper, GeneratorType type, SynapseTier tier) {
        return (GeneratorBlockEntity) place(helper, ModBlocks.GENERATORS.get(type).get(tier).get());
    }

    private static void chamber(GameTestHelper helper, SynapseTier tier) {
        for (Direction side : ChamberStructure.SIDES) {
            for (BlockPos pos : ChamberStructure.column(CENTER, side)) {
                helper.setBlock(pos, ModBlocks.PYLONS.get(tier).get());
            }
        }
    }

    private static void tick(GameTestHelper helper, MachineBlockEntity machine) {
        machine.serverTick(helper.getLevel(), machine.getBlockPos(),
                helper.getLevel().getBlockState(machine.getBlockPos()));
    }

    private static List<ItemStack> drops(GameTestHelper helper, MachineBlockEntity machine, ItemStack tool) {
        return Block.getDrops(machine.getBlockState(), helper.getLevel(), machine.getBlockPos(), machine, null, tool);
    }

    private static void useOnTop(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(
                Vec3.atCenterOf(absolute).relative(Direction.UP, 0.5), Direction.UP, absolute, false)));
    }
}
