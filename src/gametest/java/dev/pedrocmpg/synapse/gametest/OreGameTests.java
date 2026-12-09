package dev.pedrocmpg.synapse.gametest;

import java.util.ArrayList;
import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Minérios: picareta, drops, tags, receitas (e a falta de fundição) e geração no mundo. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class OreGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final List<Item> PICKAXES = List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE,
            Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE);

    @GameTest(template = TEMPLATE)
    public static void eachOreNeedsItsPickaxe(GameTestHelper helper) {
        int[] minimum = {1, 2, 3, 4};
        for (SynapseOre ore : SynapseOre.values()) {
            for (Block block : List.of(ModBlocks.ORES.get(ore).get(), ModBlocks.RAW_BLOCKS.get(ore).get())) {
                for (int i = 0; i < PICKAXES.size(); i++) {
                    boolean correct = new ItemStack(PICKAXES.get(i)).isCorrectToolForDrops(block.defaultBlockState());
                    helper.assertTrue(correct == i >= minimum[ore.ordinal()],
                            block + " with " + PICKAXES.get(i) + ": " + correct);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void oresDropRawMaterialOrThemselves(GameTestHelper helper) {
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack plain = new ItemStack(Items.NETHERITE_PICKAXE);
        ItemStack silk = plain.copy();
        silk.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        ItemStack fortune = plain.copy();
        fortune.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 3);

        for (SynapseOre ore : SynapseOre.values()) {
            BlockState state = ModBlocks.ORES.get(ore).get().defaultBlockState();
            Item raw = ModItems.RAW_MATERIALS.get(ore).get();
            assertDrop(helper, state, plain, raw, 1);
            assertDrop(helper, state, silk, ModItems.ORES.get(ore).get(), 1);
            int most = 0;
            for (int i = 0; i < 200; i++) {
                ItemStack drop = drops(helper, state, fortune).get(0);
                helper.assertTrue(drop.is(raw), "fortune dropped " + drop);
                most = Math.max(most, drop.getCount());
            }
            helper.assertTrue(most > 1 && most <= 4, ore + " fortune III gave at most " + most);
            assertDrop(helper, ModBlocks.RAW_BLOCKS.get(ore).get().defaultBlockState(), plain,
                    ModItems.RAW_BLOCKS.get(ore).get(), 1);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void commonTagsAreFilled(GameTestHelper helper) {
        for (SynapseOre ore : SynapseOre.values()) {
            BlockState state = ModBlocks.ORES.get(ore).get().defaultBlockState();
            ItemStack oreItem = new ItemStack(ModItems.ORES.get(ore).get());
            ItemStack raw = new ItemStack(ModItems.RAW_MATERIALS.get(ore).get());
            ItemStack rawBlock = new ItemStack(ModItems.RAW_BLOCKS.get(ore).get());
            helper.assertTrue(state.is(ore.oresBlockTag()) && state.is(Tags.Blocks.ORES)
                    && ore.host().groundTag().map(state::is).orElse(true), "block tags of " + ore);
            helper.assertTrue(oreItem.is(ore.oresItemTag()) && oreItem.is(Tags.Items.ORES), "ore item tags of " + ore);
            helper.assertTrue(raw.is(ore.rawTag()) && raw.is(Tags.Items.RAW_MATERIALS), "raw tags of " + ore);
            helper.assertTrue(rawBlock.is(ore.storageItemTag()) && rawBlock.is(Tags.Items.STORAGE_BLOCKS)
                    && ModBlocks.RAW_BLOCKS.get(ore).get().defaultBlockState().is(ore.storageBlockTag()),
                    "storage tags of " + ore);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void craftingRecipesWork(GameTestHelper helper) {
        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack none = ItemStack.EMPTY;
        ItemStack dendrite = new ItemStack(ModItems.RAW_MATERIALS.get(SynapseOre.DENDRITE).get());

        assertCraft(helper, 3, List.of(copper, redstone, copper, copper, dendrite, copper, copper, redstone, copper),
                ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get(), 8);
        assertCraft(helper, 3, List.of(iron, none, iron, none, dendrite, none, none, iron, none),
                ModItems.SYNAPTIC_WRENCH.get(), 1);
        for (SynapseOre ore : SynapseOre.values()) {
            Item raw = ModItems.RAW_MATERIALS.get(ore).get();
            Item block = ModItems.RAW_BLOCKS.get(ore).get();
            List<ItemStack> nine = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                nine.add(new ItemStack(raw));
            }
            assertCraft(helper, 3, nine, block, 1);
            assertCraft(helper, 1, List.of(new ItemStack(block)), raw, 9);
        }
        helper.succeed();
    }

    /** Nenhuma receita de fornalha, de qualquer mod carregado, aceita o bruto, o bloco dele ou o minério. */
    @GameTest(template = TEMPLATE)
    public static void rawMaterialsCannotBeSmelted(GameTestHelper helper) {
        List<RecipeHolder<? extends AbstractCookingRecipe>> cooking = new ArrayList<>();
        var recipes = helper.getLevel().getRecipeManager();
        cooking.addAll(recipes.getAllRecipesFor(RecipeType.SMELTING));
        cooking.addAll(recipes.getAllRecipesFor(RecipeType.BLASTING));
        cooking.addAll(recipes.getAllRecipesFor(RecipeType.SMOKING));
        cooking.addAll(recipes.getAllRecipesFor(RecipeType.CAMPFIRE_COOKING));
        helper.assertTrue(!cooking.isEmpty(), "no cooking recipes loaded");

        for (SynapseOre ore : SynapseOre.values()) {
            for (Item item : List.of(ModItems.RAW_MATERIALS.get(ore).get(), ModItems.RAW_BLOCKS.get(ore).get(),
                    ModItems.ORES.get(ore).get())) {
                for (var recipe : cooking) {
                    for (Ingredient ingredient : recipe.value().getIngredients()) {
                        helper.assertTrue(!ingredient.test(new ItemStack(item)), item + " smelts: " + recipe.id());
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void oresAreAddedToTheRightBiomes(GameTestHelper helper) {
        assertOres(helper, Biomes.PLAINS, SynapseOre.DENDRITE, SynapseOre.AXONITE);
        assertOres(helper, Biomes.DEEP_DARK, SynapseOre.DENDRITE, SynapseOre.AXONITE);
        assertOres(helper, Biomes.NETHER_WASTES, SynapseOre.MYELITE);
        assertOres(helper, Biomes.BASALT_DELTAS, SynapseOre.MYELITE);
        assertOres(helper, Biomes.END_HIGHLANDS, SynapseOre.CORTEXITE);
        assertOres(helper, Biomes.END_MIDLANDS, SynapseOre.CORTEXITE);
        assertOres(helper, Biomes.THE_END);
        helper.succeed();
    }

    /** Gera chunks de verdade: há Myelite no Nether e Cortexite só longe da ilha do dragão. */
    @GameTest(template = TEMPLATE, batch = "worldgen", timeoutTicks = 400)
    public static void netherAndEndGenerateTheirOres(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        ServerLevel end = server.getLevel(Level.END);

        int myelite = count(nether, SynapseOre.MYELITE, 0, 0, 6);
        int mainIsland = count(end, SynapseOre.CORTEXITE, -4, -4, 8);
        // Anel das ilhas externas, a partir de uns 1200 blocos do centro.
        int outer = 0;
        int outerChunks = 0;
        for (int x = 80; x < 140 && outerChunks < 64; x += 4) {
            if (end.getBiome(new BlockPos(x * 16 + 32, 60, 32)).is(Biomes.END_HIGHLANDS)) {
                outer += count(end, SynapseOre.CORTEXITE, x, 0, 4);
                outerChunks += 16;
            }
        }
        Synapse.LOGGER.info("Worldgen: myelite {} in 36 nether chunks; cortexite {} in {} outer End chunks, {} on the "
                + "main island", myelite, outer, outerChunks, mainIsland);
        helper.assertTrue(myelite > 0, "no myelite in the Nether");
        helper.assertTrue(outer > 0, "no cortexite on the outer islands");
        helper.assertTrue(mainIsland == 0, "cortexite on the dragon island: " + mainIsland);
        helper.succeed();
    }

    /** Blocos do minério num quadrado de {@code size} chunks, gerando os que faltarem. */
    private static int count(ServerLevel level, SynapseOre ore, int chunkX, int chunkZ, int size) {
        Block block = ModBlocks.ORES.get(ore).get();
        int[] total = new int[1];
        for (int x = chunkX; x < chunkX + size; x++) {
            for (int z = chunkZ; z < chunkZ + size; z++) {
                LevelChunk chunk = level.getChunk(x, z);
                for (LevelChunkSection section : chunk.getSections()) {
                    section.getStates().count((state, amount) -> {
                        if (state.is(block)) {
                            total[0] += amount;
                        }
                    });
                }
            }
        }
        return total[0];
    }

    private static void assertOres(GameTestHelper helper, ResourceKey<Biome> biome, SynapseOre... expected) {
        List<String> found = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(biome)
                .getGenerationSettings().features().stream()
                .flatMap(step -> step.stream())
                .flatMap(feature -> feature.unwrapKey().stream())
                .map(key -> key.location())
                .filter(id -> id.getNamespace().equals(Synapse.MODID))
                .map(ResourceLocation::getPath)
                .sorted().toList();
        List<String> wanted = java.util.Arrays.stream(expected).map(SynapseOre::oreId).sorted().toList();
        helper.assertTrue(found.equals(wanted), biome.location() + " has " + found + ", expected " + wanted);
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockState state, ItemStack tool) {
        return Block.getDrops(state, helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), null, null, tool);
    }

    private static void assertDrop(GameTestHelper helper, BlockState state, ItemStack tool, Item item, int count) {
        List<ItemStack> drops = drops(helper, state, tool);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == count,
                state + " dropped " + drops);
    }

    static void assertCraft(GameTestHelper helper, int width, List<ItemStack> grid, Item result, int count) {
        CraftingInput input = CraftingInput.of(width, grid.size() / width, grid);
        Level level = helper.getLevel();
        ItemStack crafted = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(crafted.is(result) && crafted.getCount() == count, "expected " + result + ", got " + crafted);
    }
}
