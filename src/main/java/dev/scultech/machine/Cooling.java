package dev.scultech.machine;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The cooling rule: only the best block that touches a machine counts. Worst to best. */
public enum Cooling {
    NONE(10), WATER(15), PACKED_ICE(20), BLUE_ICE(30);

    /** Multiplier times ten, so that everything stays a whole number. */
    public final int tenths;
    public final String key = "gui.scultech.cooling." + name().toLowerCase(Locale.ROOT);

    Cooling(int tenths) {
        this.tenths = tenths;
    }

    public int apply(int amount) {
        return amount * tenths / 10;
    }

    public static Cooling of(BlockState state) {
        if (state.is(Blocks.BLUE_ICE)) return BLUE_ICE;
        if (state.is(Blocks.PACKED_ICE)) return PACKED_ICE;
        return state.getFluidState().is(Fluids.WATER) ? WATER : NONE;
    }

    public static Cooling around(Level level, BlockPos pos) {
        Cooling best = NONE;
        for (Direction side : Direction.values()) {
            BlockPos there = pos.relative(side);
            if (!level.isLoaded(there)) continue;
            Cooling found = of(level.getBlockState(there));
            if (found.compareTo(best) > 0) best = found;
        }
        return best;
    }

    public static Cooling byId(int id) {
        return values()[Math.clamp(id, 0, values().length - 1)];
    }
}
