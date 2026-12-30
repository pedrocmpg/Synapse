package dev.pedrocmpg.synapse.resonance;

import java.util.List;
import java.util.Optional;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.recipe.ResonanceInput;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * O Resonator Core: recebe FE por qualquer face e energiza o material quando a estrutura em volta está
 * completa. A estrutura só é relida quando um pilar entra ou sai dela (e uma vez ao carregar).
 * Faltando energia o processo anda devagar; faltando estrutura ou espaço ele pausa, sem perder progresso.
 */
public class ResonatorCoreBlockEntity extends MachineBlockEntity {
    public static final int BASE_SLOT = 0;
    public static final int CATALYST_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int SLOT_COUNT = 3;

    // Índices dos dados extras do menu.
    public static final int EXTRA_STATUS = 0;
    public static final int EXTRA_PERCENT = 1;
    public static final int EXTRA_REQUIRED_TIER = 2;
    /** Uma posição por coluna: pilares nos 4 bits baixos, tier (ordinal) nos seguintes. */
    public static final int EXTRA_COLUMNS = 3;
    public static final int DATA_COUNT = BASE_DATA_COUNT + EXTRA_COLUMNS + 4;

    /** Ticks sem consumir energia até o neon apagar, para não piscar com energia irregular. */
    private static final int LIT_COOLDOWN = 10;

    private final RecipeManager.CachedCheck<ResonanceInput, ResonanceRecipe> recipeCheck =
            RecipeManager.createCheck(ModRecipes.RESONANCE.get());
    private ChamberStructure structure = ChamberStructure.EMPTY;
    private boolean structureDirty = true;
    private ChamberStatus status = ChamberStatus.INCOMPLETE;
    @Nullable
    private ResourceLocation recipeId;
    @Nullable
    private SynapseTier requiredTier;
    private int energyUsed;
    private int ticksWorked;
    private int percent;
    private int idleTicks;

    public ResonatorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESONATOR_CORE.get(), pos, state, SLOT_COUNT,
                SynapseConfig.RESONATOR_CAPACITY, MachineEnergyStorage.Access.RECEIVES);
    }

    /** Também usado pelo menu, para que cliente e servidor concordem sobre o que cabe em cada slot. */
    public static boolean isValidFor(Level level, int slot, ItemStack stack) {
        return slot != OUTPUT_SLOT && level.getRecipeManager().getAllRecipesFor(ModRecipes.RESONANCE.get()).stream()
                .map(RecipeHolder::value)
                .anyMatch(recipe -> slot == BASE_SLOT
                        ? recipe.base().test(stack)
                        : recipe.catalyst().map(catalyst -> catalyst.test(stack)).orElse(false));
    }

    @Override
    public List<FaceMode> allowedModes(MachineResource resource) {
        return resource == MachineResource.ITEMS
                ? List.of(FaceMode.BOTH, FaceMode.INPUT, FaceMode.OUTPUT, FaceMode.DISABLED)
                : List.of(FaceMode.INPUT, FaceMode.DISABLED);
    }

    @Override
    protected boolean canPlaceItem(int slot, ItemStack stack) {
        return level != null && isValidFor(level, slot, stack);
    }

    @Override
    protected boolean canAutomationExtract(int slot, ItemStack stack) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    protected int activeAugmentSlots() {
        SynapseTier tier = structure.tier();
        return tier == null ? 0 : MachineBlock.augmentSlots(tier);
    }

    public void structureChanged() {
        structureDirty = true;
    }

    public ChamberStructure structure() {
        return structure;
    }

    public ChamberStatus status() {
        return status;
    }

    /** FE já gasta na receita em andamento. */
    public int energyUsed() {
        return energyUsed;
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        boolean rescanned = structureDirty;
        if (rescanned) {
            structure = ChamberStructure.scan(level, pos);
            structureDirty = false;
        }

        status = process(level);

        boolean wasLit = state.getValue(MachineBlock.LIT);
        idleTicks = status == ChamberStatus.WORKING ? 0 : Math.min(idleTicks + 1, LIT_COOLDOWN);
        boolean lit = status == ChamberStatus.WORKING
                || wasLit && status != ChamberStatus.INCOMPLETE && idleTicks < LIT_COOLDOWN;
        if (lit != wasLit) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
        }
        if (lit != wasLit || rescanned) {
            setPylonsActive(level, pos, lit);
        }
    }

    private ChamberStatus process(ServerLevel level) {
        SynapseTier tier = structure.tier();
        requiredTier = null;

        ItemStackHandler inventory = getInventory();
        Optional<RecipeHolder<ResonanceRecipe>> found = inventory.getStackInSlot(BASE_SLOT).isEmpty()
                ? Optional.empty()
                : recipeCheck.getRecipeFor(new ResonanceInput(inventory.getStackInSlot(BASE_SLOT),
                        inventory.getStackInSlot(CATALYST_SLOT)), level);
        // Trocar ou tirar os ingredientes recomeça do zero.
        ResourceLocation foundId = found.map(RecipeHolder::id).orElse(null);
        if (foundId == null || !foundId.equals(recipeId)) {
            recipeId = foundId;
            energyUsed = 0;
            ticksWorked = 0;
            percent = 0;
            setChanged();
        }

        if (tier == null) {
            return ChamberStatus.INCOMPLETE;
        }
        if (found.isEmpty()) {
            return ChamberStatus.IDLE;
        }
        ResonanceRecipe recipe = found.get().value();
        if (tier.compareTo(recipe.tier()) < 0) {
            requiredTier = recipe.tier();
            return ChamberStatus.TIER_TOO_LOW;
        }
        // Simula a saída antes de gastar energia.
        if (!inventory.getStackInSlot(OUTPUT_SLOT).isEmpty() && !fitsOutput(recipe.result())) {
            return ChamberStatus.OUTPUT_FULL;
        }

        if (!redstoneAllows()) {
            return ChamberStatus.REDSTONE_OFF;
        }

        int total = (int) Math.ceil(recipe.energy()
                * AugmentEffects.coherenceEnergy(augments().count(Augment.COHERENCE)));
        int perTick = (int) Math.ceilDiv((long) total, recipe.minTicks());
        int consumed = getEnergyStorage().consume(Math.min(perTick, Math.max(0, total - energyUsed)));
        if (consumed == 0 && energyUsed < total) {
            return ChamberStatus.NO_ENERGY;
        }
        energyUsed += consumed;
        ticksWorked++;
        percent = (int) Math.min(100L * energyUsed / total, 100L * ticksWorked / recipe.minTicks());
        if (energyUsed >= total && ticksWorked >= recipe.minTicks()) {
            finish(recipe);
        }
        setChanged();
        return ChamberStatus.WORKING;
    }

    private boolean fitsOutput(ItemStack result) {
        ItemStack output = getInventory().getStackInSlot(OUTPUT_SLOT);
        return ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= output.getMaxStackSize();
    }

    private void finish(ResonanceRecipe recipe) {
        ItemStackHandler inventory = getInventory();
        inventory.extractItem(BASE_SLOT, 1, false);
        if (recipe.catalyst().isPresent()) {
            inventory.extractItem(CATALYST_SLOT, 1, false);
        }
        ItemStack output = inventory.getStackInSlot(OUTPUT_SLOT);
        ItemStack result = recipe.result().copy();
        result.grow(output.getCount());
        // Direto no slot: o isItemValid recusa inserções na saída.
        inventory.setStackInSlot(OUTPUT_SLOT, result);
        energyUsed = 0;
        ticksWorked = 0;
        percent = 0;
    }

    static void setPylonsActive(Level level, BlockPos core, boolean active) {
        for (Direction side : ChamberStructure.SIDES) {
            for (BlockPos pos : ChamberStructure.column(core, side)) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof ResonancePylonBlock
                        && state.getValue(ResonancePylonBlock.ACTIVE) != active) {
                    level.setBlock(pos, state.setValue(ResonancePylonBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    @Override
    protected int getExtraDataCount() {
        return DATA_COUNT - BASE_DATA_COUNT;
    }

    @Override
    protected int getExtraData(int index) {
        return switch (index) {
            case EXTRA_STATUS -> status.ordinal();
            case EXTRA_PERCENT -> percent;
            case EXTRA_REQUIRED_TIER -> requiredTier == null ? 0 : requiredTier.ordinal();
            default -> {
                ChamberStructure.Column column = structure.columns().get(index - EXTRA_COLUMNS);
                yield column.pylons() | (column.lowest() == null ? 0 : column.lowest().ordinal()) << 4;
            }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (recipeId != null) {
            tag.putString("recipe", recipeId.toString());
            tag.putInt("energyUsed", energyUsed);
            tag.putInt("ticksWorked", ticksWorked);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        recipeId = tag.contains("recipe") ? ResourceLocation.tryParse(tag.getString("recipe")) : null;
        energyUsed = tag.getInt("energyUsed");
        ticksWorked = tag.getInt("ticksWorked");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ResonatorCoreMenu(containerId, playerInventory, getInventory(), augments(), getDataAccess(),
                ContainerLevelAccess.create(level, worldPosition));
    }
}
