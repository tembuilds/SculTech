package dev.scultech.form;

/** The eight parts a form closes over. A part protects from its lock tick on, by its share of the whole. */
public enum BodyPart {
    HEAD(0.15F), CHEST(0.25F), BACK(0.10F), PELVIS(0.10F),
    LEFT_ARM(0.10F), RIGHT_ARM(0.10F), LEFT_LEG(0.10F), RIGHT_LEG(0.10F);

    public final float share;

    BodyPart(float share) {
        this.share = share;
    }
}
