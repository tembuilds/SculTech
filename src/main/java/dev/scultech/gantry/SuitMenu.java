package dev.scultech.gantry;

import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.GantryMenu.Tab;
import org.jspecify.annotations.Nullable;

/** What the screen of a machine that paints suits and changes their modules asks its menu. Paint has the button numbers of {@link GantryMenu} on all of them. */
public interface SuitMenu {
    /** Client only: what the column on the right shows. */
    Tab tab();

    void tab(Tab tab);

    FormType kind();

    /** Null: none is there. */
    @Nullable SuitData suit();

    SuitPaint colours();

    int energy();

    /** FE the machine holds. */
    int capacity();
}
