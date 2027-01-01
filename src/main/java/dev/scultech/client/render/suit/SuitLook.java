package dev.scultech.client.render.suit;

import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.RivetShape;
import dev.scultech.client.render.scultech.ScultechPlates;
import dev.scultech.client.render.scultech.ScultechShape;
import dev.scultech.client.render.silt.SiltPlates;
import dev.scultech.client.render.silt.SiltShape;
import dev.scultech.client.render.starling.StarlingShape;
import dev.scultech.form.FormType;
import dev.scultech.gantry.SuitSection;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/** What a machine has to know of a suit to show it: its pieces and its plates. {@code SuitLook.of(view.kind())}, and never ask again which suit it is. */
public final class SuitLook {
    public static final SuitLook RIVET = new SuitLook(FormType.RIVET, RivetShape.Piece.ALL, RivetShape.BOXES, () -> FormRenderers.RIVET.plates());
    public static final SuitLook STARLING = new SuitLook(FormType.STARLING, StarlingShape.Piece.ALL, StarlingShape.BOXES, () -> FormRenderers.STARLING.plates());
    public static final SuitLook SILT = new SuitLook(FormType.SILT, SiltShape.Piece.ALL, SiltShape.BOXES, SiltPlates::get);
    public static final SuitLook SCULTECH = new SuitLook(FormType.SCULTECH, SiltShape.Piece.ALL, ScultechShape.worn(false), ScultechPlates::get);

    public final FormType suit;
    /** All of them, for the hologram, the docked suit and the worn one. */
    public final List<SuitPiece> pieces;
    public final List<? extends SuitBox> boxes;
    private final List<List<SuitPiece>> carried;
    private final Supplier<@Nullable SuitPlates> plates;

    private SuitLook(FormType suit, List<? extends SuitPiece> pieces, List<? extends SuitBox> boxes, Supplier<@Nullable SuitPlates> plates) {
        this.suit = suit;
        this.pieces = List.copyOf(pieces);
        this.boxes = boxes;
        this.plates = plates;
        carried = IntStream.rangeClosed(0, SuitSection.of(suit).size()).mapToObj(section -> this.pieces.stream().filter(piece -> piece.section() == section && piece.holder() == piece).toList()).toList();
    }

    public static SuitLook of(FormType suit) {
        return switch (suit) {
            case STARLING -> STARLING;
            case SILT -> SILT;
            case SCULTECH -> SCULTECH;
            default -> RIVET;
        };
    }

    /** What the arms bring for this section, 1.., one after the other. A Rivet's visor comes with its helmet. */
    public List<SuitPiece> carried(int section) {
        return carried.get(section);
    }

    /** Null before the first resource load. */
    public @Nullable SuitPlates plates() {
        return plates.get();
    }

    /** On its hook. */
    public static RivetMotion.Placement docked(SuitPiece piece) {
        return RivetMotion.docked(piece);
    }
}
