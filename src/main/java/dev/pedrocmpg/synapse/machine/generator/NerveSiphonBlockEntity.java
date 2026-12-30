package dev.pedrocmpg.synapse.machine.generator;

import java.util.List;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.registry.ModDamageTypes;
import dev.pedrocmpg.synapse.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * Drena os mobs num raio: um dano leve periódico, com energia proporcional à vida máxima de cada um. Ignora
 * jogadores (não são {@link Mob}), bosses, mobs domesticados e com nametag.
 */
public class NerveSiphonBlockEntity extends GeneratorBlockEntity {
    private int cooldown;
    private int draining;

    public NerveSiphonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NERVE_SIPHON.get(), pos, state, 0);
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        if (--cooldown > 0) {
            return;
        }
        cooldown = SynapseConfig.SIPHON_INTERVAL.get();
        draining = 0;
        // Com buffer cheio ou sobra do pulso anterior, ninguém é ferido.
        if (!hasRoom() || pending() > 0) {
            return;
        }
        AABB area = new AABB(pos).inflate(SynapseConfig.SIPHON_RADIUS.get());
        List<Mob> targets = level.getEntitiesOfClass(Mob.class, area, NerveSiphonBlockEntity::isTarget);
        DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ModDamageTypes.NERVE_SIPHON));
        int frenzy = augments().count(Augment.FRENZY);
        int painless = augments().count(Augment.PAINLESS);
        float damage = (float) (SynapseConfig.SIPHON_DAMAGE.get() * AugmentEffects.frenzyDamage(frenzy));
        double energyPerHealth = tier().scaleSpeed(SynapseConfig.SIPHON_ENERGY_PER_HEALTH.get())
                * AugmentEffects.frenzyYield(frenzy) * AugmentEffects.painlessYield(painless);
        for (Mob mob : targets) {
            if (draining >= SynapseConfig.SIPHON_MAX_TARGETS.get()) {
                break;
            }
            if (painless > 0) {
                if (!mob.isInvulnerableTo(source)) {
                    drain(mob, energyPerHealth);
                }
                continue;
            }
            if (damage >= mob.getHealth() + mob.getAbsorptionAmount()) {
                // No golpe fatal a morte conta como de jogador, para cair o loot completo e a XP. O jogador
                // falso não é o atacante, então ninguém passa a persegui-lo.
                mob.setLastHurtByPlayer(FakePlayerFactory.getMinecraft(level));
            }
            if (mob.hurt(source, damage)) {
                drain(mob, energyPerHealth);
            }
        }
    }

    private void drain(Mob mob, double energyPerHealth) {
        draining++;
        addPending((long) (mob.getMaxHealth() * energyPerHealth));
    }

    private static boolean isTarget(Mob mob) {
        return mob.isAlive()
                && !mob.getType().is(ModTags.NERVE_SIPHON_IMMUNE)
                && !mob.hasCustomName()
                && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                // Cavalos e afins podem estar domados sem dono registrado.
                && !(mob instanceof AbstractHorse horse && horse.isTamed());
    }

    /** Quantos mobs o último pulso drenou. */
    @Override
    protected int info() {
        return draining;
    }
}
