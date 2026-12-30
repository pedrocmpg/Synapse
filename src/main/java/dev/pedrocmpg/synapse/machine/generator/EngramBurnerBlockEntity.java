package dev.pedrocmpg.synapse.machine.generator;

import java.util.List;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Converte experiência em energia: frascos de XP no slot e orbs num raio pequeno. Toda a experiência entra
 * por {@link #burnExperience}, que é por onde o XP líquido (tag {@code c:experience}) vai entrar quando
 * existirem os fluid conduits.
 */
public class EngramBurnerBlockEntity extends GeneratorBlockEntity {
    public static final int BOTTLE_SLOT = 0;
    public static final int SLOT_COUNT = 1;

    private static final int ORB_INTERVAL = 10;
    /** Para de recolher quando já há este tanto de geração esperando. */
    private static final int MAX_PENDING_TICKS = 20;

    public EngramBurnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENGRAM_BURNER.get(), pos, state, SLOT_COUNT);
    }

    public static boolean isExperienceBottle(ItemStack stack) {
        return stack.is(Items.EXPERIENCE_BOTTLE);
    }

    /** Só o slot dos frascos, que nada devolve: as faces entram ou ficam desligadas. */
    @Override
    public List<FaceMode> allowedModes(MachineResource resource) {
        return resource == MachineResource.ITEMS ? List.of(FaceMode.INPUT, FaceMode.DISABLED)
                : super.allowedModes(resource);
    }

    @Override
    protected boolean canPlaceItem(int slot, ItemStack stack) {
        return isExperienceBottle(stack);
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        if (!wantsExperience()) {
            return;
        }
        if (level.getGameTime() % ORB_INTERVAL == 0) {
            collectOrbs(level, pos);
        }
        // Um frasco de cada vez, só quando o anterior já está no fim.
        if (pending() < releaseLimit() && isExperienceBottle(getInventory().getStackInSlot(BOTTLE_SLOT))) {
            getInventory().extractItem(BOTTLE_SLOT, 1, false);
            // O mesmo sorteio do frasco quebrado no vanilla.
            RandomSource random = level.getRandom();
            burnExperience(3 + random.nextInt(5) + random.nextInt(5));
        }
    }

    private void collectOrbs(ServerLevel level, BlockPos pos) {
        AABB area = new AABB(pos).inflate(SynapseConfig.BURNER_ORB_RADIUS.get());
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area, ExperienceOrb::isAlive)) {
            if (!wantsExperience()) {
                break;
            }
            // Orbs juntadas guardam várias unidades do mesmo valor; a contagem só é exposta no NBT.
            int count = Math.max(1, orb.saveWithoutId(new CompoundTag()).getInt("Count"));
            burnExperience((long) orb.getValue() * count);
            orb.discard();
        }
    }

    public void burnExperience(long points) {
        addPending((long) (points * energyPerPoint()));
    }

    private double energyPerPoint() {
        return tier().scaleSpeed(SynapseConfig.BURNER_ENERGY_PER_XP.get())
                * AugmentEffects.memoryYield(augments().count(Augment.MEMORY_COMPRESSION));
    }

    private boolean wantsExperience() {
        return hasRoom() && pending() < releaseLimit() * MAX_PENDING_TICKS;
    }

    @Override
    protected long releaseLimit() {
        return tier().scaleSpeed(SynapseConfig.BURNER_MAX_PER_TICK.get());
    }

    /** Pontos de experiência ainda por queimar. */
    @Override
    protected int info() {
        return (int) Math.min(Short.MAX_VALUE, pending() / energyPerPoint());
    }
}
