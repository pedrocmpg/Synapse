package dev.pedrocmpg.synapse.machine.generator;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;

/**
 * Converte vibrações em energia pelo sistema de vibrações do vanilla (o mesmo do sculk sensor, com a
 * oclusão por lã). Rende conforme a frequência do evento, com teto por tick, e cada vez menos para a mesma
 * posição de origem repetida.
 */
public class SculkTransducerBlockEntity extends GeneratorBlockEntity
        implements VibrationSystem, GameEventListener.Provider<VibrationSystem.Listener> {
    /** O teto guarda no máximo um segundo de geração. */
    private static final int MAX_PENDING_TICKS = 20;

    private final VibrationSystem.Data vibrationData = new VibrationSystem.Data();
    private final VibrationSystem.User vibrationUser = new User();
    private final VibrationSystem.Listener listener = new VibrationSystem.Listener(this);
    private final VibrationFatigue fatigue = new VibrationFatigue();
    private int lastYieldPercent;

    public SculkTransducerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SCULK_TRANSDUCER.get(), pos, state, 0);
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos, BlockState state) {
        VibrationSystem.Ticker.tick(level, vibrationData, vibrationUser);
    }

    @Override
    protected long releaseLimit() {
        return tier().scaleSpeed(SynapseConfig.SCULK_MAX_PER_TICK.get());
    }

    /** Rendimento da última vibração, em % do que a origem daria descansada. */
    @Override
    protected int info() {
        return lastYieldPercent;
    }

    @Override
    public VibrationSystem.Data getVibrationData() {
        return vibrationData;
    }

    @Override
    public VibrationSystem.User getVibrationUser() {
        return vibrationUser;
    }

    @Override
    public VibrationSystem.Listener getListener() {
        return listener;
    }

    private void receive(ServerLevel level, BlockPos origin, Holder<GameEvent> event) {
        int repeats = fatigue.register(origin, level.getGameTime(), SynapseConfig.SCULK_MEMORY_TICKS.get());
        double factor = Math.pow(SynapseConfig.SCULK_REPEAT_PERCENT.get() / 100.0, repeats);
        lastYieldPercent = (int) Math.round(factor * 100);
        long fresh = (long) tier().scaleSpeed(SynapseConfig.SCULK_ENERGY_PER_FREQUENCY.get())
                * VibrationSystem.getGameEventFrequency(event);
        long gained = (long) (fresh * factor);
        long cap = Math.max(gained, tier().scaleSpeed(SynapseConfig.SCULK_MAX_PER_TICK.get()) * (long) MAX_PENDING_TICKS);
        setPending(Math.min(cap, pending() + gained));
    }

    private final class User implements VibrationSystem.User {
        private final PositionSource position = new BlockPositionSource(worldPosition);

        @Override
        public int getListenerRadius() {
            return AugmentEffects.echoRadius(SynapseConfig.SCULK_RADIUS.get(),
                    augments().count(Augment.ECHO_AMPLIFIER));
        }

        @Override
        public PositionSource getPositionSource() {
            return position;
        }

        @Override
        public boolean canReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event,
                GameEvent.Context context) {
            // Colocar ou quebrar o próprio bloco não conta.
            return hasRoom() && redstoneAllows() && !pos.equals(worldPosition);
        }

        @Override
        public void onReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event, Entity entity,
                Entity projectileOwner, float distance) {
            receive(level, pos, event);
        }
    }
}
