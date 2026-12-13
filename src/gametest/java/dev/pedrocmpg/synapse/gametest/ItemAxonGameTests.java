package dev.pedrocmpg.synapse.gametest;

import java.util.List;
import java.util.Optional;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.Distribution;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.item.FilterConfig;
import dev.pedrocmpg.synapse.conduit.item.ReceptorItem;
import dev.pedrocmpg.synapse.conduit.item.ReceptorMenu;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Item Axon com baús vanilla: extração e entrega, velocidade por tier, distribuição, prioridade, filtros,
 * redstone e tiers que não se conectam. A velocidade é contada em inteiros, então as contagens são exatas.
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ItemAxonGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final int CHEST_SIZE = 27;

    // ---------------------------------------------------------------- extração, entrega e velocidade

    /** Input extrai, output entrega; o modo automático só entrega e nada se perde. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void extractsFromInputAndDeliversToOutput(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        BlockPos target = new BlockPos(3, 1, 1);
        Container from = chest(helper, source);
        Container to = chest(helper, target);
        fill(from, Items.COBBLESTONE, 1);
        to.setItem(0, new ItemStack(Items.DIRT, 5));
        ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(2, 1, 1), SynapseTier.SPARKING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        // O lado leste fica no automático, que só entrega.

        helper.runAtTickTime(60, () -> {
            int moved = count(to, Items.COBBLESTONE);
            helper.assertTrue(moved > 0 && count(from, Items.COBBLESTONE) + moved == 64, "moved " + moved);
            helper.assertTrue(count(to, Items.DIRT) == 5 && count(from, Items.DIRT) == 0,
                    "an automatic face extracted");
            helper.assertTrue(bundle.itemPorts().mode(Direction.EAST) == FaceMode.OUTPUT, "automatic is not output");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(new BlockPos(2, 1, 1)), Direction.UP) == null,
                    "the bundle exposes an item capability");
            helper.succeed();
        });
    }

    /** Itens por segundo de cada tier, em 40 ticks, depois do primeiro lote; o Epiphanic esvazia a origem. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void speedFollowsTheTier(GameTestHelper helper) {
        List<SynapseTier> tiers = SynapseTier.WITH_CONTENT;
        int[] expected = {8, 32, 128, 512};
        Container[] targets = new Container[tiers.size()];
        for (int i = 0; i < tiers.size(); i++) {
            int z = 1 + i;
            fill(chest(helper, new BlockPos(1, 1, z)), Items.COBBLESTONE, CHEST_SIZE);
            targets[i] = chest(helper, new BlockPos(3, 1, z));
            ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(2, 1, z), tiers.get(i));
            mode(bundle, Direction.WEST, FaceMode.INPUT);
            mode(bundle, Direction.EAST, FaceMode.OUTPUT);
        }
        int[] before = new int[tiers.size()];
        helper.runAtTickTime(10, () -> {
            for (int i = 0; i < before.length; i++) {
                before[i] = count(targets[i], Items.COBBLESTONE);
            }
        });
        helper.runAtTickTime(50, () -> {
            for (int i = 0; i < expected.length; i++) {
                int moved = count(targets[i], Items.COBBLESTONE) - before[i];
                helper.assertTrue(moved == expected[i], tiers.get(i) + " moved " + moved + " in 40 ticks");
            }
            int epiphanic = tiers.size() - 1;
            helper.assertTrue(count(targets[epiphanic], Items.COBBLESTONE) == CHEST_SIZE * 64,
                    "epiphanic moved " + count(targets[epiphanic], Items.COBBLESTONE));
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- distribuição e prioridade

    /** Round-robin: os dois destinos recebem a mesma quantidade (no máximo 1 item de diferença). */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void roundRobinSplitsEvenly(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 1, 4);
        fill(chest(helper, center.west()), Items.COBBLESTONE, CHEST_SIZE);
        Container north = chest(helper, center.north());
        Container south = chest(helper, center.south());
        ConduitBundleBlockEntity bundle = axon(helper, center, SynapseTier.CASCADING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        mode(bundle, Direction.NORTH, FaceMode.OUTPUT);
        mode(bundle, Direction.SOUTH, FaceMode.OUTPUT);

        helper.runAtTickTime(20, () -> {
            int a = count(north, Items.COBBLESTONE);
            int b = count(south, Items.COBBLESTONE);
            helper.assertTrue(a > 100 && b > 100 && Math.abs(a - b) <= 1, "uneven split: " + a + " " + b);
            helper.succeed();
        });
    }

    /** Nearest first: o destino de 0 axons enche antes de o de 2 axons receber algo. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void nearestFirstFillsTheClosestDestinationFirst(GameTestHelper helper) {
        BlockPos near = new BlockPos(2, 1, 4);
        fill(chest(helper, near.west()), Items.COBBLESTONE, CHEST_SIZE);
        Container closest = chest(helper, near.north());
        fill(closest, Items.COBBLESTONE, CHEST_SIZE - 1);
        BlockPos farBundle = new BlockPos(4, 1, 4);
        axon(helper, new BlockPos(3, 1, 4), SynapseTier.CASCADING);
        ConduitBundleBlockEntity far = axon(helper, farBundle, SynapseTier.CASCADING);
        Container farthest = chest(helper, farBundle.south());
        ConduitBundleBlockEntity origin = axon(helper, near, SynapseTier.CASCADING);
        mode(origin, Direction.WEST, FaceMode.INPUT, Distribution.NEAREST_FIRST);
        mode(origin, Direction.NORTH, FaceMode.OUTPUT);
        mode(far, Direction.SOUTH, FaceMode.OUTPUT);

        helper.runAtTickTime(4, () -> {
            helper.assertTrue(count(closest, Items.COBBLESTONE) > (CHEST_SIZE - 1) * 64
                    && count(closest, Items.COBBLESTONE) < CHEST_SIZE * 64
                    && count(farthest, Items.COBBLESTONE) == 0,
                    "the far one received before the near one was full: " + count(farthest, Items.COBBLESTONE));
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(closest, Items.COBBLESTONE) == CHEST_SIZE * 64
                    && count(farthest, Items.COBBLESTONE) > 100, "far: " + count(farthest, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /** A prioridade maior recebe primeiro, mesmo com round-robin; depois o resto vai para a menor. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void higherPriorityReceivesFirst(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 1, 4);
        fill(chest(helper, center.west()), Items.COBBLESTONE, CHEST_SIZE);
        Container low = chest(helper, center.north());
        Container high = chest(helper, center.south());
        fill(high, Items.COBBLESTONE, CHEST_SIZE - 1);
        ConduitBundleBlockEntity bundle = axon(helper, center, SynapseTier.CASCADING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        mode(bundle, Direction.NORTH, FaceMode.OUTPUT);
        bundle.setFace(ConduitKind.ITEM, Direction.SOUTH,
                FaceConfig.DEFAULT.withMode(Optional.of(FaceMode.OUTPUT)).withPriority(5));

        helper.runAtTickTime(4, () -> helper.assertTrue(count(low, Items.COBBLESTONE) == 0
                && count(high, Items.COBBLESTONE) > (CHEST_SIZE - 1) * 64,
                "low priority received first: " + count(low, Items.COBBLESTONE)));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(high, Items.COBBLESTONE) == CHEST_SIZE * 64 && count(low, Items.COBBLESTONE) > 100,
                    "overflow to the low priority: " + count(low, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /**
     * Uma curva em torno de um baú: uma face de input e uma de output tocam o mesmo baú. Ele não pode alimentar a
     * si mesmo; tudo o que sai dele vai para o destino de verdade.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void aSourceDoesNotFeedItselfThroughAnotherFace(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(4, 1, 4);
        Container source = chest(helper, chestPos);
        fill(source, Items.COBBLESTONE, CHEST_SIZE);
        Container target = chest(helper, new BlockPos(2, 1, 3));
        ConduitBundleBlockEntity west = axon(helper, chestPos.west(), SynapseTier.CASCADING);
        ConduitBundleBlockEntity corner = axon(helper, new BlockPos(3, 1, 3), SynapseTier.CASCADING);
        ConduitBundleBlockEntity north = axon(helper, chestPos.north(), SynapseTier.CASCADING);
        mode(west, Direction.EAST, FaceMode.INPUT);
        // O automático da face que toca o mesmo baú só entrega.
        mode(corner, Direction.WEST, FaceMode.OUTPUT);

        helper.runAtTickTime(20, () -> {
            int moved = count(target, Items.COBBLESTONE);
            helper.assertTrue(moved >= 240 && count(source, Items.COBBLESTONE) + moved == CHEST_SIZE * 64,
                    "the target got " + moved + " of the ~256 that left the source");
            helper.assertTrue(north.itemPorts().mode(Direction.SOUTH) == FaceMode.OUTPUT, "setup");
            helper.succeed();
        });
    }

    /** Trocar o tier pelo item mantém a configuração da face e o Receptor dela. */
    @GameTest(template = TEMPLATE)
    public static void tierSwapKeepsTheReceptor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        ConduitBundleBlockEntity bundle = axon(helper, pos, SynapseTier.SPARKING);
        FaceConfig config = FaceConfig.DEFAULT.withMode(Optional.of(FaceMode.INPUT)).withPriority(3);
        bundle.setFace(ConduitKind.ITEM, Direction.UP, config);
        ItemStack receptor = receptor(ModItems.BASIC_RECEPTOR.get(), false, false, entry(Items.DIRT));
        bundle.setReceptor(ConduitKind.ITEM, Direction.UP, receptor);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack pulsing = new ItemStack(ModItems.ITEM_AXONS.get(SynapseTier.PULSING).get());
        player.setItemInHand(InteractionHand.MAIN_HAND, pulsing);
        BlockPos absolute = helper.absolutePos(pos);
        pulsing.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, pulsing,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));

        helper.assertTrue(bundle.conduit(ConduitKind.ITEM).tier() == SynapseTier.PULSING, "tier not swapped");
        helper.assertTrue(bundle.face(ConduitKind.ITEM, Direction.UP).equals(config), "face config lost");
        helper.assertTrue(ItemStack.matches(bundle.receptor(ConduitKind.ITEM, Direction.UP), receptor),
                "receptor lost on a tier swap");
        helper.assertTrue(player.getInventory().countItem(ModItems.ITEM_AXONS.get(SynapseTier.SPARKING).get()) == 1,
                "old axon not returned");
        helper.succeed();
    }

    /** "Ambos" não troca itens com a própria face nem com outra face "ambos". */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void bothDoesNotSwapWithItself(GameTestHelper helper) {
        Container single = chest(helper, new BlockPos(1, 1, 1));
        fill(single, Items.COBBLESTONE, 2);
        mode(axon(helper, new BlockPos(2, 1, 1), SynapseTier.CASCADING), Direction.WEST, FaceMode.BOTH);

        Container left = chest(helper, new BlockPos(1, 1, 4));
        Container right = chest(helper, new BlockPos(3, 1, 4));
        fill(left, Items.COBBLESTONE, 2);
        ConduitBundleBlockEntity pair = axon(helper, new BlockPos(2, 1, 4), SynapseTier.CASCADING);
        mode(pair, Direction.WEST, FaceMode.BOTH);
        mode(pair, Direction.EAST, FaceMode.BOTH);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(single, Items.COBBLESTONE) == 128, "a both face fed itself");
            helper.assertTrue(count(left, Items.COBBLESTONE) == 128 && count(right, Items.COBBLESTONE) == 0,
                    "two both faces exchanged items");
            // Com um input do outro lado, a face "ambos" também entrega.
            mode(pair, Direction.WEST, FaceMode.INPUT);
        });
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(count(right, Items.COBBLESTONE) > 0, "a both face did not deliver");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- filtros

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void basicReceptorWhitelistAndBlacklist(GameTestHelper helper) {
        Container whiteTarget = filtered(helper, 1, receptor(ModItems.BASIC_RECEPTOR.get(), false, false,
                entry(Items.COBBLESTONE), entry(Items.STONE)), Direction.WEST);
        Container blackTarget = filtered(helper, 4, receptor(ModItems.BASIC_RECEPTOR.get(), true, false,
                entry(Items.COBBLESTONE)), Direction.WEST);
        // Um Basic ignora tags e componentes, mesmo que o item guarde uma entrada assim.
        Container ignoringTags = filtered(helper, 7, receptor(ModItems.BASIC_RECEPTOR.get(), false, true,
                new FilterConfig.Entry(new ItemStack(Items.OAK_LOG), Optional.of(tag("minecraft:logs")))),
                Direction.WEST);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(whiteTarget, Items.COBBLESTONE) == 64 && count(whiteTarget, Items.DIRT) == 0
                    && count(whiteTarget, Items.STONE) == 64 && count(whiteTarget, Items.OAK_LOG) == 0,
                    "whitelist let the wrong items through");
            helper.assertTrue(count(blackTarget, Items.COBBLESTONE) == 0 && count(blackTarget, Items.DIRT) == 64,
                    "blacklist let a listed item through");
            helper.assertTrue(count(ignoringTags, Items.OAK_LOG) == 0 && count(ignoringTags, Items.BIRCH_LOG) == 0,
                    "a basic receptor used a tag");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void advancedReceptorFiltersByTag(GameTestHelper helper) {
        Container logs = filtered(helper, 1, receptor(ModItems.ADVANCED_RECEPTOR.get(), false, false,
                new FilterConfig.Entry(new ItemStack(Items.OAK_LOG), Optional.of(tag("minecraft:logs")))),
                Direction.WEST);
        Container notLogs = filtered(helper, 4, receptor(ModItems.ADVANCED_RECEPTOR.get(), true, false,
                new FilterConfig.Entry(new ItemStack(Items.OAK_LOG), Optional.of(tag("minecraft:logs")))),
                Direction.WEST);

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(logs, Items.OAK_LOG) == 64 && count(logs, Items.BIRCH_LOG) == 64
                    && count(logs, Items.DIRT) == 0 && count(logs, Items.COBBLESTONE) == 0,
                    "tag whitelist: logs " + count(logs, Items.OAK_LOG) + "/" + count(logs, Items.BIRCH_LOG));
            helper.assertTrue(count(notLogs, Items.OAK_LOG) == 0 && count(notLogs, Items.BIRCH_LOG) == 0
                    && count(notLogs, Items.DIRT) == 64, "tag blacklist");
            helper.succeed();
        });
    }

    /** Considerar ou ignorar os componentes: uma picareta com nome só passa se eles forem ignorados. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void advancedReceptorComponentsOption(GameTestHelper helper) {
        ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
        FilterConfig.Entry entry = new FilterConfig.Entry(plain, Optional.empty());
        Container ignoring = pickaxes(helper, 1, receptor(ModItems.ADVANCED_RECEPTOR.get(), false, false, entry));
        Container matching = pickaxes(helper, 4, receptor(ModItems.ADVANCED_RECEPTOR.get(), false, true, entry));

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(ignoring, Items.IRON_PICKAXE) == 2, "ignoring components: "
                    + count(ignoring, Items.IRON_PICKAXE));
            helper.assertTrue(count(matching, Items.IRON_PICKAXE) == 1
                    && !matching.getItem(0).has(DataComponents.CUSTOM_NAME),
                    "matching components let the named one through");
            helper.succeed();
        });
    }

    /** Um Receptor numa face de output recusa; o que ele recusa fica na origem, sem sumir. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void receptorOnAnOutputFace(GameTestHelper helper) {
        Container from = chest(helper, new BlockPos(1, 1, 1));
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        from.setItem(1, new ItemStack(Items.DIRT, 64));
        Container to = chest(helper, new BlockPos(3, 1, 1));
        ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(2, 1, 1), SynapseTier.CASCADING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        mode(bundle, Direction.EAST, FaceMode.OUTPUT);
        bundle.setReceptor(ConduitKind.ITEM, Direction.EAST, receptor(ModItems.BASIC_RECEPTOR.get(), false, false,
                entry(Items.DIRT)));

        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(to, Items.DIRT) == 64 && count(to, Items.COBBLESTONE) == 0
                    && count(from, Items.COBBLESTONE) == 64, "the output receptor did not filter");
            helper.succeed();
        });
    }

    /** O menu: item na mão copia, mão vazia limpa, botão direito cicla as tags, e tudo vai para o item. */
    @GameTest(template = TEMPLATE)
    public static void receptorMenuEditsTheItem(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack receptor = new ItemStack(ModItems.ADVANCED_RECEPTOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, receptor);
        ReceptorMenu menu = new ReceptorMenu(1, player.getInventory(), ReceptorItem.Kind.ADVANCED,
                InteractionHand.MAIN_HAND);

        menu.setCarried(new ItemStack(Items.OAK_LOG, 7));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        FilterConfig config = ReceptorItem.filter(receptor);
        helper.assertTrue(menu.getCarried().getCount() == 7, "the ghost slot consumed the item");
        helper.assertTrue(config.entries().size() == ReceptorItem.Kind.ADVANCED.slots()
                && config.entries().get(0).stack().is(Items.OAK_LOG) && config.entries().get(0).tag().isEmpty(),
                "entry not saved: " + config.entries().get(0));

        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, 1, ClickType.PICKUP, player);
        helper.assertTrue(ReceptorItem.filter(receptor).entries().get(0).tag().isPresent(), "tag not selected");
        for (int i = 0; i < 20 && ReceptorItem.filter(receptor).entries().get(0).tag().isPresent(); i++) {
            menu.clicked(0, 1, ClickType.PICKUP, player);
        }
        helper.assertTrue(ReceptorItem.filter(receptor).entries().get(0).tag().isEmpty(),
                "cycling never returned to the item");

        menu.clickMenuButton(player, ReceptorMenu.BUTTON_MODE);
        menu.clickMenuButton(player, ReceptorMenu.BUTTON_COMPONENTS);
        config = ReceptorItem.filter(receptor);
        helper.assertTrue(config.blacklist() && config.matchComponents(), "buttons had no effect");

        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(ReceptorItem.filter(receptor).entries().get(0).isEmpty(), "entry not cleared");
        helper.assertTrue(menu.stillValid(player), "menu invalid with the receptor in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(!menu.stillValid(player), "menu valid without the receptor");
        helper.succeed();
    }

    /** A lógica do filtro, sem mundo: whitelist vazia não deixa nada passar, blacklist vazia deixa tudo. */
    @GameTest(template = TEMPLATE)
    public static void emptyFiltersFollowTheirMode(GameTestHelper helper) {
        ItemStack dirt = new ItemStack(Items.DIRT);
        helper.assertTrue(!new FilterConfig(false, false, List.of()).allows(dirt, true), "empty whitelist passed");
        helper.assertTrue(new FilterConfig(true, false, List.of()).allows(dirt, true), "empty blacklist blocked");
        helper.assertTrue(ReceptorItem.allows(ItemStack.EMPTY, dirt), "no receptor blocked");
        helper.succeed();
    }

    // ---------------------------------------------------------------- redstone

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void redstoneControlsTheInputFace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 4);
        fill(chest(helper, pos.west()), Items.COBBLESTONE, CHEST_SIZE);
        Container target = chest(helper, pos.east());
        ConduitBundleBlockEntity bundle = axon(helper, pos, SynapseTier.CASCADING);
        mode(bundle, Direction.EAST, FaceMode.OUTPUT);
        redstone(bundle, RedstoneMode.ON);
        int[] seen = new int[1];

        helper.runAtTickTime(10, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) == 0, "ON worked without a signal");
            helper.setBlock(pos.north(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) > 0, "ON did not work with a signal");
            redstone(bundle, RedstoneMode.OFF);
        });
        helper.runAtTickTime(22, () -> seen[0] = count(target, Items.COBBLESTONE));
        helper.runAtTickTime(32, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) == seen[0], "OFF worked with a signal");
            helper.setBlock(pos.north(), Blocks.AIR);
        });
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) > seen[0], "OFF did not work without a signal");
            redstone(bundle, RedstoneMode.NEVER);
        });
        helper.runAtTickTime(44, () -> seen[0] = count(target, Items.COBBLESTONE));
        helper.runAtTickTime(54, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) == seen[0], "NEVER worked");
            redstone(bundle, RedstoneMode.ALWAYS);
        });
        helper.runAtTickTime(64, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) > seen[0], "ALWAYS did not work");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- tiers

    /** Bundles de tiers diferentes não se ligam; trocar o tier liga a linha. */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void differentTiersDoNotConnect(GameTestHelper helper) {
        fill(chest(helper, new BlockPos(1, 1, 6)), Items.COBBLESTONE, CHEST_SIZE);
        Container target = chest(helper, new BlockPos(4, 1, 6));
        ConduitBundleBlockEntity sparking = axon(helper, new BlockPos(2, 1, 6), SynapseTier.SPARKING);
        ConduitBundleBlockEntity pulsing = axon(helper, new BlockPos(3, 1, 6), SynapseTier.PULSING);
        mode(sparking, Direction.WEST, FaceMode.INPUT);
        mode(pulsing, Direction.EAST, FaceMode.OUTPUT);

        helper.runAtTickTime(30, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) == 0, "items crossed tiers");
            helper.assertTrue(!sparking.isLink(ConduitKind.ITEM, Direction.EAST)
                    && !sparking.layout().segments().get(0).connects(Direction.EAST), "linked across tiers");
            // Mesmo tier: a linha passa a existir.
            pulsing.add(ModItems.ITEM_AXONS.get(SynapseTier.SPARKING).get(), pulsing.sideConfig(ConduitKind.ITEM));
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(count(target, Items.COBBLESTONE) > 0, "same tier did not connect");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- bundle com dois tipos

    /** Posições fixas por tipo, a wrench retira só o conduit apontado e os Receptors não somem. */
    @GameTest(template = TEMPLATE)
    public static void wrenchRemovesOnlyTheTargetedConduit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        ConduitBundleBlockEntity both = bundle(helper, pos);
        both.add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
        ConduitBundleBlockEntity alone = bundle(helper, pos.east(2));
        alone.add(ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get());
        both.add(ModItems.ITEM_AXONS.get(SynapseTier.PULSING).get());
        ItemStack receptor = receptor(ModItems.BASIC_RECEPTOR.get(), false, false, entry(Items.DIRT));
        both.setReceptor(ConduitKind.ITEM, Direction.NORTH, receptor);

        // O tubo de energia fica no mesmo lugar, com ou sem o de itens.
        List<ConduitKind> kinds = both.layout().segments().stream().map(segment -> segment.conduit().kind()).toList();
        int energyIndex = kinds.indexOf(ConduitKind.ENERGY);
        int itemIndex = kinds.indexOf(ConduitKind.ITEM);
        helper.assertTrue(both.layout().core(energyIndex).equals(alone.layout().core(0)),
                "the energy tube moved when an item axon joined the bundle");
        helper.assertTrue(!both.layout().core(itemIndex).equals(both.layout().core(energyIndex)), "tubes overlap");

        // Salvar e carregar mantém o Receptor.
        var registries = helper.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(both.getBlockPos(), both.getBlockState(),
                both.saveWithFullMetadata(registries), registries);
        helper.assertTrue(loaded instanceof ConduitBundleBlockEntity copy
                && ItemStack.matches(copy.receptor(ConduitKind.ITEM, Direction.NORTH), receptor),
                "receptor lost on save/load");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos absolute = helper.absolutePos(pos);
        var core = both.layout().core(itemIndex);
        Vec3 click = Vec3.atLowerCornerOf(absolute).add((core.minX() + core.maxX()) / 32.0, core.maxY() / 16.0,
                (core.minZ() + core.maxZ()) / 32.0);
        player.setShiftKeyDown(true);
        ItemStack wrench = new ItemStack(ModItems.SYNAPTIC_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        wrench.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, wrench,
                new BlockHitResult(click, Direction.UP, absolute, false)));

        helper.assertTrue(both.conduit(ConduitKind.ITEM) == null && both.conduit(ConduitKind.ENERGY) != null,
                "the wrench did not remove just the item axon");
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.CONDUIT_BUNDLE.get()), "the bundle was removed");
        helper.assertTrue(player.getInventory().countItem(ModItems.ITEM_AXONS.get(SynapseTier.PULSING).get()) == 1
                && player.getInventory().countItem(ModItems.BASIC_RECEPTOR.get()) == 1, "items not returned");
        helper.succeed();
    }

    /** Quebrar sem ferramenta: o axon cai (sem a configuração) e o Receptor também. */
    @GameTest(template = TEMPLATE)
    public static void breakingReturnsTheAxonAndTheReceptor(GameTestHelper helper) {
        ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(4, 1, 4), SynapseTier.SURGING);
        bundle.setFace(ConduitKind.ITEM, Direction.UP, FaceConfig.DEFAULT.withPriority(7));
        bundle.setReceptor(ConduitKind.ITEM, Direction.UP, receptor(ModItems.ADVANCED_RECEPTOR.get(), false, false,
                entry(Items.DIRT)));

        var drops = Block.getDrops(bundle.getBlockState(), helper.getLevel(), bundle.getBlockPos(), bundle);
        helper.assertTrue(drops.size() == 2
                && drops.stream().anyMatch(drop -> drop.is(ModItems.ITEM_AXONS.get(SynapseTier.SURGING).get()))
                && drops.stream().anyMatch(drop -> drop.is(ModItems.ADVANCED_RECEPTOR.get())), "drops: " + drops);
        helper.assertTrue(drops.stream().filter(drop -> drop.is(ModItems.ITEM_AXONS.get(SynapseTier.SURGING).get()))
                .noneMatch(drop -> drop.has(ModDataComponents.SIDE_CONFIG.get())), "config kept without silk touch");
        // A configuração de prioridade viaja com a wrench (e o silk touch), os Receptors vêm à parte.
        helper.assertTrue(bundle.wrenchItems().stream().anyMatch(stack ->
                stack.is(ModItems.ITEM_AXONS.get(SynapseTier.SURGING).get())
                        && stack.has(ModDataComponents.SIDE_CONFIG.get())), "wrench lost the face config");
        helper.succeed();
    }

    /** Os campos novos da face (prioridade, distribuição e redstone) sobrevivem ao salvar e ao item da wrench. */
    @GameTest(template = TEMPLATE)
    public static void faceConfigRoundTripsTheItemFields(GameTestHelper helper) {
        FaceConfig config = FaceConfig.DEFAULT.withMode(Optional.of(FaceMode.BOTH)).withPriority(-12)
                .withDistribution(Distribution.NEAREST_FIRST).withRedstone(RedstoneMode.OFF);
        var sides = dev.pedrocmpg.synapse.conduit.SideConfig.DEFAULT.with(Direction.EAST, config);
        var tag = dev.pedrocmpg.synapse.conduit.SideConfig.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, sides)
                .getOrThrow();
        var parsed = dev.pedrocmpg.synapse.conduit.SideConfig.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag)
                .getOrThrow();
        helper.assertTrue(parsed.face(Direction.EAST).equals(config), "config lost: " + parsed.face(Direction.EAST));
        helper.assertTrue(config.withPriority(5000).priority() == FaceConfig.MAX_PRIORITY, "priority not limited");
        // Os campos novos não mudam o padrão: uma face sem nada continua igual ao padrão.
        helper.assertTrue(FaceConfig.DEFAULT.withPriority(3).withPriority(0).equals(FaceConfig.DEFAULT),
                "default changed");
        helper.succeed();
    }

    // ---------------------------------------------------------------- utilidades

    /** Uma linha origem → axon (input) → destino (output) numa fileira z, com os itens de teste na origem. */
    private static Container filtered(GameTestHelper helper, int z, ItemStack receptor, Direction face) {
        Container from = chest(helper, new BlockPos(1, 1, z));
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        from.setItem(1, new ItemStack(Items.DIRT, 64));
        from.setItem(2, new ItemStack(Items.STONE, 64));
        from.setItem(3, new ItemStack(Items.OAK_LOG, 64));
        from.setItem(4, new ItemStack(Items.BIRCH_LOG, 64));
        Container to = chest(helper, new BlockPos(3, 1, z));
        ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(2, 1, z), SynapseTier.CASCADING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        mode(bundle, Direction.EAST, FaceMode.OUTPUT);
        bundle.setReceptor(ConduitKind.ITEM, face, receptor);
        return to;
    }

    private static Container pickaxes(GameTestHelper helper, int z, ItemStack receptor) {
        Container from = chest(helper, new BlockPos(1, 1, z));
        ItemStack named = new ItemStack(Items.IRON_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        from.setItem(0, named);
        from.setItem(1, new ItemStack(Items.IRON_PICKAXE));
        Container to = chest(helper, new BlockPos(3, 1, z));
        ConduitBundleBlockEntity bundle = axon(helper, new BlockPos(2, 1, z), SynapseTier.CASCADING);
        mode(bundle, Direction.WEST, FaceMode.INPUT);
        mode(bundle, Direction.EAST, FaceMode.OUTPUT);
        bundle.setReceptor(ConduitKind.ITEM, Direction.WEST, receptor);
        return to;
    }

    private static ItemStack receptor(Item item, boolean blacklist, boolean matchComponents,
            FilterConfig.Entry... entries) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.FILTER.get(), new FilterConfig(blacklist, matchComponents, List.of(entries)));
        return stack;
    }

    private static FilterConfig.Entry entry(Item item) {
        return new FilterConfig.Entry(new ItemStack(item), Optional.empty());
    }

    private static ResourceLocation tag(String id) {
        return ResourceLocation.parse(id);
    }

    private static Container chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos);
    }

    private static void fill(Container container, Item item, int stacks) {
        for (int i = 0; i < stacks; i++) {
            container.setItem(i, new ItemStack(item, 64));
        }
    }

    private static int count(Container container, Item item) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                total += container.getItem(i).getCount();
            }
        }
        return total;
    }

    private static ConduitBundleBlockEntity bundle(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get());
        return helper.getBlockEntity(pos);
    }

    private static ConduitBundleBlockEntity axon(GameTestHelper helper, BlockPos pos, SynapseTier tier) {
        ConduitBundleBlockEntity bundle = bundle(helper, pos);
        bundle.add(ModItems.ITEM_AXONS.get(tier).get());
        return bundle;
    }

    private static void mode(ConduitBundleBlockEntity bundle, Direction side, FaceMode mode) {
        bundle.setFace(ConduitKind.ITEM, side, FaceConfig.DEFAULT.withMode(Optional.of(mode)));
    }

    private static void mode(ConduitBundleBlockEntity bundle, Direction side, FaceMode mode,
            Distribution distribution) {
        bundle.setFace(ConduitKind.ITEM, side,
                FaceConfig.DEFAULT.withMode(Optional.of(mode)).withDistribution(distribution));
    }

    private static void redstone(ConduitBundleBlockEntity bundle, RedstoneMode mode) {
        bundle.setFace(ConduitKind.ITEM, Direction.WEST, FaceConfig.DEFAULT.withMode(Optional.of(FaceMode.INPUT))
                .withRedstone(mode));
    }
}
