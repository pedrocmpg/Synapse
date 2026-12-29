package dev.pedrocmpg.synapse.gametest;

import java.util.List;
import java.util.stream.StreamSupport;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.processing.ProcessingBlockEntity;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.machine.processing.ProcessingStatus;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import dev.pedrocmpg.synapse.material.SynapseDust;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Máquinas de processamento: tiers, slots paralelos, energia, automação e o que cada uma faz. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ProcessingGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    // ---------------------------------------------------------------- tiers

    /** Em cada tier: o tempo, o custo e o número de operações simultâneas da tabela. */
    @GameTest(template = TEMPLATE)
    public static void tiersSetLanesSpeedAndCost(GameTestHelper helper) {
        int[] lanes = {1, 3, 5, 7};
        int[] ticks = {200, 100, 50, 25};
        int[] cost = {4_000, 6_000, 8_000, 12_000};
        for (int i = 0; i < SynapseTier.CRAFTABLE.size(); i++) {
            SynapseTier tier = SynapseTier.CRAFTABLE.get(i);
            ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, tier);
            machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
            long spent = 0;
            for (int t = 0; t < ticks[i] - 1; t++) {
                spent += tick(helper, machine, true);
            }
            helper.assertTrue(count(machine, Items.IRON_INGOT) == 0, tier + " finished early");
            spent += tick(helper, machine, true);
            helper.assertTrue(count(machine, Items.IRON_INGOT) == lanes[i],
                    tier + " made " + count(machine, Items.IRON_INGOT));
            helper.assertTrue(count(machine, Items.RAW_IRON) == 64 - lanes[i], tier + " used the wrong amount");
            helper.assertTrue(spent == (long) cost[i] * lanes[i], tier + " spent " + spent);
        }

        // O criativo: 9 por tick, sem energia nem buffer que drene a rede.
        ProcessingBlockEntity creative = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.EPIPHANIC);
        creative.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        tick(helper, creative, false);
        helper.assertTrue(count(creative, Items.IRON_INGOT) == 9, "epiphanic");
        helper.assertTrue(creative.energyCapability(Direction.UP) == null
                && creative.getEnergyStorage().getMaxEnergyStored() == 0, "epiphanic takes energy");
        helper.succeed();
    }

    /** Pouca energia atrasa sem perder nada; sem energia, para. O progresso sobrevive ao save. */
    @GameTest(template = TEMPLATE)
    public static void lowEnergyOnlySlowsDown(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.SPARKING);
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        tick(helper, machine, false);
        helper.assertTrue(machine.status() == ProcessingStatus.NO_ENERGY, "status " + machine.status());

        // Metade dos 20 FE/t: o dobro do tempo.
        for (int i = 0; i < 200; i++) {
            machine.getEnergyStorage().generate(10);
            tick(helper, machine, false);
        }
        helper.assertTrue(count(machine, Items.IRON_INGOT) == 0, "finished with half of the energy");
        var registries = helper.getLevel().registryAccess();
        machine.loadWithComponents(machine.saveWithoutMetadata(registries), registries);
        for (int i = 0; i < 200; i++) {
            helper.assertTrue(count(machine, Items.IRON_INGOT) == 0, "finished early");
            machine.getEnergyStorage().generate(10);
            tick(helper, machine, false);
        }
        helper.assertTrue(count(machine, Items.IRON_INGOT) == 1, "progress lost");
        helper.succeed();
    }

    /** Parada, a máquina não gasta energia: sem entrada, com a saída cheia ou travada pela redstone. */
    @GameTest(template = TEMPLATE)
    public static void idleMachinesSpendNothing(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.SPARKING);
        machine.getEnergyStorage().generate(10_000);
        assertIdle(helper, machine, ProcessingStatus.IDLE);

        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 2));
        machine.getInventory().setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 64));
        assertIdle(helper, machine, ProcessingStatus.OUTPUT_FULL);
        machine.getInventory().setStackInSlot(1, new ItemStack(Items.GOLD_INGOT));
        assertIdle(helper, machine, ProcessingStatus.OUTPUT_FULL);

        machine.getInventory().setStackInSlot(1, ItemStack.EMPTY);
        // Sempre → com sinal: sem sinal nenhum, não trabalha.
        machine.cycleRedstone();
        assertIdle(helper, machine, ProcessingStatus.REDSTONE_OFF);
        helper.setBlock(CENTER.above(), Blocks.REDSTONE_BLOCK);
        tick(helper, machine, false);
        helper.assertTrue(machine.status() == ProcessingStatus.WORKING
                && machine.getEnergyStorage().getEnergyStored() < 10_000, "did not start with the signal");
        helper.assertTrue(helper.getBlockState(CENTER).getValue(MachineBlock.LIT), "not lit while working");
        helper.succeed();
    }

    // ---------------------------------------------------------------- slots paralelos e automação

    /** Uma pilha é repartida entre os slots livres, e dois itens diferentes convivem. */
    @GameTest(template = TEMPLATE)
    public static void lanesShareTheInput(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.PULSING);
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        tick(helper, machine, true);
        helper.assertTrue(input(machine, 0) == 22 && input(machine, 1) == 21 && input(machine, 2) == 21,
                "split into " + input(machine, 0) + "/" + input(machine, 1) + "/" + input(machine, 2));

        machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.PULSING);
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        machine.getInventory().setStackInSlot(2, new ItemStack(Items.RAW_GOLD, 1));
        tick(helper, machine, true);
        helper.assertTrue(input(machine, 0) == 5 && input(machine, 2) == 5 && input(machine, 1) == 1
                && machine.getInventory().getStackInSlot(2).is(Items.RAW_GOLD), "two items did not live together");
        helper.assertTrue(count(machine, Items.RAW_IRON) == 10 && count(machine, Items.RAW_GOLD) == 1, "lost items");
        helper.succeed();
    }

    /** A automação só põe o que tem receita, só nas entradas, e só tira os resultados. */
    @GameTest(template = TEMPLATE)
    public static void automationFollowsTheRecipes(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.PULSING);
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(CENTER), Direction.UP);
        helper.assertTrue(items != null, "no item capability");
        helper.assertTrue(insert(items, new ItemStack(Items.DIAMOND)).getCount() == 1, "took a diamond");
        helper.assertTrue(insert(items, new ItemStack(Items.RAW_IRON, 64)).isEmpty(), "refused raw iron");
        helper.assertTrue(items.extractItem(0, 64, true).isEmpty(), "an input can be taken");
        machine.getInventory().setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 5));
        helper.assertTrue(items.extractItem(1, 64, true).getCount() == 5, "the result cannot be taken");
        helper.succeed();
    }

    /** Auto-eject e axons valem para as máquinas novas: aqui, um baú ao lado recebe o resultado. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void autoEjectDeliversTheResult(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.EPIPHANIC);
        helper.setBlock(CENTER.east(), Blocks.CHEST);
        machine.toggleAutoEject(RelativeSide.LEFT);
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 12));
        Container chest = helper.getBlockEntity(CENTER.east());
        helper.succeedWhen(() -> helper.assertTrue(chest.countItem(Items.IRON_INGOT) == 12, "not everything arrived"));
    }

    /** Shift-clique: completa a pilha que já existe e a máquina percebe; nada entra na saída. */
    @GameTest(template = TEMPLATE)
    public static void shiftClickReachesTheInputs(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.CATALYST_FURNACE, SynapseTier.SPARKING);
        machine.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 60));
        // Pedregulho vira pedra e pedra vira pedra lisa: a pedra da saída não pode receber a do jogador.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 10));
        AbstractContainerMenu menu = machine.createMenu(1, player.getInventory(), player);
        menu.quickMoveStack(player, 2);
        helper.assertTrue(input(machine, 0) == 64 && player.getInventory().getItem(9).getCount() == 6, "merge");

        machine.getInventory().setStackInSlot(0, ItemStack.EMPTY);
        machine.getInventory().setStackInSlot(1, new ItemStack(Items.STONE, 3));
        player.getInventory().setItem(9, new ItemStack(Items.STONE, 5));
        menu.quickMoveStack(player, 2);
        helper.assertTrue(input(machine, 0) == 5 && machine.getInventory().getStackInSlot(1).getCount() == 3,
                "went to the output");
        helper.succeed();
    }

    // ---------------------------------------------------------------- blocos e drops

    /** Sem wrench nem silk touch, um Engram do tier; a energia e as faces são as das outras máquinas. */
    @GameTest(template = TEMPLATE)
    public static void machinesDropTheirEngram(GameTestHelper helper) {
        for (ProcessingMachine type : ProcessingMachine.values()) {
            for (SynapseTier tier : SynapseTier.WITH_CONTENT) {
                ProcessingBlockEntity machine = place(helper, type, tier);
                Item expected = tier == SynapseTier.EPIPHANIC ? ModItems.PROCESSING.get(type).get(tier).get()
                        : ModItems.ENGRAMS.get(tier).get();
                List<ItemStack> drops = Block.getDrops(machine.getBlockState(), helper.getLevel(),
                        machine.getBlockPos(), machine, null, new ItemStack(Items.IRON_PICKAXE));
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(expected)
                        && drops.getFirst().getCount() == 1, type + " " + tier + " dropped " + drops);
                helper.assertTrue(machine.canAutoEject() && machine.allowedModes(MachineResource.ITEMS).size() == 4,
                        "item modes of " + type);
            }
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- Catalyst Furnace

    @GameTest(template = TEMPLATE)
    public static void catalystFurnaceSmeltsVanillaAndDusts(GameTestHelper helper) {
        process(helper, ProcessingMachine.CATALYST_FURNACE, List.of(new ItemStack(Items.COBBLESTONE)), Items.STONE, 1);
        process(helper, ProcessingMachine.CATALYST_FURNACE, List.of(new ItemStack(Items.BEEF)), Items.COOKED_BEEF, 1);
        for (SynapseDust dust : SynapseDust.values()) {
            process(helper, ProcessingMachine.CATALYST_FURNACE,
                    List.of(new ItemStack(ModItems.DUSTS.get(dust).get())), dust.ingot(), 1);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- Mitosis Chamber e Lysis Mill

    /** Minério ou bruto → 2 dusts; com a fornalha, 2 lingotes. */
    @GameTest(template = TEMPLATE)
    public static void mitosisDoublesOres(GameTestHelper helper) {
        for (Item ore : List.of(Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE, Items.RAW_IRON)) {
            process(helper, ProcessingMachine.MITOSIS_CHAMBER, List.of(new ItemStack(ore)),
                    ModItems.DUSTS.get(SynapseDust.IRON).get(), 2);
        }
        for (Item ore : List.of(Items.GOLD_ORE, Items.NETHER_GOLD_ORE, Items.RAW_GOLD)) {
            process(helper, ProcessingMachine.MITOSIS_CHAMBER, List.of(new ItemStack(ore)),
                    ModItems.DUSTS.get(SynapseDust.GOLD).get(), 2);
        }
        for (Item ore : List.of(Items.COPPER_ORE, Items.RAW_COPPER)) {
            process(helper, ProcessingMachine.MITOSIS_CHAMBER, List.of(new ItemStack(ore)),
                    ModItems.DUSTS.get(SynapseDust.COPPER).get(), 2);
        }
        helper.succeed();
    }

    /** Os minérios do Synapse não se multiplicam, nem por item nem por receita de tag. */
    @GameTest(template = TEMPLATE)
    public static void mitosisRefusesSynapseOres(GameTestHelper helper) {
        ProcessingBlockEntity machine = place(helper, ProcessingMachine.MITOSIS_CHAMBER, SynapseTier.CASCADING);
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(CENTER), Direction.UP);
        for (SynapseOre ore : SynapseOre.values()) {
            for (ItemLike item : List.of(ModItems.ORES.get(ore).get(), ModItems.RAW_MATERIALS.get(ore).get(),
                    ModItems.RAW_BLOCKS.get(ore).get())) {
                ItemStack stack = new ItemStack(item);
                helper.assertTrue(!machine.getInventory().isItemValid(0, stack)
                        && insert(items, stack).getCount() == 1, "accepted " + stack);
            }
        }
        helper.succeed();
    }

    /**
     * Os metais de outros mods: a receita existe exatamente quando as duas tags têm itens, e o dust sai do mod
     * preferido. Também vale (e passa) sem nenhum outro mod carregado.
     */
    @GameTest(template = TEMPLATE)
    public static void otherMetalsFollowTheTags(GameTestHelper helper) {
        for (String metal : List.of("aluminum", "iridium", "lead", "nickel", "osmium", "platinum", "silver", "tin",
                "uranium", "zinc")) {
            for (String form : List.of("ores", "raw_materials")) {
                List<Item> sources = items(form + "/" + metal);
                List<Item> dusts = items("dusts/" + metal);
                boolean loaded = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(
                        Synapse.MODID, "mitosis_chamber/" + metal + "_from_" + form)).isPresent();
                helper.assertTrue(loaded == (!sources.isEmpty() && !dusts.isEmpty()), metal + " loaded: " + loaded);
                if (loaded) {
                    Item expected = dusts.stream().filter(dust -> BuiltInRegistries.ITEM.getKey(dust).getNamespace()
                            .equals("alltheores")).findFirst().orElse(dusts.getFirst());
                    process(helper, ProcessingMachine.MITOSIS_CHAMBER, List.of(new ItemStack(sources.getFirst())),
                            expected, 2);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void lysisGrinds(GameTestHelper helper) {
        lysis(helper, Items.COBBLESTONE, Items.GRAVEL, 1);
        lysis(helper, Items.GRAVEL, Items.SAND, 1);
        lysis(helper, Items.SANDSTONE, Items.SAND, 4);
        lysis(helper, Items.RED_SANDSTONE, Items.RED_SAND, 4);
        lysis(helper, Items.LIME_CONCRETE, Items.LIME_CONCRETE_POWDER, 1);
        lysis(helper, Items.GLOWSTONE, Items.GLOWSTONE_DUST, 4);
        lysis(helper, Items.QUARTZ_BLOCK, Items.QUARTZ, 4);
        lysis(helper, Items.BONE_BLOCK, Items.BONE_MEAL, 9);
        lysis(helper, Items.RED_WOOL, Items.STRING, 4);
        helper.succeed();
    }

    private static void lysis(GameTestHelper helper, Item input, Item result, int count) {
        process(helper, ProcessingMachine.LYSIS_MILL, List.of(new ItemStack(input)), result, count);
    }

    /** O que as receitas mandam para o cliente volta igual, com o item da tag já escolhido. */
    @GameTest(template = TEMPLATE)
    public static void processingRecipesSurviveTheNetwork(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof ProcessingRecipe recipe) {
                RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                RecipeHolder.STREAM_CODEC.encode(buffer, holder);
                ProcessingRecipe read = (ProcessingRecipe) RecipeHolder.STREAM_CODEC.decode(buffer).value();
                helper.assertTrue(read.machine() == recipe.machine()
                        && read.ingredients().size() == recipe.ingredients().size()
                        && !read.result().stack().isEmpty()
                        && ItemStack.matches(read.result().stack(), recipe.result().stack()), "" + holder.id());
            }
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- apoio

    static List<Item> items(String commonTag) {
        TagKey<Item> tag = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", commonTag));
        return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false)
                .map(Holder::value).toList();
    }

    static ProcessingBlockEntity place(GameTestHelper helper, ProcessingMachine machine, SynapseTier tier) {
        helper.setBlock(CENTER, Blocks.AIR);
        helper.setBlock(CENTER, ModBlocks.PROCESSING.get(machine).get(tier).get());
        return helper.getBlockEntity(CENTER);
    }

    /** Uma operação no Epiphanic, que leva um tick, conferindo que não sobra ingrediente. */
    static void process(GameTestHelper helper, ProcessingMachine type, List<ItemStack> inputs, ItemLike result,
            int count) {
        ProcessingBlockEntity machine = place(helper, type, SynapseTier.EPIPHANIC);
        for (int i = 0; i < inputs.size(); i++) {
            helper.assertTrue(machine.getInventory().isItemValid(i, inputs.get(i)),
                    type + " refused " + inputs.get(i));
            machine.getInventory().setStackInSlot(i, inputs.get(i).copy());
        }
        tick(helper, machine, false);
        ItemStack output = machine.getInventory().getStackInSlot(type.inputs());
        helper.assertTrue(output.is(result.asItem()) && output.getCount() == count,
                type + " turned " + inputs + " into " + output + ", expected " + count + " " + result);
        for (int i = 0; i < type.inputs(); i++) {
            helper.assertTrue(machine.getInventory().getStackInSlot(i).isEmpty(), "left " + inputs);
        }
    }

    /** Um tick da máquina; devolve a energia que ela gastou. */
    static long tick(GameTestHelper helper, ProcessingBlockEntity machine, boolean fill) {
        if (fill) {
            machine.getEnergyStorage().generate(Integer.MAX_VALUE);
        }
        int before = machine.getEnergyStorage().getEnergyStored();
        BlockEntity blockEntity = machine;
        machine.serverTick(helper.getLevel(), blockEntity.getBlockPos(),
                helper.getLevel().getBlockState(blockEntity.getBlockPos()));
        return before - machine.getEnergyStorage().getEnergyStored();
    }

    private static void assertIdle(GameTestHelper helper, ProcessingBlockEntity machine, ProcessingStatus status) {
        for (int i = 0; i < 5; i++) {
            helper.assertTrue(tick(helper, machine, false) == 0, status + " spent energy");
        }
        helper.assertTrue(machine.status() == status, "expected " + status + ", got " + machine.status());
    }

    static int count(ProcessingBlockEntity machine, Item item) {
        int count = 0;
        for (int slot = 0; slot < machine.getInventory().getSlots(); slot++) {
            ItemStack stack = machine.getInventory().getStackInSlot(slot);
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    /** A pilha na entrada de um slot paralelo, nas máquinas de uma entrada só. */
    private static int input(ProcessingBlockEntity machine, int lane) {
        return machine.getInventory().getStackInSlot(lane * 2).getCount();
    }

    static ItemStack insert(IItemHandler items, ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(items, stack, false);
    }
}
