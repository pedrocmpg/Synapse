package dev.pedrocmpg.synapse.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.Stress;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.processing.ProcessingBlockEntity;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.machine.side.MachineConfig;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.recipe.MachineUpgradeRecipe;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredBlock;

/** O upgrade de tier na bancada leva para a máquina nova tudo o que a antiga guardava. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class UpgradeGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final MachineConfig CONFIG = MachineConfig.DEFAULT.withRedstone(RedstoneMode.ON)
            .with(RelativeSide.LEFT, MachineConfig.DEFAULT.face(RelativeSide.LEFT)
                    .withMode(MachineResource.ENERGY, Optional.of(FaceMode.DISABLED)));
    private static final Stress STRESS = new Stress(0.5, true);

    @GameTest(template = TEMPLATE)
    public static void processingUpgradesKeepEverything(GameTestHelper helper) {
        for (ProcessingMachine type : ProcessingMachine.values()) {
            assertChain(helper, ModBlocks.PROCESSING.get(type), Augment.SPEED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void generatorUpgradesKeepEverything(GameTestHelper helper) {
        for (GeneratorType type : GeneratorType.values()) {
            assertChain(helper, ModBlocks.GENERATORS.get(type), switch (type) {
                case SCULK_TRANSDUCER -> Augment.ECHO_AMPLIFIER;
                case NERVE_SIPHON -> Augment.FRENZY;
                case ENGRAM_BURNER -> Augment.MEMORY_COMPRESSION;
            });
        }
        helper.succeed();
    }

    /** Uma máquina sem nada dentro continua sem components: empilha com as recém-feitas. */
    @GameTest(template = TEMPLATE)
    public static void plainMachinesUpgradeClean(GameTestHelper helper) {
        var mills = ModBlocks.PROCESSING.get(ProcessingMachine.LYSIS_MILL);
        ItemStack upgraded = upgrade(helper, new ItemStack(mills.get(SynapseTier.SPARKING).get()), SynapseTier.PULSING);
        helper.assertTrue(ItemStack.matches(upgraded, new ItemStack(mills.get(SynapseTier.PULSING).get())),
                "plain upgrade gave " + upgraded.getComponentsPatch());
        helper.succeed();
    }

    /** O cliente recebe a mesma receita: a prévia da bancada mostra o item certo. */
    @GameTest(template = TEMPLATE)
    public static void upgradeRecipesReachTheClient(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack old = loaded(ModBlocks.PROCESSING.get(ProcessingMachine.LYSIS_MILL).get(SynapseTier.SPARKING).get(),
                Augment.SPEED);
        CraftingInput input = grid(old, SynapseTier.PULSING);
        MachineUpgradeRecipe recipe = (MachineUpgradeRecipe) find(helper, input).orElseThrow().value();
        var codec = ModRecipes.MACHINE_UPGRADE_SERIALIZER.get().streamCodec();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        codec.encode(buffer, recipe);
        MachineUpgradeRecipe received = codec.decode(buffer);
        helper.assertTrue(received.matches(input, helper.getLevel()) && ItemStack.matches(
                received.assemble(input, registries), recipe.assemble(input, registries)), "recipe changed on sync");
        helper.succeed();
    }

    /** Do Sparking ao Cascading, conferindo o item em cada passo e a máquina colocada. */
    private static void assertChain(GameTestHelper helper, Map<SynapseTier, ? extends DeferredBlock<?>> machines,
            Augment augment) {
        ItemStack current = loaded(machines.get(SynapseTier.SPARKING), augment);
        for (SynapseTier tier : SynapseTier.CRAFTABLE) {
            if (tier == SynapseTier.SPARKING) {
                continue;
            }
            ItemStack upgraded = upgrade(helper, current, tier);
            Block block = machines.get(tier).get();
            helper.assertTrue(upgraded.is(block.asItem()) && upgraded.getCount() == 1, "crafted " + upgraded);
            helper.assertTrue(upgraded.getComponentsPatch().equals(current.getComponentsPatch()),
                    block + " kept only " + upgraded.getComponentsPatch());

            helper.setBlock(CENTER, Blocks.AIR);
            helper.setBlock(CENTER, block);
            MachineBlockEntity placed = helper.getBlockEntity(CENTER);
            placed.applyComponentsFromItemStack(upgraded);
            helper.assertTrue(placed.augments().count(augment) == 5, block + " lost its augments");
            helper.assertTrue(placed.getEnergyStorage().getEnergyStored() == 1_234, block + " lost its energy");
            helper.assertTrue(placed.config().equals(CONFIG), block + " lost its configuration");
            helper.assertTrue(!(placed instanceof ProcessingBlockEntity machine) || machine.stress().equals(STRESS),
                    block + " lost its stress");
            current = upgraded;
        }
    }

    /** Uma máquina com um pouco de tudo, como sai da Synaptic Wrench. */
    private static ItemStack loaded(ItemLike machine, Augment augment) {
        ItemStack stack = new ItemStack(machine);
        stack.set(ModDataComponents.AUGMENTS.get(),
                ItemContainerContents.fromItems(List.of(new ItemStack(ModItems.AUGMENTS.get(augment).get(), 5))));
        stack.set(ModDataComponents.ENERGY.get(), 1_234);
        stack.set(ModDataComponents.MACHINE_CONFIG.get(), CONFIG);
        stack.set(ModDataComponents.STRESS.get(), STRESS);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        return stack;
    }

    private static ItemStack upgrade(GameTestHelper helper, ItemStack old, SynapseTier tier) {
        CraftingInput input = grid(old, tier);
        return find(helper, input).map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private static Optional<RecipeHolder<CraftingRecipe>> find(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
    }

    private static CraftingInput grid(ItemStack old, SynapseTier tier) {
        ItemStack engram = new ItemStack(ModItems.ENGRAMS.get(tier).get());
        boolean generator = ModItems.GENERATORS.values().stream()
                .anyMatch(tiers -> tiers.values().stream().anyMatch(item -> old.is(item.get())));
        boolean hottest = tier == SynapseTier.CASCADING
                && old.is(ModItems.PROCESSING.get(ProcessingMachine.CATALYST_FURNACE).get(SynapseTier.SURGING).get());
        ItemStack alloy = new ItemStack(ModItems.ALLOY_INGOTS.get(generator ? SynapseAlloy.SYNAPTIC_COPPER
                : hottest ? SynapseAlloy.CORTICAL_ALLOY : SynapseAlloy.NEURAL_STEEL).get());
        ItemStack side = generator ? engram : ItemStack.EMPTY;
        return CraftingInput.of(3, 3, new ArrayList<>(
                List.of(alloy, engram, alloy, side, old, side, alloy, engram, alloy)));
    }
}
