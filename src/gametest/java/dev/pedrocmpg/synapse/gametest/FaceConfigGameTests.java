package dev.pedrocmpg.synapse.gametest;

import java.util.List;
import java.util.Optional;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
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
import net.minecraft.world.item.DyeColor;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Modos, canais e configuração por face. A linha padrão é: bloco A, dois axons (para leste), bloco B.
 * O primeiro axon toca A pela face oeste; o segundo toca B pela face leste.
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class FaceConfigGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos A = new BlockPos(1, 1, 2);
    private static final BlockPos FIRST = A.east();
    private static final BlockPos SECOND = FIRST.east();
    private static final BlockPos B = SECOND.east();

    /** No automático, a rede puxa de quem só fornece, no limite do tier e sem perder energia. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void pullsFromPassiveSource(GameTestHelper helper) {
        line(helper);
        EnergyStorage source = TestEnergyBlocks.source(helper, A, 100_000);
        EnergyStorage sink = TestEnergyBlocks.sink(helper, B);

        int[] before = new int[1];
        helper.runAtTickTime(5, () -> before[0] = sink.getEnergyStored());
        helper.runAtTickTime(15, () -> {
            int gained = sink.getEnergyStored() - before[0];
            helper.assertTrue(gained == 10_000, "expected 1.000 FE/t, got in 10 ticks: " + gained);
            helper.assertTrue(source.getEnergyStored() + sink.getEnergyStored() == 100_000, "energy created or lost");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void modesControlTheFlow(GameTestHelper helper) {
        line(helper);
        EnergyStorage source = TestEnergyBlocks.source(helper, A, 100_000);
        EnergyStorage sink = TestEnergyBlocks.sink(helper, B);
        mode(helper, FIRST, Direction.WEST, FaceMode.OUTPUT);

        int[] before = new int[1];
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(sink.getEnergyStored() == 0, "an output face pulled energy");
            helper.assertTrue(face(helper, FIRST, Direction.WEST).receiveEnergy(100, false) == 0,
                    "an output face accepted pushed energy");
            mode(helper, FIRST, Direction.WEST, FaceMode.DISABLED);
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(sink.getEnergyStored() == 0, "a disabled face moved energy");
            helper.assertTrue(face(helper, FIRST, Direction.WEST) == null, "a disabled face has a capability");
            helper.assertTrue(!arm(helper, FIRST, Direction.WEST), "a disabled face has an arm");
            mode(helper, FIRST, Direction.WEST, FaceMode.BOTH);
            mode(helper, SECOND, Direction.EAST, FaceMode.INPUT);
        });
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(sink.getEnergyStored() == 0, "an input face delivered energy");
            mode(helper, SECOND, Direction.EAST, FaceMode.OUTPUT);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(sink.getEnergyStored() > 0, "nothing flowed from a both face to an output face");
            helper.assertTrue(arm(helper, FIRST, Direction.WEST), "the arm did not come back");
            before[0] = source.getEnergyStored();
            helper.succeed();
        });
    }

    /** Bateria entra como saída; duas faces "ambos" não trocam energia entre si. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void batteries(GameTestHelper helper) {
        line(helper);
        EnergyStorage full = TestEnergyBlocks.battery(helper, A, 50_000);
        EnergyStorage empty = TestEnergyBlocks.battery(helper, B, 0);

        helper.runAtTickTime(5, () -> {
            helper.assertTrue(full.getEnergyStored() == 50_000, "a battery was drained by default");
            mode(helper, FIRST, Direction.WEST, FaceMode.BOTH);
            mode(helper, SECOND, Direction.EAST, FaceMode.BOTH);
        });
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(full.getEnergyStored() == 50_000 && empty.getEnergyStored() == 0,
                    "two both faces traded energy");
            TestEnergyBlocks.sink(helper, SECOND.above());
        });
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(full.getEnergyStored() < 50_000, "the battery did not supply the consumer");
            helper.assertTrue(empty.getEnergyStored() == 0, "the other battery was charged by a both face");
            // Sem o consumidor, senão a segunda bateria repassa na hora o que receber.
            TestEnergyBlocks.remove(helper, SECOND.above());
            mode(helper, FIRST, Direction.WEST, FaceMode.INPUT);
        });
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(empty.getEnergyStored() > 0, "an input face did not charge a both face");
            helper.succeed();
        });
    }

    /** No automático, o que o vizinho empurra entra mesmo que ele também diga poder receber. */
    @GameTest(template = TEMPLATE)
    public static void automaticFaceAcceptsPushes(GameTestHelper helper) {
        line(helper);
        TestEnergyBlocks.battery(helper, A, 0);
        EnergyStorage sink = TestEnergyBlocks.sink(helper, B);
        helper.assertTrue(face(helper, FIRST, Direction.WEST).receiveEnergy(100, false) == 100
                && sink.getEnergyStored() == 100, "automatic face refused pushed energy");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void channelsSeparateFaces(GameTestHelper helper) {
        line(helper);
        TestEnergyBlocks.source(helper, A, 100_000);
        EnergyStorage white = TestEnergyBlocks.sink(helper, B);
        EnergyStorage red = TestEnergyBlocks.sink(helper, SECOND.above());
        channel(helper, SECOND, Direction.UP, DyeColor.RED);

        int[] before = new int[1];
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(white.getEnergyStored() > 0 && red.getEnergyStored() == 0,
                    "channel not respected: white " + white.getEnergyStored() + " red " + red.getEnergyStored());
            channel(helper, FIRST, Direction.WEST, DyeColor.RED);
            before[0] = white.getEnergyStored();
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(white.getEnergyStored() == before[0] && red.getEnergyStored() > 0,
                    "source did not switch channel");
            helper.succeed();
        });
    }

    /** Wrench num conduit: liga e desliga a conexão; entre dois conduits separa as redes. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void wrenchTogglesConnection(GameTestHelper helper) {
        line(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);

        helper.runAtTickTime(3, () -> {
            // No braço que vai para leste, clicado por cima: vale a face do braço, não a clicada.
            click(helper, player, wrench, FIRST, Direction.UP, new Vec3(14, 10, 8));
            helper.assertTrue(bundle(helper, FIRST).face(ConduitKind.ENERGY, Direction.EAST).disabled()
                    && bundle(helper, SECOND).face(ConduitKind.ENERGY, Direction.WEST).disabled(),
                    "both sides of the link should be disabled");
            helper.assertTrue(network(helper, FIRST) != network(helper, SECOND), "networks did not split");
        });
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(!arm(helper, FIRST, Direction.EAST) && !arm(helper, SECOND, Direction.WEST),
                    "arms still there");
            // Sem braço, clica-se no centro, na face voltada para o vizinho; aqui, do outro lado.
            click(helper, player, wrench, SECOND, Direction.WEST, new Vec3(6, 8, 8));
            helper.assertTrue(network(helper, FIRST) == network(helper, SECOND), "networks did not merge back");
            helper.assertTrue(bundle(helper, FIRST).face(ConduitKind.ENERGY, Direction.EAST).equals(FaceConfig.DEFAULT),
                    "face did not go back to automatic");
            helper.succeed();
        });
    }

    /** A configuração sobrevive ao NBT, à wrench e ao silk touch, e volta ao colocar o item. */
    @GameTest(template = TEMPLATE)
    public static void configIsSavedAndKeptOnTheItem(GameTestHelper helper) {
        BlockPos floor = new BlockPos(6, 1, 6);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos pos = floor.above();
        placeAxon(helper, pos);
        FaceConfig config = new FaceConfig(Optional.of(FaceMode.INPUT), DyeColor.LIME);
        bundle(helper, pos).setFace(ConduitKind.ENERGY, Direction.NORTH, config);
        ConduitBundleBlockEntity bundle = bundle(helper, pos);

        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(bundle.getBlockPos(), bundle.getBlockState(),
                bundle.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof ConduitBundleBlockEntity copy
                && copy.face(ConduitKind.ENERGY, Direction.NORTH).equals(config), "config lost on save/load");

        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        helper.assertTrue(drop(helper, bundle, silk).has(ModDataComponents.SIDE_CONFIG.get()),
                "silk touch lost the config");
        helper.assertTrue(!drop(helper, bundle, ItemStack.EMPTY).has(ModDataComponents.SIDE_CONFIG.get()),
                "plain mining kept the config");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        player.setShiftKeyDown(true);
        click(helper, player, wrench, pos, Direction.UP, new Vec3(8, 10, 8));
        ItemStack picked = player.getInventory().items.stream()
                .filter(stack -> stack.is(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(picked.has(ModDataComponents.SIDE_CONFIG.get()), "wrench lost the config");

        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, picked);
        click(helper, player, picked, floor, Direction.UP, new Vec3(8, 16, 8));
        helper.assertTrue(bundle(helper, pos).face(ConduitKind.ENERGY, Direction.NORTH).equals(config),
                "config not restored on placement");
        helper.assertTrue(bundle(helper, pos).components().isEmpty(), "component duplicated on the block entity");
        helper.succeed();
    }

    /** Os botões da GUI mudam a face no servidor. */
    @GameTest(template = TEMPLATE)
    public static void menuButtonsConfigureTheFace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 1, 1);
        placeAxon(helper, pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(pos.above())));
        ConduitFaceMenu menu = new ConduitFaceMenu(1, player.getInventory(), bundle(helper, pos), ConduitKind.ENERGY, Direction.UP);
        helper.assertTrue(menu.stillValid(player), "menu invalid next to the bundle");

        menu.clickMenuButton(player, ConduitFaceMenu.modeButton(FaceMode.BOTH));
        menu.clickMenuButton(player, ConduitFaceMenu.channelButton(DyeColor.BLUE));
        helper.assertTrue(bundle(helper, pos).face(ConduitKind.ENERGY, Direction.UP)
                .equals(new FaceConfig(Optional.of(FaceMode.BOTH), DyeColor.BLUE)), "buttons had no effect");
        helper.assertTrue(menu.mode() == FaceMode.BOTH && menu.channel() == DyeColor.BLUE, "menu shows stale data");
        helper.assertTrue(!menu.clickMenuButton(player, 99), "accepted an unknown button");
        helper.succeed();
    }

    private static void line(GameTestHelper helper) {
        placeAxon(helper, FIRST);
        placeAxon(helper, SECOND);
    }

    private static void placeAxon(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get());
        bundle(helper, pos).add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
    }

    private static ConduitBundleBlockEntity bundle(GameTestHelper helper, BlockPos pos) {
        return (ConduitBundleBlockEntity) helper.getBlockEntity(pos);
    }

    private static void mode(GameTestHelper helper, BlockPos pos, Direction side, FaceMode mode) {
        ConduitBundleBlockEntity bundle = bundle(helper, pos);
        bundle.setFace(ConduitKind.ENERGY, side, bundle.face(ConduitKind.ENERGY, side).withMode(Optional.of(mode)));
    }

    private static void channel(GameTestHelper helper, BlockPos pos, Direction side, DyeColor channel) {
        ConduitBundleBlockEntity bundle = bundle(helper, pos);
        bundle.setFace(ConduitKind.ENERGY, side, bundle.face(ConduitKind.ENERGY, side).withChannel(channel));
    }

    private static IEnergyStorage face(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
    }

    private static boolean arm(GameTestHelper helper, BlockPos pos, Direction side) {
        return bundle(helper, pos).layout().segments().get(0).connects(side);
    }

    private static Object network(GameTestHelper helper, BlockPos pos) {
        return ConduitNetworkManager.get(helper.getLevel()).networkAt(ConduitKind.ENERGY, helper.absolutePos(pos));
    }

    private static ItemStack drop(GameTestHelper helper, ConduitBundleBlockEntity bundle, ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(bundle.getBlockState(), helper.getLevel(), bundle.getBlockPos(),
                bundle, null, tool);
        helper.assertTrue(drops.size() == 1, "expected one drop: " + drops);
        return drops.get(0);
    }

    /** Usa o item no ponto {@code pixel} (0 a 16) do bloco. */
    private static void click(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos, Direction face,
            Vec3 pixel) {
        BlockPos absolute = helper.absolutePos(pos);
        Vec3 point = Vec3.atLowerCornerOf(absolute).add(pixel.scale(1 / 16.0));
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(point, face, absolute, false)));
    }
}
