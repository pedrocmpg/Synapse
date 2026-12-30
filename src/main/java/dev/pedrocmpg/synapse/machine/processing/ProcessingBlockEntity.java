package dev.pedrocmpg.synapse.machine.processing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.augment.Stress;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * O block entity de todas as máquinas de processamento. Cada slot paralelo ("lane") tem entradas, saída e
 * progresso próprios. As receitas só são procuradas quando o inventário ou as receitas mudam, então uma máquina
 * sem trabalho não faz nada no tick.
 */
public class ProcessingBlockEntity extends MachineBlockEntity {
    static final int EXTRA_STATUS = 0;
    /** Progresso de cada slot paralelo, de 0 a 100. */
    static final int EXTRA_PROGRESS = 1;
    /** Evita que o bloco pisque entre uma operação e outra. */
    private static final int LIT_COOLDOWN = 20;
    private static final String STRESS_KEY = "stress";

    private static final class Lane {
        @Nullable
        private Operation operation;
        /** A receita a que o progresso pertence; sobrevive ao save, antes de a receita ser procurada. */
        @Nullable
        private ResourceLocation recipeId;
        private int energyUsed;
        private int ticksWorked;
        private int percent;

        private void restart(@Nullable ResourceLocation id) {
            recipeId = id;
            energyUsed = 0;
            ticksWorked = 0;
            percent = 0;
        }
    }

    private final ProcessingMachine machine;
    private final SynapseTier tier;
    private final List<Lane> lanes = new ArrayList<>();
    private final LaneBalancer balancer;
    private final Map<Item, Boolean> acceptedItems = new HashMap<>();
    @Nullable
    private RecipeManager knownRecipes;
    private boolean inventoryDirty = true;
    private ProcessingStatus status = ProcessingStatus.IDLE;
    private int litTicks;
    private Stress stress = Stress.NONE;

    public ProcessingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PROCESSING.get(), pos, state, block(state).machine().slotCount(block(state).tier()),
                () -> usesEnergy(block(state).tier())
                        ? block(state).tier().scaleCapacity(SynapseConfig.PROCESSING_CAPACITY.get()) : 0,
                usesEnergy(block(state).tier()) ? MachineEnergyStorage.Access.RECEIVES
                        : MachineEnergyStorage.Access.NONE);
        this.machine = block(state).machine();
        this.tier = block(state).tier();
        this.balancer = new LaneBalancer(machine, getInventory());
        for (int i = 0; i < ProcessingMachine.lanes(tier); i++) {
            lanes.add(new Lane());
        }
    }

    private static ProcessingBlock block(BlockState state) {
        return (ProcessingBlock) state.getBlock();
    }

    /** O criativo trabalha de graça; se tivesse buffer, só drenaria a rede. */
    private static boolean usesEnergy(SynapseTier tier) {
        return tier != SynapseTier.EPIPHANIC;
    }

    static int dataCount(SynapseTier tier) {
        return BASE_DATA_COUNT + EXTRA_PROGRESS + ProcessingMachine.lanes(tier);
    }

    /** Quanto dura uma operação, com o tier e os augments. */
    private int duration(Operation operation) {
        if (tier == SynapseTier.EPIPHANIC) {
            return 1;
        }
        double speed = SynapseConfig.processingSpeed(tier) * AugmentEffects.speed(augments().count(Augment.SPEED))
                * AugmentEffects.hyperSpeed(augments().count(Augment.HYPEREXCITATION));
        return Math.max(1, (int) Math.ceil(operation.ticks() / speed));
    }

    /** Quanto custa uma operação, com o tier e os augments. */
    private int energyCost(Operation operation) {
        if (!usesEnergy(tier)) {
            return 0;
        }
        double percent = SynapseConfig.processingEnergyPercent(tier)
                * AugmentEffects.speedEnergy(augments().count(Augment.SPEED))
                * AugmentEffects.efficiencyEnergy(augments().count(Augment.EFFICIENCY));
        return (int) Math.min(Integer.MAX_VALUE, Math.round(operation.energy() * percent / 100));
    }

    /**
     * Se um item cabe numa entrada, junto do que já está nas outras do mesmo slot paralelo. Também usado pelo
     * menu, para que cliente e servidor concordem.
     */
    static boolean accepts(Level level, ProcessingMachine machine, IItemHandler items, int slot, ItemStack stack) {
        if (machine.isOutput(slot)) {
            return false;
        }
        int first = slot - slot % machine.slotsPerLane();
        List<ItemStack> together = new ArrayList<>();
        for (int i = first; i < first + machine.inputs(); i++) {
            together.add(i == slot ? stack : items.getStackInSlot(i));
        }
        return machine.operations(level).anyMatch(operation -> operation.canContain(together));
    }

    @Override
    public List<FaceMode> allowedModes(MachineResource resource) {
        if (resource == MachineResource.ITEMS) {
            return List.of(FaceMode.BOTH, FaceMode.INPUT, FaceMode.OUTPUT, FaceMode.DISABLED);
        }
        return usesEnergy(tier) ? List.of(FaceMode.INPUT, FaceMode.DISABLED) : List.of();
    }

    @Override
    protected boolean canPlaceItem(int slot, ItemStack stack) {
        if (level == null || machine.isOutput(slot)) {
            return false;
        }
        // Funis e axons perguntam a cada tentativa: com uma entrada só, a resposta depende apenas do item.
        if (machine.inputs() > 1 || !stack.getComponentsPatch().isEmpty()) {
            return accepts(level, machine, getInventory(), slot, stack);
        }
        checkRecipeReload(level);
        return acceptedItems.computeIfAbsent(stack.getItem(),
                item -> accepts(level, machine, getInventory(), slot, stack));
    }

    @Override
    protected boolean canAutomationExtract(int slot, ItemStack stack) {
        return machine.isOutput(slot);
    }

    @Override
    protected void inventoryChanged() {
        inventoryDirty = true;
    }

    private void checkRecipeReload(Level level) {
        if (knownRecipes != level.getRecipeManager()) {
            knownRecipes = level.getRecipeManager();
            acceptedItems.clear();
            lanes.forEach(lane -> lane.operation = null);
            inventoryDirty = true;
        }
    }

    public ProcessingStatus status() {
        return status;
    }

    public Stress stress() {
        return stress;
    }

    @Override
    protected int stressPermille() {
        // Para cima: enquanto houver estresse, a barra não some.
        return (int) Math.ceil(stress.level() * 1000);
    }

    private void updateStress() {
        Stress next = status == ProcessingStatus.WORKING ? stress.work(augments().count(Augment.HYPEREXCITATION))
                : stress.rest();
        if (!next.equals(stress)) {
            stress = next;
            setChanged();
        }
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        checkRecipeReload(level);
        if (inventoryDirty) {
            findOperations(level);
            if (lanes.size() > 1) {
                balancer.balance(lanes.stream().map(lane -> lane.operation).toList());
                findOperations(level);
            }
            inventoryDirty = false;
        }

        status = stress.shutdown() ? ProcessingStatus.SHUTDOWN : ProcessingStatus.IDLE;
        for (int i = 0; i < lanes.size() && !stress.shutdown(); i++) {
            if (lanes.get(i).operation != null) {
                ProcessingStatus result = process(i, lanes.get(i));
                status = result.compareTo(status) > 0 ? result : status;
            }
        }

        updateStress();

        litTicks = switch (status) {
            case WORKING -> LIT_COOLDOWN;
            case REDSTONE_OFF, SHUTDOWN -> 0;
            default -> Math.max(0, litTicks - 1);
        };
        if (litTicks > 0 != state.getValue(MachineBlock.LIT)) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, litTicks > 0), Block.UPDATE_ALL);
        }
    }

    /** Acha a receita de cada slot paralelo; mudar de receita recomeça o progresso. */
    private void findOperations(Level level) {
        List<Operation> known = null;
        for (int i = 0; i < lanes.size(); i++) {
            Lane lane = lanes.get(i);
            List<ItemStack> stacks = inputs(i);
            if (stacks.stream().allMatch(ItemStack::isEmpty)) {
                lane.operation = null;
            } else if (lane.operation == null || lane.operation.match(stacks) == null) {
                if (known == null) {
                    known = machine.operations(level).toList();
                }
                lane.operation = known.stream().filter(operation -> operation.match(stacks) != null).findFirst()
                        .orElse(null);
            }
            ResourceLocation id = lane.operation == null ? null : lane.operation.id();
            if (!Objects.equals(id, lane.recipeId)) {
                lane.restart(id);
                setChanged();
            }
        }
    }

    private ProcessingStatus process(int index, Lane lane) {
        Operation operation = lane.operation;
        ItemStack result = operation.result().get();
        ItemStack output = getInventory().getStackInSlot(outputSlot(index));
        if (result.isEmpty() || !output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, result)
                || output.getCount() + result.getCount() > output.getMaxStackSize())) {
            return ProcessingStatus.OUTPUT_FULL;
        }
        if (!redstoneAllows()) {
            return ProcessingStatus.REDSTONE_OFF;
        }

        int total = energyCost(operation);
        int duration = duration(operation);
        // A config pode baixar o custo no meio de uma operação.
        int missing = Math.max(0, total - lane.energyUsed);
        int consumed = getEnergyStorage().consume(Math.min(Math.ceilDiv(total, duration), missing));
        if (consumed == 0 && missing > 0) {
            return ProcessingStatus.NO_ENERGY;
        }
        lane.energyUsed += consumed;
        lane.ticksWorked++;
        lane.percent = (int) Math.min(total == 0 ? 100 : 100L * lane.energyUsed / total,
                100L * lane.ticksWorked / duration);
        if (lane.energyUsed >= total && lane.ticksWorked >= duration) {
            finish(index, lane, result);
        }
        setChanged();
        return ProcessingStatus.WORKING;
    }

    private void finish(int index, Lane lane, ItemStack result) {
        ItemStackHandler inventory = getInventory();
        int[] slots = lane.operation.match(inputs(index));
        if (slots != null) {
            int spared = sparedIngredient(lane.operation);
            for (int i = 0; i < slots.length; i++) {
                inventory.extractItem(index * machine.slotsPerLane() + slots[i],
                        lane.operation.inputs().get(i).count() - (i == spared ? 1 : 0), false);
            }
            int stored = inventory.getStackInSlot(outputSlot(index)).getCount();
            // Direto no slot: o isItemValid recusa inserções na saída.
            inventory.setStackInSlot(outputSlot(index), result.copyWithCount(result.getCount() + stored));
        }
        lane.restart(lane.recipeId);
    }

    /** O ingrediente de que o Reuptake poupa uma unidade nesta operação, ou -1. */
    private int sparedIngredient(Operation operation) {
        int reuptake = augments().count(Augment.REUPTAKE);
        if (reuptake == 0 || operation.reversible()
                || level.getRandom().nextDouble() >= AugmentEffects.reuptakeChance(reuptake)) {
            return -1;
        }
        return level.getRandom().nextInt(operation.inputs().size());
    }

    private int outputSlot(int lane) {
        return lane * machine.slotsPerLane() + machine.inputs();
    }

    private List<ItemStack> inputs(int lane) {
        List<ItemStack> stacks = new ArrayList<>(machine.inputs());
        for (int i = 0; i < machine.inputs(); i++) {
            stacks.add(getInventory().getStackInSlot(lane * machine.slotsPerLane() + i));
        }
        return stacks;
    }

    @Override
    protected int getExtraDataCount() {
        return dataCount(tier) - BASE_DATA_COUNT;
    }

    @Override
    protected int getExtraData(int index) {
        return index == EXTRA_STATUS ? status.ordinal() : lanes.get(index - EXTRA_PROGRESS).percent;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag saved = new ListTag();
        for (Lane lane : lanes) {
            CompoundTag entry = new CompoundTag();
            if (lane.recipeId != null) {
                entry.putString("recipe", lane.recipeId.toString());
                entry.putInt("energyUsed", lane.energyUsed);
                entry.putInt("ticksWorked", lane.ticksWorked);
            }
            saved.add(entry);
        }
        tag.put("lanes", saved);
        if (!stress.equals(Stress.NONE)) {
            Stress.CODEC.encodeStart(NbtOps.INSTANCE, stress).result()
                    .ifPresent(encoded -> tag.put(STRESS_KEY, encoded));
        }
    }

    // Tirar a máquina do lugar não zera o estresse.
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!stress.equals(Stress.NONE)) {
            components.set(ModDataComponents.STRESS.get(), stress);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        stress = input.getOrDefault(ModDataComponents.STRESS.get(), Stress.NONE);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(STRESS_KEY);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ListTag saved = tag.getList("lanes", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(lanes.size(), saved.size()); i++) {
            CompoundTag entry = saved.getCompound(i);
            Lane lane = lanes.get(i);
            lane.restart(entry.contains("recipe") ? ResourceLocation.tryParse(entry.getString("recipe")) : null);
            lane.energyUsed = entry.getInt("energyUsed");
            lane.ticksWorked = entry.getInt("ticksWorked");
        }
        stress = Stress.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(STRESS_KEY)).result().orElse(Stress.NONE);
        inventoryDirty = true;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ProcessingMenu(containerId, playerInventory, machine, tier, getInventory(), augments(),
                getDataAccess(), ContainerLevelAccess.create(level, worldPosition), block(getBlockState()));
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeEnum(machine);
        buffer.writeEnum(tier);
    }
}
