package dev.scultech.gantry;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.machine.Components;
import dev.scultech.machine.Machines;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import org.jspecify.annotations.Nullable;

/** What the gantry welds, each suit in this order. */
public enum SuitSection {
    LEGS(FormType.RIVET, 6, 2, 0), TORSO(FormType.RIVET, 7, 1, 0), ARMS(FormType.RIVET, 5, 2, 0), HELMET(FormType.RIVET, 4, 1, 1),

    LEFT_LEG(FormType.STARLING, 3, 1, 1, 0), RIGHT_LEG(FormType.STARLING, 3, 1, 1, 0), PELVIS(FormType.STARLING, 2, 0, 1, 0), CHEST(FormType.STARLING, 5, 0, 1, 0),
    BACK(FormType.STARLING, 4, 2, 1, 0), LEFT_ARM(FormType.STARLING, 3, 1, 1, 0), RIGHT_ARM(FormType.STARLING, 3, 1, 1, 0), VISOR(FormType.STARLING, 2, 0, 1, 1);

    /** The most any suit has. */
    public static final int MOST = 8;
    private static final List<SuitSection> RIVET = suit(FormType.RIVET), STARLING = suit(FormType.STARLING);

    /** What the pad takes, each with exactly one slot of its own, so that a hopper full of plates cannot block the servos. Which ones, depends on the docked suit. */
    public enum Supply {
        PLATE(FormType.RIVET, 1), SERVO(FormType.RIVET, 4), PANE(FormType.RIVET, 5),
        CINDERSTEEL(FormType.STARLING, 1), THRUSTER(FormType.STARLING, 4), CHIP(FormType.STARLING, 5), GLASS(FormType.STARLING, 6);

        private static final TagKey<Item> PLATES = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "plates/iron"));
        private static final List<Supply> FOR_RIVET = supplies(FormType.RIVET), FOR_STARLING = supplies(FormType.STARLING);

        public final FormType suit;
        public final int slot;

        Supply(FormType suit, int slot) {
            this.suit = suit;
            this.slot = slot;
        }

        private static List<Supply> supplies(FormType suit) {
            return Arrays.stream(values()).filter(supply -> supply.suit == suit).toList();
        }

        public static List<Supply> of(FormType suit) {
            return switch (suit) {
                case STARLING -> FOR_STARLING;
                case SILT, SCULTECH -> List.of();
                default -> FOR_RIVET;
            };
        }

        /** What belongs into this slot (1..6) of the pad while such a suit is docked. Null: a slot from when plates had three of them, see GantryPadBlockEntity.Items.tidy. */
        public static @Nullable Supply at(FormType suit, int slot) {
            for (Supply supply : of(suit)) if (slot == supply.slot) return supply;
            return null;
        }

        public boolean accepts(ItemStack stack) {
            return switch (this) {
                case PLATE -> stack.is(PLATES) || stack.is(Machines.IRON_PLATE);
                case SERVO -> stack.is(Machines.SERVO);
                case PANE -> stack.is(Tags.BlockItems.GLASS_PANES.item());
                case CINDERSTEEL -> stack.is(Components.CINDERSTEEL_PLATE);
                case THRUSTER -> stack.is(Components.THRUSTER);
                case CHIP -> stack.is(Components.HOMING_CHIP);
                case GLASS -> stack.is(Items.TINTED_GLASS);
            };
        }

        /** What to show for it in books. */
        public Item example() {
            return switch (this) {
                case PLATE -> Machines.IRON_PLATE.get();
                case SERVO -> Machines.SERVO.get();
                case PANE -> Items.GLASS_PANE;
                case CINDERSTEEL -> Components.CINDERSTEEL_PLATE.get();
                case THRUSTER -> Components.THRUSTER.get();
                case CHIP -> Components.HOMING_CHIP.get();
                case GLASS -> Items.TINTED_GLASS;
            };
        }
    }

    public final FormType suit;
    private final int[] needs;

    /** @param needs in the order of {@link Supply#of} */
    SuitSection(FormType suit, int... needs) {
        this.suit = suit;
        this.needs = needs;
    }

    private static List<SuitSection> suit(FormType suit) {
        return Arrays.stream(values()).filter(section -> section.suit == suit).toList();
    }

    public static List<SuitSection> of(FormType suit) {
        return switch (suit) {
            case STARLING -> STARLING;
            case SILT, SCULTECH -> List.of(); // made in one go: it is always finished
            default -> RIVET;
        };
    }

    /** 0, 1, 2... within its suit. */
    public int index() {
        return of(suit).indexOf(this);
    }

    /** Ticks to weld one section. */
    public static int ticks(FormType suit) {
        return suit == FormType.STARLING ? 400 : 200;
    }

    /** FE per tick meanwhile. */
    public static int power(FormType suit) {
        return suit == FormType.STARLING ? ModConfig.SYNCED.starlingWelding.get() : 100;
    }

    /** 0 for what the other suit is made of. */
    public int needs(Supply supply) {
        int at = Supply.of(suit).indexOf(supply);
        return at < 0 ? 0 : needs[at];
    }

    public Component title() {
        return Component.translatable("gui." + SculTech.MODID + ".gantry.section." + name().toLowerCase(Locale.ROOT));
    }
}
