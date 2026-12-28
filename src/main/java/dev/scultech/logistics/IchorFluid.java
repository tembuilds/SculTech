package dev.scultech.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/** Thick: it creeps, reaches only a few blocks and is slow to wade through. Two sources never make a third. */
public class IchorFluid extends BaseFlowingFluid {
    IchorFluid(Fluid.Properties properties) {
        super(properties, Ichor.BLOCK);
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 20;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return 2;
    }

    @Override
    public double getFlowScale(Level level) {
        return 0.004;
    }

    /** Nothing washes it away, or water from above would destroy sources. */
    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
        return false;
    }

    /** As in water, but with this fluid's own drag and without sprinting. Runs on both sides for players. */
    @Override
    public boolean move(LivingEntity entity, Vec3 input, double gravity) {
        boolean falling = entity.getDeltaMovement().y <= 0;
        double from = entity.getY();
        entity.moveRelative(0.02F, input);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        Vec3 slowed = entity.getDeltaMovement().multiply(getDrag(), 0.8, getDrag());
        entity.setDeltaMovement(entity.getFluidFallingAdjustedMovement(gravity, falling, slowed));
        Vec3 now = entity.getDeltaMovement();
        if (entity.isJumping() && entity.horizontalCollision && entity.isFree(now.x, now.y + 0.6 - entity.getY() + from, now.z)) {
            entity.setDeltaMovement(now.x, 0.3, now.z); // climbs out at the edge
        }
        return true;
    }

    @Override
    protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (random.nextInt(120) != 0 || !level.getBlockState(pos.above()).isAir()) return;
        double x = pos.getX() + random.nextDouble(), y = pos.getY() + state.getOwnHeight(), z = pos.getZ() + random.nextDouble();
        level.addParticle(ParticleTypes.SCULK_CHARGE_POP, x, y + 0.05, z, 0, 0.02, 0);
        level.playLocalSound(x, y, z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.15F, 0.5F + random.nextFloat() * 0.2F, false);
    }
}
