package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.NanoCombat;
import dev.scultech.ability.Tentacles;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jspecify.annotations.Nullable;

/** Works out every tick what the form gives, so login, respawn and dimension changes need no code of their own. Changes only what differs. */
final class FormAttributes {
    private static final Identifier FORM = SculTech.id("form");
    private static final Identifier SCENE = SculTech.id("scene");
    private static final Identifier BLADE = SculTech.id("nanoforge");
    private static final float DEAD_ARMOUR = 10F, DEAD_TOUGHNESS = 4F, DEAD_SPEED = -0.4F;
    private static final float SCENE_SPEED = -0.4F;
    private static final double JUMP_SPEED = 0.42F, GRAVITY = 0.08, AIR = 0.98, HAND_DAMAGE = 1, HAND_SPEED = 4; // of vanilla

    private FormAttributes() {}

    static void update(ServerPlayer player) {
        FormState form = ModAttachments.form(player);
        FormType worn = form.worn().orElse(null);
        float share = form.share(player.level().getGameTime());
        for (FormStat stat : FormStat.values()) {
            double amount = worn == null ? 0 : amount(player, worn, stat) * share;
            switch (stat) {
                case ARMOUR -> set(player, Attributes.ARMOR, FORM, amount, Operation.ADD_VALUE);
                case TOUGHNESS -> set(player, Attributes.ARMOR_TOUGHNESS, FORM, amount, Operation.ADD_VALUE);
                case REDUCTION -> {} // FormDamage
                case KNOCKBACK -> set(player, Attributes.KNOCKBACK_RESISTANCE, FORM, amount, Operation.ADD_VALUE);
                case SAFE_FALL -> set(player, Attributes.SAFE_FALL_DISTANCE, FORM, amount, Operation.ADD_VALUE);
                case DAMAGE -> set(player, Attributes.ATTACK_DAMAGE, FORM, amount, Operation.ADD_VALUE);
                case ATTACK_SPEED -> set(player, Attributes.ATTACK_SPEED, FORM, amount, Operation.ADD_MULTIPLIED_BASE);
                case SPEED -> set(player, Attributes.MOVEMENT_SPEED, FORM, amount, Operation.ADD_MULTIPLIED_BASE);
                case JUMP -> set(player, Attributes.JUMP_STRENGTH, FORM, amount <= 0 ? 0 : jumpSpeed(jumpHeight(JUMP_SPEED) + amount) - JUMP_SPEED, Operation.ADD_VALUE);
                case STEP -> set(player, Attributes.STEP_HEIGHT, FORM, amount, Operation.ADD_VALUE);
                case MINING -> set(player, Attributes.BLOCK_BREAK_SPEED, FORM, amount, Operation.ADD_MULTIPLIED_BASE);
                case SWIMMING -> set(player, NeoForgeMod.SWIM_SPEED, FORM, amount, Operation.ADD_MULTIPLIED_BASE);
            }
        }
        boolean arm = SuitModule.LONG_ARM.works(player), blade = NanoCombat.ready(player);
        set(player, Attributes.ATTACK_DAMAGE, BLADE, blade ? (worn == FormType.SCULTECH ? ModConfig.SYNCED.scultechBlade : ModConfig.SYNCED.nanoforgeDamage).get() - HAND_DAMAGE : 0, Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_SPEED, BLADE, blade ? ModConfig.SYNCED.nanoforgeSpeed.get() - HAND_SPEED : 0, Operation.ADD_VALUE);
        double reach = Tentacles.reach(player);
        set(player, Attributes.BLOCK_INTERACTION_RANGE, FORM, arm ? ModConfig.SYNCED.longArm.get() : reach > 0 ? Math.max(0, reach - player.getAttributeBaseValue(Attributes.BLOCK_INTERACTION_RANGE)) : 0, Operation.ADD_VALUE);
        set(player, Attributes.ENTITY_INTERACTION_RANGE, FORM, arm ? ModConfig.SYNCED.longArmHit.get() : 0, Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, SCENE, slowed(form) ? SCENE_SPEED : 0F, Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static double amount(ServerPlayer player, FormType worn, FormStat stat) {
        double amount = stat.amount(worn) + extra(player, stat);
        if (stat == FormStat.SWIMMING && SuitModule.SEALED_HELMET.in(player)) amount = Math.max(amount, 0);
        if (!powered(player, worn)) {
            if (stat == FormStat.ARMOUR) return Math.min(amount, DEAD_ARMOUR);
            if (stat == FormStat.TOUGHNESS) return Math.min(amount, DEAD_TOUGHNESS);
            if (stat == FormStat.SPEED) return DEAD_SPEED;
        }
        boolean exhausted = !player.hasInfiniteMaterials() && Forms.exhausted(worn, ModAttachments.vitals(player));
        return stat.boost && exhausted ? Math.min(amount, 0) : amount;
    }

    /** What modules and upgrades add. Percent as a fraction. */
    static double extra(ServerPlayer player, FormStat stat) {
        ModConfig.Synced config = ModConfig.SYNCED;
        return switch (stat) {
            case SPEED -> SuitModule.SERVO_BOOSTERS.in(player) ? config.servoBoosters.get() / 100 : Upgrade.LIGHT_FEET.in(player) ? config.lightFeet.get() / 100 : 0;
            case ARMOUR -> Upgrade.THICK_HIDE.in(player) ? config.thickHide.get() : 0;
            case REDUCTION -> Upgrade.CHITIN.in(player) ? config.chitin.get() / 100 : 0;
            case DAMAGE -> Upgrade.SHARP_CLAWS.in(player) ? config.sharpClaws.get() : 0;
            case ATTACK_SPEED -> frenzy(player);
            default -> 0;
        };
    }

    private static double frenzy(ServerPlayer player) {
        Body body = Body.of(player);
        if (body.clock >= body.frenzyUntil || !Upgrade.FRENZY.in(player)) return 0;
        return Math.min(body.frenzy * ModConfig.SYNCED.frenzy.get(), ModConfig.SYNCED.frenzyMost.get()) / 100;
    }

    /** How high one gets, leaving the ground at this speed. */
    static double jumpHeight(double speed) {
        double height = 0;
        for (double v = speed; v > 0; v = (v - GRAVITY) * AIR) height += v;
        return height;
    }

    private static double jumpSpeed(double height) {
        double low = 0, high = 4;
        for (int i = 0; i < 30; i++) {
            double middle = (low + high) / 2;
            if (jumpHeight(middle) < height) low = middle;
            else high = middle;
        }
        return high;
    }

    /** A suit at 0 FE is dead weight. */
    static boolean powered(ServerPlayer player, FormType worn) {
        return !worn.isTech() || player.hasInfiniteMaterials() || ModAttachments.vitals(player).energy() > 0;
    }

    private static boolean slowed(FormState form) {
        return form.scene().map(scene -> scene.type().handsBusy() && !scene.type().clamped).orElse(false);
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount, Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        @Nullable AttributeModifier now = instance.getModifier(id);
        if (amount == 0) {
            if (now != null) instance.removeModifier(id);
        } else if (now == null || now.amount() != amount) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }
}
