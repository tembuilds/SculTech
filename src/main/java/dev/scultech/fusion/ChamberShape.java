package dev.scultech.fusion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.jspecify.annotations.Nullable;

/** Where the 26 blocks of a fusion chamber stand: a floor of 5 by 3 with the heart in its middle, and a ring of 5 by 5 over it. Both sides, loads nothing. */
public final class ChamberShape {
    public enum Part {
        CASING, FLUX, ICHOR;

        public Block block() {
            return switch (this) {
                case CASING -> Chamber.CASING.get();
                case FLUX -> Chamber.FLUX_INJECTOR.get();
                case ICHOR -> Chamber.ICHOR_INJECTOR.get();
            };
        }
    }

    /** What a casing looks like. LOOSE: in no whole chamber. */
    public enum Look implements StringRepresentable {
        LOOSE, TECH, SCULK, SEAM;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** From the heart, as on the models of the suit: +x to the left of whoever stands in it, -z to the front. But +y up. */
    public record Cell(int x, int y, int z, Part part) {
        public BlockPos at(BlockPos heart, Direction facing) {
            return heart.relative(facing.getCounterClockWise(), x).above(y).relative(facing, -z);
        }

        Look look() {
            return x < 0 ? Look.TECH : x > 0 ? Look.SCULK : Look.SEAM;
        }
    }

    public static final List<Cell> CELLS;

    static {
        List<Cell> cells = new ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) cells.add(new Cell(x, 0, z, Part.CASING));
        for (int y = 1; y <= 3; y++) for (int x : new int[] {-2, 2}) cells.add(new Cell(x, y, 0, y != 2 ? Part.CASING : x < 0 ? Part.FLUX : Part.ICHOR));
        for (int x = -2; x <= 2; x++) cells.add(new Cell(x, 4, 0, Part.CASING));
        CELLS = List.copyOf(cells);
    }

    /** The cells whose block is not there. Empty: the chamber is whole. */
    public static List<Cell> missing(BlockGetter level, BlockPos heart, Direction facing) {
        return CELLS.stream().filter(cell -> !level.getBlockState(cell.at(heart, facing)).is(cell.part.block())).toList();
    }

    static boolean loaded(Level level, BlockPos heart, Direction facing) {
        return level.isLoaded(heart.relative(facing.getCounterClockWise(), 2).relative(facing)) && level.isLoaded(heart.relative(facing.getClockWise(), 2).relative(facing.getOpposite()))
                && level.isLoaded(heart.relative(facing.getCounterClockWise(), 2).relative(facing.getOpposite())) && level.isLoaded(heart.relative(facing.getClockWise(), 2).relative(facing));
    }

    /**
     * The heart of the whole chamber that this block is a part of.
     * shortcut: of two chambers that share an injector only one is fed, give the block its own heart if somebody builds that.
     */
    static @Nullable HeartBlockEntity heart(Level level, BlockPos pos, Part part) {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (Cell cell : CELLS) {
            if (cell.part != part) continue;
            BlockPos at = pos.offset(pos.subtract(cell.at(pos, facing)));
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof HeartBlockEntity heart && heart.whole() && level.getBlockState(at).getValue(HorizontalDirectionalBlock.FACING) == facing) return heart;
        }
        return null;
    }

    private ChamberShape() {}
}
