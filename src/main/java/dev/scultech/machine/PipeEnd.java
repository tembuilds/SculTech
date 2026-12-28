package dev.scultech.machine;

/** What one side of a pipe does with the block there. The wrench goes through them in this order. */
public enum PipeEnd {
    /** Things go from the line into the block. What the block pushes by itself is passed on too. The default. */
    IN,
    /** The line takes things out of the block. */
    OUT,
    OFF;

    static final PipeEnd[] ALL = values();

    PipeEnd next() {
        return ALL[(ordinal() + 1) % ALL.length];
    }
}
