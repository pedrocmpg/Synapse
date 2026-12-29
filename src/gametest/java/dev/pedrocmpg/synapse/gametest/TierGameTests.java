package dev.pedrocmpg.synapse.gametest;

import java.util.ArrayList;
import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Axons por tier, regra de drop dos blocos com tier e as receitas da Etapa 5. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class TierGameTests {
    private static final String TEMPLATE = "empty_9x4x9";

    @GameTest(template = TEMPLATE)
    public static void minedTieredBlocksDropTheirMainMaterial(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack silkTouch = new ItemStack(Items.IRON_PICKAXE);
        silkTouch.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        BlockPos pos = new BlockPos(4, 1, 4);

        Item previous = ModItems.RAW_MATERIALS.get(SynapseOre.DENDRITE).get();
        for (SynapseTier tier : SynapseTier.CRAFTABLE) {
            Block pylon = ModBlocks.PYLONS.get(tier).get();
            assertDrop(helper, pos, pylon, pickaxe, previous);
            assertDrop(helper, pos, pylon, silkTouch, pylon.asItem());
            previous = ModItems.ENGRAMS.get(tier).get();

            for (GeneratorType type : GeneratorType.values()) {
                Block generator = ModBlocks.GENERATORS.get(type).get(tier).get();
                assertDrop(helper, pos, generator, pickaxe, ModItems.ENGRAMS.get(tier).get());
                assertDrop(helper, pos, generator, silkTouch, generator.asItem());
            }
        }
        for (GeneratorType type : GeneratorType.values()) {
            Block epiphanic = ModBlocks.GENERATORS.get(type).get(SynapseTier.EPIPHANIC).get();
            assertDrop(helper, pos, epiphanic, pickaxe, epiphanic.asItem());
        }

        // Com silk touch a energia vai junto; sem ele, o material vem limpo.
        helper.setBlock(pos, generator(GeneratorType.NERVE_SIPHON, SynapseTier.PULSING));
        GeneratorBlockEntity siphon = helper.getBlockEntity(pos);
        siphon.getEnergyStorage().setEnergy(5000);
        helper.assertTrue(onlyDrop(helper, siphon, silkTouch)
                .getOrDefault(ModDataComponents.ENERGY.get(), 0) == 5000, "silk touch lost the energy");
        helper.assertTrue(!onlyDrop(helper, siphon, pickaxe).has(ModDataComponents.ENERGY.get()),
                "the material kept the energy");
        helper.assertTrue(siphon.wrenchItems().get(0).getOrDefault(ModDataComponents.ENERGY.get(), 0) == 5000,
                "wrench lost the energy");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void axonsAlwaysDropThemselves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        for (ConduitKind kind : ConduitKind.values()) {
            ModItems.axons(kind).forEach((tier, axon) -> {
                helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
                ConduitBundleBlockEntity bundle = placeAxon(helper, pos, kind, tier);
                ItemStack drop = onlyDrop(helper, bundle, new ItemStack(Items.IRON_PICKAXE));
                helper.assertTrue(drop.is(axon.get()), tier + " " + kind + " axon dropped " + drop);
            });
        }
        helper.succeed();
    }

    /** Sparking ao lado de Pulsing: sem braço, sem rede em comum e sem energia, nem forçando a face. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void differentTiersDoNotConnect(GameTestHelper helper) {
        BlockPos left = new BlockPos(3, 1, 3);
        BlockPos right = left.east();
        TestEnergyBlocks.source(helper, left.west(), 50_000);
        EnergyStorage sink = TestEnergyBlocks.sink(helper, right.east());
        ConduitBundleBlockEntity sparking = placeAxon(helper, left, SynapseTier.SPARKING);
        ConduitBundleBlockEntity pulsing = placeAxon(helper, right, SynapseTier.PULSING);

        helper.runAtTickTime(10, () -> {
            helper.assertTrue(sink.getEnergyStored() == 0, "energy crossed tiers");
            helper.assertTrue(!sparking.isLink(ConduitKind.ENERGY, Direction.EAST)
                    && !pulsing.isLink(ConduitKind.ENERGY, Direction.WEST), "linked across tiers");
            helper.assertTrue(!sparking.layout().segments().get(0).connects(Direction.EAST)
                    && !pulsing.layout().segments().get(0).connects(Direction.WEST), "arm across tiers");
            sparking.setFace(ConduitKind.ENERGY, Direction.EAST,
                    FaceConfig.DEFAULT.withMode(java.util.Optional.of(FaceMode.OUTPUT)));
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(sink.getEnergyStored() == 0, "forced output leaked across tiers");
            // Trocar o tier do da direita liga a linha.
            pulsing.add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
            sparking.setFace(ConduitKind.ENERGY, Direction.EAST, FaceConfig.DEFAULT);
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(sink.getEnergyStored() > 0, "same tier did not connect");
            helper.succeed();
        });
    }

    /** Outro tier no bundle substitui o atual, devolve o antigo e mantém a configuração. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void anotherTierReplacesTheAxon(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 6);
        TestEnergyBlocks.bigSource(helper, pos.west(), 2_000_000);
        EnergyStorage sink = TestEnergyBlocks.bigSink(helper, pos.east());
        ConduitBundleBlockEntity bundle = placeAxon(helper, pos, SynapseTier.SPARKING);
        FaceConfig marked = FaceConfig.DEFAULT.withMode(java.util.Optional.of(FaceMode.DISABLED));
        bundle.setFace(ConduitKind.ENERGY, Direction.UP, marked);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack pulsing = new ItemStack(ModItems.ENERGY_AXONS.get(SynapseTier.PULSING).get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, pulsing);
        BlockPos absolute = helper.absolutePos(pos);
        pulsing.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, pulsing,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));

        helper.assertTrue(bundle.conduit(ConduitKind.ENERGY).tier() == SynapseTier.PULSING, "not replaced");
        helper.assertTrue(pulsing.getCount() == 1, "new axon not consumed");
        helper.assertTrue(player.getInventory().countItem(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get()) == 1,
                "old axon returned missing");
        helper.assertTrue(bundle.face(ConduitKind.ENERGY, Direction.UP).equals(marked), "face config lost");
        helper.assertTrue(!bundle.canAdd(ModItems.ENERGY_AXONS.get(SynapseTier.PULSING).get()), "same tier twice");

        int[] before = new int[1];
        helper.runAtTickTime(5, () -> before[0] = sink.getEnergyStored());
        helper.runAtTickTime(15, () -> {
            int moved = sink.getEnergyStored() - before[0];
            helper.assertTrue(moved == 100_000, "pulsing rate in 10 ticks: " + moved);
            bundle.add(ModItems.ENERGY_AXONS.get(SynapseTier.EPIPHANIC).get(), bundle.sideConfig(ConduitKind.ENERGY));
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(sink.getEnergyStored() == 2_000_000,
                    "epiphanic did not move everything: " + sink.getEnergyStored());
            helper.succeed();
        });
    }

    /** A curva própria dos axons (1.000 / 10.000 / 100.000 / 1.000.000 FE/t por conexão) e o Epiphanic ilimitado. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void energyAxonRatesFollowTheirOwnCurve(GameTestHelper helper) {
        int[] expected = {1_000, 10_000, 100_000, 1_000_000};
        EnergyStorage[] sinks = new EnergyStorage[SynapseTier.CRAFTABLE.size()];
        for (int i = 0; i < sinks.length; i++) {
            BlockPos axon = new BlockPos(3, 1, 1 + i);
            TestEnergyBlocks.bigSource(helper, axon.west(), 1_500_000_000);
            sinks[i] = TestEnergyBlocks.bigSink(helper, axon.east());
            placeAxon(helper, axon, SynapseTier.CRAFTABLE.get(i));
        }
        BlockPos epiphanic = new BlockPos(3, 1, 6);
        TestEnergyBlocks.bigSource(helper, epiphanic.west(), 1_500_000_000);
        EnergyStorage unlimited = TestEnergyBlocks.bigSink(helper, epiphanic.east());
        placeAxon(helper, epiphanic, SynapseTier.EPIPHANIC);

        int[] before = new int[sinks.length];
        helper.runAtTickTime(5, () -> {
            for (int i = 0; i < sinks.length; i++) {
                before[i] = sinks[i].getEnergyStored();
            }
        });
        helper.runAtTickTime(15, () -> {
            for (int i = 0; i < sinks.length; i++) {
                int moved = sinks[i].getEnergyStored() - before[i];
                helper.assertTrue(moved == expected[i] * 10, SynapseTier.CRAFTABLE.get(i) + " moved " + moved);
            }
            helper.assertTrue(unlimited.getEnergyStored() > 1_000_000_000, "epiphanic is limited");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void generatorAndAxonRecipesWork(GameTestHelper helper) {
        ItemStack none = ItemStack.EMPTY;
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        ItemStack engram = new ItemStack(ModItems.ENGRAMS.get(SynapseTier.SPARKING).get());
        craft(helper, List.of(none, engram, none, iron, new ItemStack(Items.SCULK_SENSOR), iron, iron, redstone, iron),
                sparking(GeneratorType.SCULK_TRANSDUCER), 1);
        ItemStack bars = new ItemStack(Items.IRON_BARS);
        craft(helper, List.of(bars, engram, bars, bars, new ItemStack(Items.FERMENTED_SPIDER_EYE), bars, iron,
                redstone, iron), sparking(GeneratorType.NERVE_SIPHON), 1);
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        craft(helper, List.of(iron, engram, iron, bottle, new ItemStack(Items.FURNACE), bottle, iron, redstone, iron),
                sparking(GeneratorType.ENGRAM_BURNER), 1);

        for (SynapseTier tier : SynapseTier.CRAFTABLE) {
            if (tier.previous().isEmpty()) {
                continue;
            }
            SynapseTier lower = tier.previous().get();
            ItemStack upgrade = new ItemStack(ModItems.ENGRAMS.get(tier).get());
            ItemStack axon = new ItemStack(ModItems.ENERGY_AXONS.get(lower).get());
            ItemStack copper = new ItemStack(ModItems.ALLOY_INGOTS.get(SynapseAlloy.SYNAPTIC_COPPER).get());
            List<ItemStack> ring = new ArrayList<>(java.util.Collections.nCopies(9, axon));
            ring.set(4, upgrade);
            // Do Surging em diante, dois dos axons dão lugar a Synaptic Copper.
            if (tier != SynapseTier.PULSING) {
                ring.set(3, copper);
                ring.set(5, copper);
            }
            craft(helper, ring, ModItems.ENERGY_AXONS.get(tier).get(), 8);
            for (GeneratorType type : GeneratorType.values()) {
                ItemStack old = new ItemStack(ModItems.GENERATORS.get(type).get(lower).get());
                craft(helper, List.of(copper, upgrade, copper, upgrade, old, upgrade, copper, upgrade, copper),
                        ModItems.GENERATORS.get(type).get(tier).get(), 1);
            }
        }
        helper.succeed();
    }

    private static Item sparking(GeneratorType type) {
        return ModItems.GENERATORS.get(type).get(SynapseTier.SPARKING).get();
    }

    private static void craft(GameTestHelper helper, List<ItemStack> grid, Item result, int count) {
        OreGameTests.assertCraft(helper, 3, grid, result, count);
    }

    private static Block generator(GeneratorType type, SynapseTier tier) {
        return ModBlocks.GENERATORS.get(type).get(tier).get();
    }

    private static void assertDrop(GameTestHelper helper, BlockPos pos, Block block, ItemStack tool, Item expected) {
        helper.setBlock(pos, block);
        BlockPos absolute = helper.absolutePos(pos);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), absolute,
                helper.getLevel().getBlockEntity(absolute), null, tool);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(expected) && drops.get(0).getCount() == 1,
                block + " should drop " + expected + ", got " + drops);
    }

    private static ItemStack onlyDrop(GameTestHelper helper, BlockEntity blockEntity, ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(blockEntity.getBlockState(), helper.getLevel(),
                blockEntity.getBlockPos(), blockEntity, null, tool);
        helper.assertTrue(drops.size() == 1, "expected one drop: " + drops);
        return drops.get(0);
    }

    private static ConduitBundleBlockEntity placeAxon(GameTestHelper helper, BlockPos pos, SynapseTier tier) {
        return placeAxon(helper, pos, ConduitKind.ENERGY, tier);
    }

    private static ConduitBundleBlockEntity placeAxon(GameTestHelper helper, BlockPos pos, ConduitKind kind,
            SynapseTier tier) {
        helper.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get());
        ConduitBundleBlockEntity bundle = helper.getBlockEntity(pos);
        bundle.add(ModItems.axons(kind).get(tier).get());
        return bundle;
    }
}
