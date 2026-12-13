package dev.pedrocmpg.synapse.gametest;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.EngramBurnerBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Os três geradores com tier, com os valores padrão da config. Os testes que dependem do que acontece ao
 * redor rodam em lotes próprios, para os eventos e mobs de outros testes não entrarem no raio.
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class GeneratorGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    private static final BlockPos GENERATOR = new BlockPos(4, 1, 4);

    /** Abrir um bloco (frequência 10) rende 1000 FE; a mesma posição de novo, metade; outra, inteiro. */
    @GameTest(template = TEMPLATE, batch = "sculk", timeoutTicks = 200)
    public static void sculkTransducerTiresOfTheSameSource(GameTestHelper helper) {
        GeneratorBlockEntity transducer = place(helper, GeneratorType.SCULK_TRANSDUCER, SynapseTier.SPARKING);
        BlockPos first = GENERATOR.east(2);
        BlockPos second = GENERATOR.west(2);
        int[] before = new int[1];

        helper.runAtTickTime(5, () -> vibrate(helper, first));
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(stored(transducer) == 1000, "fresh vibration: " + stored(transducer));
            before[0] = stored(transducer);
            vibrate(helper, first);
        });
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(stored(transducer) - before[0] == 500,
                    "repeated source: " + (stored(transducer) - before[0]));
            before[0] = stored(transducer);
            vibrate(helper, second);
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(stored(transducer) - before[0] == 1000,
                    "another source: " + (stored(transducer) - before[0]));
            helper.succeed();
        });
    }

    /** Fere só o mob comum; jogador, pet, mob com nome e Warden ficam intactos. Matar dá XP e loot. */
    @GameTest(template = TEMPLATE, batch = "siphon", timeoutTicks = 200)
    public static void nerveSiphonSparesPlayersPetsAndNamedMobs(GameTestHelper helper) {
        floor(helper);
        Cow plain = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
        Cow named = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 4));
        named.setCustomName(Component.literal("Mimosa"));
        Wolf tamed = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(4, 2, 2));
        tamed.setTame(true, false);
        tamed.setOwnerUUID(java.util.UUID.randomUUID());
        var warden = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(4, 2, 6));
        // Um jogador de teste posto no mundo como entidade (sem conexão), para estar ao alcance.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // Longe da vaca simples: um jogador perto pegaria o loot dela e o teste ficaria instável.
        Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 1)));
        player.setPos(near);
        helper.getLevel().addFreshEntity(player);
        float playerHealth = player.getHealth();

        GeneratorBlockEntity siphon = place(helper, GeneratorType.NERVE_SIPHON, SynapseTier.SPARKING);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(plain.getHealth() == plain.getMaxHealth() - 1, "cow not drained: " + plain.getHealth());
            // 20 FE × 10 de vida da vaca.
            helper.assertTrue(stored(siphon) == 200, "energy per pulse: " + stored(siphon));
            for (var spared : new net.minecraft.world.entity.LivingEntity[] {named, tamed, warden}) {
                helper.assertTrue(spared.getHealth() == spared.getMaxHealth(), spared.getName().getString() + " hurt");
            }
            helper.assertTrue(helper.getLevel().getEntity(player.getId()) == player, "player not in the level");
            helper.assertTrue(player.getHealth() == playerHealth, "player hurt");
            plain.setHealth(0.5F);
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(!plain.isAlive(), "cow survived");
            helper.assertEntityPresent(EntityType.EXPERIENCE_ORB);
            helper.assertItemEntityPresent(Items.BEEF, new BlockPos(2, 2, 4), 3.0);
            player.discard();
            helper.succeed();
        });
    }

    /** Com o buffer cheio ninguém é ferido. */
    @GameTest(template = TEMPLATE, batch = "siphon_full", timeoutTicks = 100)
    public static void fullNerveSiphonHurtsNobody(GameTestHelper helper) {
        floor(helper);
        GeneratorBlockEntity siphon = place(helper, GeneratorType.NERVE_SIPHON, SynapseTier.SPARKING);
        siphon.getEnergyStorage().setEnergy(Integer.MAX_VALUE);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "drained with a full buffer");
            helper.succeed();
        });
    }

    /** Frascos e orbs viram energia, que sai para o vizinho; o tier multiplica o rendimento. */
    @GameTest(template = TEMPLATE, batch = "burner", timeoutTicks = 200)
    public static void engramBurnerBurnsBottlesAndOrbs(GameTestHelper helper) {
        floor(helper);
        EngramBurnerBlockEntity burner =
                (EngramBurnerBlockEntity) place(helper, GeneratorType.ENGRAM_BURNER, SynapseTier.PULSING);
        burner.getInventory().setStackInSlot(EngramBurnerBlockEntity.BOTTLE_SLOT,
                new ItemStack(Items.EXPERIENCE_BOTTLE));
        EnergyStorage sink = TestEnergyBlocks.sink(helper, GENERATOR.east());
        int[] before = new int[1];

        helper.runAtTickTime(40, () -> {
            helper.assertTrue(burner.getInventory().getStackInSlot(0).isEmpty(), "bottle not used");
            // De 3 a 11 pontos, a 400 FE cada.
            int fromBottle = sink.getEnergyStored();
            helper.assertTrue(fromBottle >= 1200 && fromBottle <= 4400 && fromBottle % 400 == 0,
                    "bottle gave " + fromBottle);
            before[0] = fromBottle;
            Vec3 at = Vec3.atCenterOf(helper.absolutePos(GENERATOR.above()));
            helper.getLevel().addFreshEntity(new ExperienceOrb(helper.getLevel(), at.x, at.y, at.z, 7));
        });
        helper.runAtTickTime(80, () -> {
            int fromOrb = sink.getEnergyStored() - before[0];
            helper.assertTrue(fromOrb == 2800, "orb gave " + fromOrb);
            helper.assertEntityNotPresent(EntityType.EXPERIENCE_ORB);
            helper.succeed();
        });
    }

    /** No Epiphanic o buffer é ilimitado e uma entrada pequena já o enche. */
    @GameTest(template = TEMPLATE, batch = "epiphanic", timeoutTicks = 100)
    public static void epiphanicGeneratorIsUnlimited(GameTestHelper helper) {
        EngramBurnerBlockEntity burner =
                (EngramBurnerBlockEntity) place(helper, GeneratorType.ENGRAM_BURNER, SynapseTier.EPIPHANIC);
        burner.burnExperience(1);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(burner.getEnergyStorage().getMaxEnergyStored() == Integer.MAX_VALUE
                    && stored(burner) == Integer.MAX_VALUE, "not unlimited: " + stored(burner));
            helper.succeed();
        });
    }

    private static GeneratorBlockEntity place(GameTestHelper helper, GeneratorType type, SynapseTier tier) {
        helper.setBlock(GENERATOR, ModBlocks.GENERATORS.get(type).get(tier).get());
        return helper.getBlockEntity(GENERATOR);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static void vibrate(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().gameEvent(GameEvent.BLOCK_OPEN, helper.absolutePos(pos),
                GameEvent.Context.of((Entity) null));
    }

    private static int stored(GeneratorBlockEntity generator) {
        return generator.getEnergyStorage().getEnergyStored();
    }
}
