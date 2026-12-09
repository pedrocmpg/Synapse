package dev.pedrocmpg.synapse.gametest;

import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.bundle.BundleLayout;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Synaptic Wrench, regra de drop e braços do bundle. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class WrenchAndDropGameTests {
    private static final String TEMPLATE = "empty_9x4x9";

    /** Silk touch mantém a energia; sem ele, o gerador dropa a si mesmo vazio. */
    @GameTest(template = TEMPLATE)
    public static void onlySilkTouchKeepsEnergyWhenMined(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        SimpleGeneratorBlockEntity generator = generator(helper, pos, 5000);

        ItemStack silkTouch = new ItemStack(Items.IRON_PICKAXE);
        silkTouch.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);

        ItemStack kept = onlyDrop(helper, generator, silkTouch);
        helper.assertTrue(kept.is(ModItems.SIMPLE_GENERATOR.get())
                && kept.getOrDefault(ModDataComponents.ENERGY.get(), 0) == 5000, "silk touch lost the energy");
        ItemStack plain = onlyDrop(helper, generator, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(plain.is(ModItems.SIMPLE_GENERATOR.get())
                && !plain.has(ModDataComponents.ENERGY.get()), "plain mining kept the energy");
        helper.succeed();
    }

    /** A wrench leva o gerador ao inventário com a energia; o combustível cai; recolocar devolve a energia. */
    @GameTest(template = TEMPLATE)
    public static void wrenchPicksUpGeneratorWithEnergy(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos pos = floor.above();
        generator(helper, pos, 5000).getInventory().setStackInSlot(SimpleGeneratorBlockEntity.FUEL_SLOT,
                new ItemStack(Items.COAL, 3));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        helper.assertTrue(wrench.is(Tags.Items.TOOLS_WRENCH), "wrench is not tagged c:tools/wrench");
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);

        useOnTop(helper, player, wrench, pos);
        helper.assertBlockPresent(ModBlocks.SIMPLE_GENERATOR.get(), pos);

        player.setShiftKeyDown(true);
        useOnTop(helper, player, wrench, pos);
        helper.assertBlockPresent(Blocks.AIR, pos);
        helper.assertItemEntityPresent(Items.COAL, pos, 2.0);
        ItemStack picked = player.getInventory().items.stream()
                .filter(stack -> stack.is(ModItems.SIMPLE_GENERATOR.get())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(picked.getOrDefault(ModDataComponents.ENERGY.get(), 0) == 5000,
                "generator not in the inventory with its energy: " + picked);

        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked);
        useOnTop(helper, player, picked, floor);
        helper.assertTrue(helper.getBlockEntity(pos) instanceof SimpleGeneratorBlockEntity placed
                && placed.getEnergyStorage().getEnergyStored() == 5000, "energy not restored on placement");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void wrenchPicksUpAxon(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7, 1, 1);
        placeAxon(helper, pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        player.setShiftKeyDown(true);

        useOnTop(helper, player, wrench, pos);
        helper.assertBlockPresent(Blocks.AIR, pos);
        helper.assertTrue(player.getInventory().countItem(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get()) == 1,
                "axon not in the inventory");
        helper.assertItemEntityNotPresent(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get(), pos, 2.0);
        helper.succeed();
    }

    /** Braços para axons e blocos com energia, que acompanham as mudanças e vão para o cliente. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void bundleArmsFollowNeighbours(GameTestHelper helper) {
        BlockPos axon = new BlockPos(3, 1, 7);
        placeAxon(helper, axon);
        placeAxon(helper, axon.east());
        generator(helper, axon.above(), 0);
        // Um bloco sem energia não ganha braço.
        helper.setBlock(axon.west(), Blocks.STONE);

        helper.runAtTickTime(5, () -> {
            assertArms(helper, axon, Direction.UP, Direction.EAST);
            assertArms(helper, axon.east(), Direction.WEST);

            ConduitBundleBlockEntity bundle = (ConduitBundleBlockEntity) helper.getBlockEntity(axon);
            var registries = helper.getLevel().registryAccess();
            ConduitBundleBlockEntity client = new ConduitBundleBlockEntity(bundle.getBlockPos(), bundle.getBlockState());
            client.handleUpdateTag(bundle.getUpdateTag(registries), registries);
            helper.assertTrue(client.layout().equals(bundle.layout()), "arms lost on the way to the client");
            helper.assertTrue(BlockEntity.loadStatic(bundle.getBlockPos(), bundle.getBlockState(),
                    bundle.saveWithFullMetadata(registries), registries) instanceof ConduitBundleBlockEntity,
                    "bundle does not load");

            helper.setBlock(axon.above(), Blocks.AIR);
            helper.setBlock(axon.east(), Blocks.AIR);
        });
        helper.runAtTickTime(10, () -> {
            assertArms(helper, axon);
            helper.succeed();
        });
    }

    private static void assertArms(GameTestHelper helper, BlockPos pos, Direction... expected) {
        ConduitBundleBlockEntity bundle = (ConduitBundleBlockEntity) helper.getBlockEntity(pos);
        BundleLayout.Segment segment = bundle.layout().segments().get(0);
        for (Direction direction : Direction.values()) {
            // As posições do teste não são giradas, então as direções relativas são as do mundo.
            helper.assertTrue(segment.connects(direction) == List.of(expected).contains(direction),
                    "wrong arm " + direction + " at " + pos);
        }
    }

    private static ItemStack onlyDrop(GameTestHelper helper, BlockEntity blockEntity, ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(blockEntity.getBlockState(), helper.getLevel(),
                blockEntity.getBlockPos(), blockEntity, null, tool);
        helper.assertTrue(drops.size() == 1, "expected one drop: " + drops);
        return drops.get(0);
    }

    private static SimpleGeneratorBlockEntity generator(GameTestHelper helper, BlockPos pos, int energy) {
        helper.setBlock(pos, ModBlocks.SIMPLE_GENERATOR.get());
        SimpleGeneratorBlockEntity generator = (SimpleGeneratorBlockEntity) helper.getBlockEntity(pos);
        generator.getEnergyStorage().setEnergy(energy);
        return generator;
    }

    private static void placeAxon(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get());
        ((ConduitBundleBlockEntity) helper.getBlockEntity(pos)).add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
    }

    private static void useOnTop(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(
                Vec3.atCenterOf(absolute).relative(Direction.UP, 0.5), Direction.UP, absolute, false)));
    }
}
