package dev.scultech.research;

import dev.scultech.ModConfig;
import dev.scultech.form.Strain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Holds one vial. The research itself is in the vial; every move is judged here, whatever a client says. */
public class ResearcherBlockEntity extends BlockEntity implements MenuProvider {
    /** One place: a vial, or the sample it became. */
    final SimpleContainer vial = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            ResearcherBlockEntity.this.vialChanged();
        }
    };

    public ResearcherBlockEntity(BlockPos pos, BlockState state) {
        super(Researcher.ENTITY.get(), pos, state);
    }

    private void vialChanged() {
        setChanged();
        if (level == null || isRemoved()) return;
        refit();
        BlockState state = level.getBlockState(worldPosition); // not getBlockState(): the block may be going right now
        if (state.is(Researcher.BLOCK) && state.getValue(ResearcherBlock.LIT) == vial.isEmpty()) {
            level.setBlock(worldPosition, state.setValue(ResearcherBlock.LIT, !vial.isEmpty()), Block.UPDATE_CLIENTS);
        }
    }

    /** A dish of an older version gets one of today's: same strand, and hints work on it. */
    private void refit() {
        Research research = research();
        if (level instanceof ServerLevel server && research != null && Boards.solution(research.dish()).isEmpty()) set(Research.start(research.strain(), server.getRandom()));
    }

    public ItemStack vial() {
        return vial.getItem(0);
    }

    public @Nullable Research research() {
        return vial().get(Researcher.RESEARCH);
    }

    /** Takes one vial. False, and nothing taken, if it is not one or something is in here already. */
    public boolean insert(ItemStack stack) {
        if (!vial.isEmpty() || !stack.is(Researcher.GENE_VIAL)) return false;
        vial.setItem(0, stack.split(1));
        play(null, SoundEvents.BOTTLE_EMPTY, 0.8F, 0.7F);
        return true;
    }

    private void set(Research research) {
        ItemStack next = vial().copy();
        next.set(Researcher.RESEARCH, research);
        vial.setItem(0, next);
    }

    // ---- what a player may ask for

    /** Once chosen, the strand of a vial stays. */
    public boolean start(Strain strain) {
        if (level == null || !vial().is(Researcher.GENE_VIAL) || research() != null) return false;
        set(Research.start(strain, level.getRandom()));
        play(null, SoundEvents.SCULK_BLOCK_SPREAD, 1F, 0.8F);
        return true;
    }

    public boolean place(int cell, int organ) {
        Research research = research();
        if (research == null) return false;
        var next = research.with(cell, organ);
        next.ifPresent(this::set);
        return next.isPresent();
    }

    public boolean clear() {
        Research research = research();
        if (research == null || research.layout().equals(Dish.BARE)) return false;
        set(research.cleared());
        return true;
    }

    /** True if the dish was solved: the sample lies there now. A failed pulse changes nothing. */
    public boolean pulse(Player by) {
        Research research = research();
        if (!(level instanceof ServerLevel server) || research == null || !research.solved()) return false;
        vial.setItem(0, Researcher.sample(research.strain()));
        Researcher.learn(by, research.strain());
        // The one who solved it still watches the growth, and hears this from the screen at the end of it.
        play(by, SoundEvents.SCULK_CATALYST_BLOOM, 1.5F, 0.7F);
        server.sendParticles(ParticleTypes.SCULK_SOUL, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.02);
        return true;
    }

    /** Shows one correct step for the player's levels. False, and nothing taken, if there is none left to show or they cannot pay. */
    public boolean hint(Player player) {
        Research research = research();
        if (!(level instanceof ServerLevel) || research == null || !Researcher.canPay(player)) return false;
        var next = research.hinted();
        if (next.isEmpty()) return false;
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-ModConfig.SYNCED.researchHint.getAsInt());
        set(next.get());
        play(null, SoundEvents.SCULK_CLICKING, 0.8F, 1.6F);
        return true;
    }

    private void play(@Nullable Player notFor, SoundEvent sound, float volume, float pitch) {
        if (level instanceof ServerLevel server) server.playSound(notFor, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // ---- saving

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("vial", ItemStack.OPTIONAL_CODEC, vial());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        vial.getItems().set(0, input.read("vial", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, vial);
    }

    // ---- menu

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        refit();
        return new ResearcherMenu(containerId, inventory, vial, this);
    }
}
