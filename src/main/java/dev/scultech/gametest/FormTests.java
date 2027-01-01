package dev.scultech.gametest;

import com.mojang.authlib.GameProfile;
import dev.scultech.form.FormStat;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitDock;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.SymbioteVessel;
import dev.scultech.form.Vitals;
import dev.scultech.form.Wardrobe;
import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The rules of what a player wears and hosts. The machines here are stand-ins that only do what the interfaces promise. */
final class FormTests {
    private static final BlockPos PAD = new BlockPos(4, 0, 4), CRADLE = new BlockPos(4, 0, 6);
    private static final int FULL = FormType.RIVET.capacity;
    /** All that need no nanobot fabricator. Those have SiltTests. */
    /** Without those of the suits that live in their wearer: see SiltTests, SiltSuitTests and ScultechTests. */
    private static final List<SceneType> SCENES = java.util.Arrays.stream(SceneType.values()).filter(type -> !type.surgical() && (type.suit() == null || !type.suit().implanted())).toList();

    /** A pad with a slot for one suit and four for armour. */
    private static final class Dock extends BlockEntity implements SuitDock {
        ItemStack suit = ItemStack.EMPTY;
        final List<ItemStack> armour = new ArrayList<>();
        boolean arms = true;

        Dock(BlockPos pos, BlockState state) {
            super(BlockEntityTypes.DECORATED_POT, pos, state);
        }

        @Override
        public Answer canDress(ServerPlayer player) {
            return suit.isEmpty() ? Answer.NO_SUIT : !Gantry.data(suit).finished() ? Answer.UNFINISHED : arms ? Answer.READY : Answer.NO_ARMS;
        }

        @Override
        public ItemStack release(ServerPlayer player) {
            ItemStack out = suit;
            suit = ItemStack.EMPTY;
            return out;
        }

        @Override
        public ItemStack docked() {
            return suit;
        }

        @Override
        public ItemStack recall(ServerPlayer player) {
            return release(player);
        }

        @Override
        public boolean canTakeBack(ServerPlayer player) {
            return suit.isEmpty() && arms;
        }

        @Override
        public boolean dock(ItemStack back) {
            if (!suit.isEmpty() || !arms) return false;
            suit = back;
            return true;
        }

        @Override
        public ItemStack storeArmour(ItemStack piece) {
            armour.add(piece);
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack takeArmour(ItemStack like) {
            for (ItemStack piece : armour) {
                if (ItemStack.isSameItemSameComponents(piece, like)) {
                    armour.remove(piece);
                    return piece;
                }
            }
            return ItemStack.EMPTY;
        }

        @Override
        public boolean intact() {
            return arms;
        }

        @Override
        public Vec3 anchor() {
            return Vec3.atBottomCenterOf(getBlockPos().above());
        }

        @Override
        public float yaw() {
            return 90F;
        }
    }

    private static final class Vessel extends BlockEntity implements SymbioteVessel {
        SymbioteData inside;

        Vessel(BlockPos pos, BlockState state) {
            super(BlockEntityTypes.DECORATED_POT, pos, state);
        }

        @Override
        public boolean canReceive(ServerPlayer player) {
            return inside == null;
        }

        @Override
        public boolean receive(SymbioteData symbiote) {
            if (inside != null) return false;
            inside = symbiote;
            return true;
        }
    }

    /** A player on a pad next to a cradle, and everything needed to look at what became of them. */
    private static final class Stage {
        final GameTestHelper helper;
        ServerPlayer player;
        Dock dock;
        SuitDock place;
        Vessel vessel;

        /** With a real pad instead of the stand-in. */
        Stage(GameTestHelper helper, SuitDock pad) {
            this.helper = helper;
            dock = new Dock(helper.absolutePos(PAD), Blocks.DECORATED_POT.defaultBlockState()); // in no world, always empty
            place = pad;
            player = Tests.player(helper, PAD.above());
            player.getFoodData().setFoodLevel(10);
        }

        Stage(GameTestHelper helper) {
            this.helper = helper;
            build();
            player = Tests.player(helper, PAD.above());
            player.getFoodData().setFoodLevel(10); // no healing from food
        }

        void build() {
            helper.setBlock(PAD, Blocks.AIR);
            helper.setBlock(CRADLE, Blocks.AIR);
            helper.setBlock(PAD, Blocks.DECORATED_POT);
            helper.setBlock(CRADLE, Blocks.DECORATED_POT);
            dock = new Dock(helper.absolutePos(PAD), Blocks.DECORATED_POT.defaultBlockState());
            vessel = new Vessel(helper.absolutePos(CRADLE), Blocks.DECORATED_POT.defaultBlockState());
            place = dock;
            helper.getLevel().setBlockEntity(dock);
            helper.getLevel().setBlockEntity(vessel);
        }

        FormState form() {
            return ModAttachments.form(player);
        }

        Vitals vitals() {
            return ModAttachments.vitals(player);
        }

        boolean wears(FormType type) {
            return form().worn().equals(Optional.ofNullable(type));
        }

        /** Lives through some ticks at once: the running scene is moved into the past, since the game time stands still meanwhile. */
        void pass(int ticks) {
            for (int i = 0; i < ticks; i++) {
                form().scene().ifPresent(s -> ModAttachments.setForm(player, form().withScene(Optional.of(
                        new Scene(s.type(), s.start() - 1, s.from(), s.rate(), s.anchor(), s.yaw(), s.machine(), s.seed())))));
                player.doTick();
            }
        }

        /** Everything new, for the next round of a loop. Never the ground between two rounds: leftovers are what we look for. */
        void reset() {
            Forms.wear(player, null);
            Forms.host(player, null, 0);
            ModAttachments.setForm(player, FormState.NONE);
            ModAttachments.setVitals(player, Vitals.EMPTY);
            ModAttachments.setWardrobe(player, Wardrobe.EMPTY);
            player.removeData(ModAttachments.HOME);
            player.getInventory().clearContent();
            for (ItemEntity item : dropped()) item.discard();
            if (dock.isRemoved() || !dock.suit.isEmpty() || !dock.armour.isEmpty() || !dock.arms || vessel.isRemoved() || vessel.inside != null) build();
            player.getFoodData().setFoodLevel(10); // no healing from food
            player.setHealth(player.getMaxHealth());
            home();
        }

        void home() {
            Vec3 at = place.anchor();
            player.snapTo(at.x, at.y, at.z, 0F, 0F);
            player.setDeltaMovement(Vec3.ZERO);
        }

        List<ItemEntity> dropped() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(PAD)).inflate(7), Entity::isAlive);
        }

        int count(Item item) {
            int sum = player.getInventory().countItem(item) + ModAttachments.wardrobe(player).suit().getCount() * (ModAttachments.wardrobe(player).suit().is(item) ? 1 : 0);
            for (ItemEntity entity : dropped()) sum += entity.getItem().is(item) ? entity.getItem().getCount() : 0;
            sum += dock.isRemoved() || !dock.suit.is(item) ? 0 : 1;
            for (ItemStack piece : dock.armour) sum += piece.is(item) ? 1 : 0;
            return sum;
        }

        int symbiotes() {
            return (form().host() == Host.SYMBIOTE && form().genome().isPresent() ? 1 : 0) + (vessel.inside != null ? 1 : 0);
        }

        void armour(Item head, Item chest, Item legs, Item feet) {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(feet));
        }

        void diamonds() {
            armour(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
        }

        boolean armoured() {
            return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                    && player.getItemBySlot(EquipmentSlot.LEGS).is(Items.DIAMOND_LEGGINGS) && player.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS);
        }

        void fillInventory() {
            for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }

        void check(boolean condition, String message) {
            helper.assertTrue(condition, message);
        }

        void near(double value, double expected, double tolerance, String what) {
            helper.assertTrue(Math.abs(value - expected) <= tolerance, what + ": expected " + expected + " but was " + value);
        }

        void done() {
            for (ItemEntity item : dropped()) item.discard();
            Tests.remove(player);
            helper.succeed();
        }
    }

    private static final List<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>> BODY = List.of(Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED, Attributes.MOVEMENT_SPEED,
            Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT, Attributes.BLOCK_BREAK_SPEED, net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED, Attributes.KNOCKBACK_RESISTANCE, Attributes.SAFE_FALL_DISTANCE);

    private static double[] body(Stage s) {
        return BODY.stream().mapToDouble(s.player::getAttributeValue).toArray();
    }

    /** The approved table, in the order of BODY, on top of a bare player. 0.5828 is what it takes to jump 2.25 blocks. */
    private static double[] worn(FormType type) {
        return switch (type) {
            case RIVET -> new double[] {5, 3.6, 0.09, 0.42F, 0.6, 1.25, 0.8, 0.5, 15};
            case REAVER -> new double[] {3, 4.8, 0.11, 0.42F, 0.6, 1, 1, 0.2, 11};
            case STALKER -> new double[] {1, 4, 0.125, 0.5828, 1, 1, 1.2, 0, 15};
            case HOWLER -> new double[] {1, 4, 0.105, 0.42F, 0.6, 1, 1.1, 0.3, 11};
            case BROOD -> new double[] {2, 4, 0.1, 0.42F, 0.6, 1, 1, 0.1, 11};
            case GRAPPLER -> new double[] {2, 4, 0.095, 0.42F, 1, 1.25, 1, 0.4, 13};
            case STARLING -> new double[] {7, 4, 0.11, 0.42F, 1, 1.5, 1, 0.4, 3};
            case SILT, SCULTECH -> throw new IllegalArgumentException("not worn yet");
        };
    }

    private static void same(Stage s, double[] is, double[] expected, String when) {
        for (int i = 0; i < is.length; i++) s.near(is[i], expected[i], 0.002, when + ", " + BODY.get(i).getRegisteredName());
    }

    private static ItemStack starling(int energy) {
        ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.STARLING).withEnergy(energy));
        return suit;
    }

    /** The suit that this scene is about. */
    private static Item suitOf(SceneType type) {
        return Gantry.suit(type.suit() == null ? FormType.RIVET : type.suit());
    }

    private static ItemStack suit(int energy) {
        ItemStack suit = new ItemStack(Gantry.RIVET_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.RIVET).withEnergy(energy));
        return suit;
    }

    /** Folded up on the back, the way it gets there in the game. */
    private static void stow(Stage s, ItemStack suit) {
        s.dock.suit = suit;
        Forms.toggle(s.player);
        s.pass(120);
        s.dock.arms = false;
        Forms.toggle(s.player);
        s.pass(40);
        s.dock.arms = true;
        s.check(s.form().stowed() && s.form().worn().isEmpty(), "not stowed: " + s.form());
    }

    private static ItemStack carried(Stage s) {
        return ModAttachments.wardrobe(s.player).suit();
    }

    /** Starts a scene the way a player would, with one suit or one symbiote in the world, and diamond armour where that makes sense. */
    private static void begin(Stage s, SceneType type) {
        switch (type) {
            case RIVET_DRESS -> {
                s.dock.suit = suit(1000);
                s.diamonds();
                Forms.toggle(s.player);
            }
            case RIVET_UNDRESS, RIVET_EJECT -> {
                s.diamonds();
                Forms.wear(s.player, FormType.RIVET);
                if (type == SceneType.RIVET_EJECT) s.dock.arms = false;
                Forms.toggle(s.player);
            }
            case RIVET_UNFOLD -> {
                stow(s, suit(1000));
                s.dock.arms = false;
                s.diamonds();
                Forms.toggle(s.player);
            }
            case STARLING_CALL -> {
                stow(s, starling(500_000));
                s.dock.arms = false;
                s.diamonds();
                Forms.toggle(s.player);
                s.dock.arms = true;
            }
            case STARLING_DRESS, STARLING_LEAVE -> {
                s.dock.suit = starling(500_000);
                s.diamonds();
                Forms.toggle(s.player);
                if (type == SceneType.STARLING_DRESS) break;
                s.pass(SceneType.STARLING_DRESS.length);
                Forms.toggle(s.player);
            }
            case SYMBIOTE_FIRST_BOND -> {
                s.diamonds();
                Forms.bond(s.player, new Genome(Strain.STALKER, 1, 0xFF00FF), 1000, s.vessel.getBlockPos());
            }
            case SYMBIOTE_MANIFEST -> {
                s.diamonds();
                Forms.host(s.player, FormType.REAVER, 0);
                Forms.toggle(s.player);
            }
            case SYMBIOTE_RETRACT -> {
                s.diamonds();
                Forms.wear(s.player, FormType.REAVER);
                Forms.toggle(s.player);
            }
            case REFUSE_SUIT -> {
                s.dock.suit = suit(1000);
                s.diamonds();
                Forms.host(s.player, FormType.REAVER, 0);
                Forms.toggle(s.player);
            }
            case REFUSE_SYMBIOTE -> {
                s.diamonds();
                Forms.wear(s.player, FormType.RIVET);
                Forms.bond(s.player, new Genome(Strain.STALKER, 1, 0), 1000, s.vessel.getBlockPos());
            }
            case SEVERANCE -> {
                s.diamonds();
                Forms.host(s.player, FormType.REAVER, 0);
                Forms.sever(s.player, s.vessel.getBlockPos());
            }
        }
        s.check(s.form().scene().map(Scene::type).equals(Optional.of(type)), type + " did not start, but " + s.form());
    }

    /** One suit, one symbiote, four pieces of armour: wherever they are now, none is missing and none is doubled. */
    private static void audit(Stage s, SceneType type, String when) {
        boolean suit = type == SceneType.REFUSE_SUIT || type.suit() != null || type == SceneType.REFUSE_SYMBIOTE;
        boolean symbiote = type == SceneType.REFUSE_SUIT || type == SceneType.SEVERANCE || type.name().startsWith("SYMBIOTE");
        s.helper.assertValueEqual(s.count(suitOf(type)), suit ? 1 : 0, when + ", suits");
        s.helper.assertValueEqual(s.symbiotes(), symbiote ? 1 : 0, when + ", symbiotes");
        for (Item piece : List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)) {
            s.helper.assertValueEqual(s.count(piece), 1, when + ", " + piece);
        }
        s.check(s.form().worn().isEmpty() || !s.armoured(), when + ": armour and form at once");
        s.check(!s.form().stowed() || s.form().worn().isEmpty() && s.form().host() == Host.EMPTY && !carried(s).isEmpty(), when + ": stowed and something else, " + s.form());
        s.check(s.form().stowed() || s.form().worn().map(FormType::isTech).orElse(false) ? s.form().host() == Host.EMPTY : ModAttachments.wardrobe(s.player).suit().isEmpty(),
                when + ": two things at once, " + s.form());
    }

    /** Every scene, stopped at every tick, in every way a scene can be stopped. */
    private static void everyBeat(GameTestHelper helper, String way, Consumer<Stage> stop) {
        Stage s = new Stage(helper);
        for (SceneType type : SCENES) {
            for (int tick = 0; tick <= type.length; tick++) {
                String when = type + " at " + tick + " " + way;
                s.reset();
                begin(s, type);
                s.pass(tick);
                boolean over = s.form().scene().isEmpty();
                s.check(over == (tick == type.length), when + ": over = " + over);
                audit(s, type, when + ", before");
                stop.accept(s);
                audit(s, type, when);
                boolean worn = type == SceneType.REFUSE_SYMBIOTE || over && type.kind == SceneType.Kind.ON;
                if (way.equals("interrupted")) {
                    s.check(s.form().scene().isEmpty() && s.form().worn().isPresent() == worn, when + ": " + s.form());
                    s.check(worn || s.armoured(), when + ": armour is not back on");
                }
            }
        }
        s.done();
    }

    static void add(Tests tests) {
        tests.test("form_every_beat_interrupted", 20, helper -> everyBeat(helper, "interrupted", s -> Forms.interrupt(s.player)));
        tests.test("form_every_beat_moved_away", 20, helper -> everyBeat(helper, "moved away", s -> {
            boolean clamped = s.form().scene().map(scene -> scene.type().clamped).orElse(false);
            s.player.snapTo(s.player.getX() + 1.3, s.player.getY(), s.player.getZ(), 0F, 0F);
            s.pass(1);
            s.check(!clamped || s.form().scene().isEmpty(), "still playing although the player is gone");
        }));
        tests.test("form_every_beat_machine_gone", 20, helper -> everyBeat(helper, "machine gone", s -> {
            boolean clamped = s.form().scene().map(scene -> scene.type().clamped).orElse(false);
            boolean docked = !s.dock.suit.isEmpty();
            helper.setBlock(CRADLE, Blocks.AIR);
            if (docked) s.dock.arms = false; // the suit in the pad is the pad's business
            else helper.setBlock(PAD, Blocks.AIR);
            s.pass(1);
            s.check(!clamped || s.form().scene().isEmpty(), "still playing although the machine is gone");
        }));
        tests.test("form_every_beat_v_again", 20, helper -> everyBeat(helper, "V again", s -> {
            Optional<Scene> before = s.form().scene();
            Forms.toggle(s.player);
            if (before.isEmpty()) return;
            SceneType type = before.get().type();
            float frame = before.get().frame(s.player.level().getGameTime(), 0F);
            s.pass((int) (frame / 2F) + 2);
            if (type.reversible()) {
                s.check(s.form().scene().isEmpty(), type + ": twice as fast backwards");
                s.check(s.form().worn().isPresent() == (type.kind == SceneType.Kind.OFF), type + ": not back where it began, " + s.form());
                if (type == SceneType.RIVET_DRESS || type == SceneType.STARLING_DRESS) s.check(!s.dock.suit.isEmpty(), "the suit is not back on the pad");
            }
        }));
        tests.test("form_every_beat_logout", 20, helper -> everyBeat(helper, "logout", s -> {
            net.neoforged.neoforge.event.EventHooks.firePlayerLoggedOut(s.player);
            s.check(s.form().scene().isEmpty(), "a scene was saved");
        }));

        tests.test("form_v_three_times", 5, helper -> {
            Stage s = new Stage(helper);
            begin(s, SceneType.RIVET_DRESS);
            s.pass(50);
            Forms.toggle(s.player);
            s.pass(10);
            s.near(s.form().scene().get().frame(helper.getLevel().getGameTime(), 0F), 30, 0.01, "frame after 10 ticks backwards");
            Forms.toggle(s.player);
            s.pass(89);
            s.check(s.form().scene().isPresent(), "over too early");
            s.pass(1);
            s.check(s.form().ready() && s.wears(FormType.RIVET), "not dressed: " + s.form());
            s.helper.assertValueEqual(s.vitals().energy(), 1000 - 5 * 150, "energy after 150 ticks");
            s.done();
        });
        tests.test("form_refused_suit", 5, helper -> {
            Stage s = new Stage(helper);
            begin(s, SceneType.REFUSE_SUIT);
            s.pass(23);
            s.near(s.player.getHealth(), 20, 0, "health before the slap");
            s.pass(1);
            s.near(s.player.getHealth(), 16, 0.01, "health after the slap");
            s.pass(6);
            s.check(s.form().scene().isEmpty() && s.form().worn().isEmpty() && s.dock.suit.is(Gantry.RIVET_SUIT.get()), "" + s.form());
            s.player.setHealth(3F);
            Forms.toggle(s.player);
            s.pass(30);
            s.near(s.player.getHealth(), 1, 0.01, "it never kills");
            audit(s, SceneType.REFUSE_SUIT, "after two refusals");
            s.done();
        });
        tests.test("form_commands", 5, helper -> {
            Stage s = new Stage(helper);
            command(s, "scultech host reaver ff8800");
            s.check(s.form().genome().equals(Optional.of(new Genome(Strain.REAVER, 1, 0xFF8800))) && s.vitals().ichor() == 2000, "" + s.form());
            FormState before = s.form();
            command(s, "scultech form rivet");
            s.check(s.form().equals(before) && s.count(Gantry.RIVET_SUIT.get()) == 0, "a suit while hosting");
            command(s, "scultech timeline rivet_dress 40");
            s.check(s.form().equals(before), "a suit scene while hosting");
            command(s, "scultech form stalker");
            s.check(s.wears(FormType.STALKER) && s.form().genome().get().strain() == Strain.STALKER, "" + s.form());
            command(s, "scultech host empty");
            s.check(s.form().worn().isEmpty() && s.form().host() == Host.EMPTY, "" + s.form());
            command(s, "scultech form rivet");
            s.check(s.wears(FormType.RIVET) && s.vitals().energy() == FULL, "" + s.form());
            before = s.form();
            command(s, "scultech form reaver");
            command(s, "scultech host stalker");
            command(s, "scultech timeline symbiote_first_bond 5");
            s.check(s.form().equals(before), "a symbiote while suited: " + s.form());
            command(s, "scultech form none");
            s.check(s.form().worn().isEmpty() && s.count(Gantry.RIVET_SUIT.get()) == 1, "" + s.form());
            command(s, "scultech timeline rivet_eject 10");
            s.pass(50);
            s.near(s.form().scene().get().frame(helper.getLevel().getGameTime(), 0F), 10, 0, "frozen");
            command(s, "scultech timeline rivet_eject play");
            s.pass(14);
            s.check(s.form().worn().isEmpty() && s.form().scene().isEmpty() && !s.form().stowed() && s.count(Gantry.RIVET_SUIT.get()) == 1, "the prop suit became real: " + s.form());
            s.player.getInventory().clearContent();
            for (SceneType type : SCENES) {
                command(s, "scultech host empty");
                command(s, "scultech timeline " + type.getSerializedName() + " 3");
                s.check(s.form().scene().map(Scene::type).equals(Optional.of(type)), "timeline " + type + ": " + s.form());
                s.pass(3);
                command(s, "scultech timeline " + type.getSerializedName() + " stop");
                s.check(s.form().scene().isEmpty() && s.form().worn().isEmpty() && s.count(Gantry.RIVET_SUIT.get()) == 0, "stopped " + type + ": " + s.form());
            }
            s.done();
        });

        tests.test("form_first_bond", 5, helper -> {
            Stage s = new Stage(helper);
            begin(s, SceneType.SYMBIOTE_FIRST_BOND);
            s.check(s.form().host() == Host.SYMBIOTE && s.vitals().ichor() == 1000, "it is not yours: " + s.form());
            float[] health = {20, 18, 16, 14, 12};
            int[] until = {11, 1, 5, 5, 5};
            for (int i = 0; i < until.length; i++) {
                s.pass(until[i]);
                s.near(s.player.getHealth(), health[i], 0.01, "health after hit " + i);
            }
            Forms.toggle(s.player);
            s.pass(53);
            s.check(s.form().ready() && s.wears(FormType.STALKER), "V must not matter: " + s.form());
            s.reset();
            s.player.setHealth(5F);
            begin(s, SceneType.SYMBIOTE_FIRST_BOND);
            s.pass(79);
            s.near(s.player.getHealth(), 4, 0.01, "never below 4");
            s.done();
        });
        tests.test("form_severance", 5, helper -> {
            Stage s = new Stage(helper);
            begin(s, SceneType.SEVERANCE);
            s.pass(79);
            Forms.toggle(s.player);
            s.check(s.form().host() == Host.SYMBIOTE && s.form().scene().isEmpty() && s.vitals().ichor() == 2000, "cancelled at no cost: " + s.form());
            Forms.sever(s.player, s.vessel.getBlockPos());
            s.pass(80);
            s.check(s.form().host() == Host.EMPTY && s.vessel.inside != null && s.vessel.inside.ichor() == 2000, "let go: " + s.form());
            Forms.toggle(s.player);
            s.pass(20);
            s.check(s.form().scene().isEmpty() && s.symbiotes() == 1, "" + s.form());
            Forms.host(s.player, FormType.REAVER, 0);
            s.check(!Forms.sever(s.player, s.vessel.getBlockPos()), "the vessel is full");
            s.vessel.inside = null;
            Forms.sever(s.player, s.vessel.getBlockPos());
            s.pass(40);
            s.vessel.inside = new SymbioteData(new Genome(Strain.STALKER, 1, 0), 0);
            s.pass(60);
            s.check(s.form().host() == Host.SYMBIOTE && s.form().scene().isEmpty(), "somebody was faster, so it stays: " + s.form());
            s.done();
        });

        for (boolean keep : new boolean[] {false, true}) {
            tests.test("form_death_" + (keep ? "keeping" : "dropping"), 5, helper -> {
                Stage s = new Stage(helper);
                var server = helper.getLevel().getServer();
                boolean before = helper.getLevel().getGameRules().get(GameRules.KEEP_INVENTORY);
                helper.getLevel().getGameRules().set(GameRules.KEEP_INVENTORY, keep, server);
                try {
                    for (SceneType type : SCENES) {
                        for (int tick = 0; tick <= type.length; tick += type.length / 4) {
                            String when = type + " at " + tick + ", died";
                            s.reset();
                            begin(s, type);
                            s.pass(tick);
                            boolean suited = type == SceneType.REFUSE_SYMBIOTE || tick == type.length && type.suit() != null && type.kind == SceneType.Kind.ON;
                            FormType worn = suited && keep ? type.suit() == null ? FormType.RIVET : type.suit() : null;
                            boolean hosting = s.form().host() == Host.SYMBIOTE;
                            s.player.hurtServer(helper.getLevel(), s.player.damageSources().genericKill(), Float.MAX_VALUE);
                            s.check(!s.player.isAlive(), when + ": not dead");
                            s.pass(3);
                            audit(s, type, when);
                            s.check(s.form().scene().isEmpty() && s.wears(worn), when + ": " + s.form());
                            if (keep) s.check(s.dropped().isEmpty(), when + ": dropped " + s.dropped());
                            else s.check(s.player.getInventory().isEmpty() && ModAttachments.wardrobe(s.player).suit().isEmpty(), when + ": kept something");

                            s.player.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                                    net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                            s.player = s.player.connection.player;
                            s.player.connection.markClientLoaded();
                            s.home();
                            s.pass(1);
                            audit(s, type, when + " and respawned");
                            s.check(s.wears(worn), when + " and respawned: " + s.form());
                            s.helper.assertValueEqual(s.vitals().ichor(), hosting ? 400 : 0, when + ", ichor");
                            s.near(s.player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), worn == FormType.RIVET ? 15 : 3, 0.01, when + ", safe fall");
                        }
                    }
                } finally {
                    helper.getLevel().getGameRules().set(GameRules.KEEP_INVENTORY, before, server);
                }
                s.done();
            });
        }
        tests.test("form_login_and_dimension", 5, helper -> {
            Stage s = new Stage(helper);
            for (boolean finished : new boolean[] {true, false}) {
                s.reset();
                begin(s, SceneType.RIVET_DRESS);
                s.pass(finished ? 120 : 60);
                // Saved in the middle, as by a crash: no logout event.
                var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess());
                s.player.saveWithoutId(tag);
                GameProfile profile = s.player.getGameProfile();
                Tests.remove(s.player);
                ServerPlayer again = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, s.player.clientInformation());
                again.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess(), tag.buildResult()));
                s.player = join(helper, again);
                s.pass(1);
                s.check(s.form().scene().isEmpty() && s.wears(finished ? FormType.RIVET : null), "after login: " + s.form());
                s.near(s.player.getAttributeValue(Attributes.ARMOR), 20, 0.01, "armour after login"); // diamond has 20 as well
                s.near(s.player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), finished ? 0.5 : 0, 0.01, "knockback resistance after login");
                audit(s, SceneType.RIVET_DRESS, "after login");

                s.reset();
                begin(s, SceneType.SYMBIOTE_MANIFEST);
                s.pass(finished ? 50 : 30);
                net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(s.player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER);
                s.pass(1);
                s.check(s.form().scene().isEmpty() && s.wears(finished ? FormType.REAVER : null), "after the portal: " + s.form());
                audit(s, SceneType.SYMBIOTE_MANIFEST, "after the portal");
            }
            s.done();
        });

        tests.test("form_pack_keeps_everything", 5, helper -> {
            Stage s = new Stage(helper);
            ItemStack suit = suit(150_000);
            suit.set(DataComponents.DYED_COLOR, new DyedItemColor(0x12AB9F));
            suit.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Rusty"));
            suit.set(DataComponents.MAX_DAMAGE, 100);
            suit.set(DataComponents.DAMAGE, 7);
            suit.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 3);
            s.dock.suit = suit.copy();
            Forms.toggle(s.player);
            s.check(s.form().paint() == 0xFF12AB9F, "colour from the first tick: " + s.form());
            s.pass(120);
            s.dock.arms = false;
            for (int round = 1; round <= 3; round++) {
                int energy = s.vitals().energy();
                Forms.toggle(s.player);
                s.pass(24);
                s.check(s.form().stowed() && s.form().paint() == 0xFF12AB9F && s.vitals().energy() == 0, "folded: " + s.form());
                int kept = Gantry.data(carried(s)).energy();
                s.check(kept <= energy && kept > energy - 200, "energy goes along: " + kept + " of " + energy);
                ItemStack same = suit.copy();
                same.set(ModComponents.SUIT, Gantry.data(suit).withEnergy(kept));
                s.check(ItemStack.matches(carried(s), same), "something is missing: " + carried(s).getComponents());
                s.pass(100);
                s.helper.assertValueEqual(Gantry.data(carried(s)).energy(), kept, "carrying costs nothing");
                s.near(s.player.getAttributeValue(Attributes.ARMOR), 0, 0.01, "a pack is no armour");
                s.check(s.player.canUseSlot(EquipmentSlot.CHEST), "armour may be worn with it");
                Forms.toggle(s.player);
                s.pass(24);
                s.check(s.form().ready() && s.wears(FormType.RIVET) && !s.form().stowed() && s.form().paint() == 0xFF12AB9F, "unfolded: " + s.form());
                s.helper.assertValueEqual(s.count(Gantry.RIVET_SUIT.get()), 1, "suits");
            }
            s.done();
        });
        tests.test("form_pack_armour_slots", 5, helper -> {
            Stage s = new Stage(helper);
            stow(s, suit(1000));
            s.dock.arms = false;
            s.diamonds();
            s.fillInventory();
            Forms.toggle(s.player);
            s.check(s.form().stowed() && s.form().scene().isEmpty() && s.armoured(), "asked first");
            Forms.toggle(s.player);
            s.check(s.form().scene().isPresent(), "second time");
            audit(s, SceneType.RIVET_UNFOLD, "dropped at the feet");
            s.helper.assertValueEqual(s.dropped().size(), 4, "pieces on the ground");
        
            s.reset();
            stow(s, suit(1000));
            s.dock.arms = false;
            s.diamonds();
            ItemStack cursed = new ItemStack(Items.DIAMOND_HELMET);
            cursed.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
            s.player.setItemSlot(EquipmentSlot.HEAD, cursed);
            Forms.toggle(s.player);
            s.check(s.form().stowed() && s.form().scene().isEmpty() && s.armoured(), "Curse of Binding");
            s.done();
        });
        tests.test("form_pack_ways_off", 5, helper -> {
            Stage s = new Stage(helper);
            stow(s, suit(1000));
            s.check(!Forms.bond(s.player, new Genome(Strain.STALKER, 1, 0), 1000, s.vessel.getBlockPos()) && !Forms.host(s.player, FormType.REAVER, 0), "no symbiote next to a pack");
            s.pass(20);
            s.check(s.form().stowed(), "still there: " + s.form());
            Forms.toggle(s.player);
            s.check(!s.form().stowed() && s.dock.suit.is(Gantry.RIVET_SUIT.get()) && carried(s).isEmpty(), "hung up on the empty pad: " + s.form());
        
            s.reset();
            stow(s, suit(1000));
            s.dock.suit = suit(7);
            Forms.dressAt(s.player, s.dock.getBlockPos(), s.dock);
            s.check(s.form().stowed() && Gantry.data(s.dock.suit).energy() == 7, "a second suit stays where it is");
            s.dock.suit = ItemStack.EMPTY;
            s.dock.arms = false;
            s.player.setShiftKeyDown(true);
            Forms.toggle(s.player);
            s.player.setShiftKeyDown(false);
            s.check(!s.form().stowed() && s.player.getInventory().countItem(Gantry.RIVET_SUIT.get()) == 1 && s.count(Gantry.RIVET_SUIT.get()) == 1, "as an item");
        
            s.reset();
            stow(s, suit(1000));
            command(s, "scultech form rivet");
            s.check(s.wears(FormType.RIVET) && s.vitals().energy() < 1000 && s.count(Gantry.RIVET_SUIT.get()) == 1, "the real one is put on: " + s.form());
            command(s, "scultech form none");
            s.check(!s.form().stowed() && s.player.getInventory().countItem(Gantry.RIVET_SUIT.get()) == 1, "none means none");
            s.done();
        });
        for (boolean keep : new boolean[] {false, true}) {
            tests.test("form_pack_travels_" + (keep ? "keeping" : "dropping"), 5, helper -> {
                Stage s = new Stage(helper);
                ItemStack painted = suit(1000);
                painted.set(DataComponents.DYED_COLOR, new DyedItemColor(0x336699));
                stow(s, painted);
                net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(s.player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER);
                s.pass(1);
                s.check(s.form().stowed() && s.count(Gantry.RIVET_SUIT.get()) == 1, "through a portal: " + s.form());
        
                var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess());
                s.player.saveWithoutId(tag);
                GameProfile profile = s.player.getGameProfile();
                Tests.remove(s.player);
                ServerPlayer again = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, s.player.clientInformation());
                again.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess(), tag.buildResult()));
                s.player = join(helper, again);
                s.pass(1);
                s.check(s.form().stowed() && s.form().paint() == 0xFF336699 && Gantry.paint(carried(s)) == 0xFF336699 && s.count(Gantry.RIVET_SUIT.get()) == 1, "after login: " + s.form());
        
                var server = helper.getLevel().getServer();
                boolean before = helper.getLevel().getGameRules().get(GameRules.KEEP_INVENTORY);
                helper.getLevel().getGameRules().set(GameRules.KEEP_INVENTORY, keep, server);
                try {
                    s.player.hurtServer(helper.getLevel(), s.player.damageSources().genericKill(), Float.MAX_VALUE);
                    s.pass(3);
                    s.helper.assertValueEqual(s.dropped().size(), keep ? 0 : 1, "on the ground");
                    s.check(s.form().stowed() == keep && s.count(Gantry.RIVET_SUIT.get()) == 1, "died: " + s.form());
                    s.player.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                            net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                    s.player = s.player.connection.player;
                    s.player.connection.markClientLoaded();
                    s.home();
                    s.pass(1);
                    s.check(s.form().stowed() == keep && s.count(Gantry.RIVET_SUIT.get()) == 1, "respawned: " + s.form());
                } finally {
                    helper.getLevel().getGameRules().set(GameRules.KEEP_INVENTORY, before, server);
                }
                s.done();
            });
        }
        
        tests.test("form_full_inventory_and_curse", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.host(s.player, FormType.REAVER, 0);
            s.diamonds();
            s.fillInventory();
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && s.armoured(), "asked first");
            s.pass(61);
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && s.armoured(), "too late, asked again");
            s.pass(59);
            Forms.toggle(s.player);
            s.check(s.form().scene().isPresent(), "second time");
            audit(s, SceneType.SYMBIOTE_MANIFEST, "dropped at the feet");
            s.helper.assertValueEqual(s.dropped().size(), 4, "pieces on the ground");

            s.reset();
            s.diamonds();
            s.fillInventory();
            s.player.getInventory().setItem(7, ItemStack.EMPTY);
            s.dock.suit = suit(5);
            Forms.toggle(s.player);
            s.helper.assertValueEqual(s.dock.armour.size(), 3, "pieces in the pad");
            audit(s, SceneType.RIVET_DRESS, "armour in the pad");
            s.pass(120);
            Forms.toggle(s.player);
            s.pass(60);
            s.check(s.armoured() && !s.dock.suit.isEmpty(), "everything back in its place");

            s.reset();
            s.dock.suit = suit(5);
            ItemStack cursed = new ItemStack(Items.DIAMOND_HELMET);
            cursed.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
            s.diamonds();
            s.player.setItemSlot(EquipmentSlot.HEAD, cursed);
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && s.armoured() && !s.dock.suit.isEmpty(), "Curse of Binding, suit");
            s.check(!Forms.bond(s.player, new Genome(Strain.REAVER, 1, 0), 1000, s.vessel.getBlockPos()) && s.form().host() == Host.EMPTY, "Curse of Binding, bond");
            Forms.host(s.player, FormType.REAVER, 0);
            s.dock.suit = ItemStack.EMPTY;
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && s.armoured(), "Curse of Binding, manifest");
            s.done();
        });
        tests.test("form_armour_slots_locked", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.wear(s.player, FormType.RIVET);
            s.pass(1);
            s.check(!s.player.canUseSlot(EquipmentSlot.CHEST) && s.player.canUseSlot(EquipmentSlot.OFFHAND), "canUseSlot");
            command(s, "item replace entity @s armor.head with minecraft:diamond_helmet");
            command(s, "item replace entity @s armor.chest with minecraft:diamond_chestplate");
            s.player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            s.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            int before = s.count(Items.DIAMOND_CHESTPLATE); // the command respects the lock, or not: never both
            s.pass(1);
            s.near(s.player.getAttributeValue(Attributes.ARMOR), 20, 0.01, "armour is not doubled");
            for (EquipmentSlot slot : EquipmentSlot.VALUES) s.check(s.player.getItemBySlot(slot).isEmpty() || slot == EquipmentSlot.MAINHAND, slot + " is not empty");
            for (Item piece : List.of(Items.DIAMOND_HELMET, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)) s.helper.assertValueEqual(s.count(piece), 1, "" + piece);
            s.helper.assertValueEqual(s.count(Items.DIAMOND_CHESTPLATE), before, "chestplate");

            s.player.getInventory().clearContent();
            ItemStack boots = new ItemStack(Items.IRON_BOOTS);
            BlockPos west = s.player.blockPosition().west();
            var facing = Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, net.minecraft.core.Direction.EAST);
            net.minecraft.core.dispenser.EquipDispenseBehavior.INSTANCE.execute(new net.minecraft.core.dispenser.BlockSource(helper.getLevel(), west, facing,
                    new net.minecraft.world.level.block.entity.DispenserBlockEntity(west, facing)), boots);
            s.check(boots.getCount() == 1 && s.player.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "a dispenser got through the lock");
            s.done();
        });

        tests.test("form_damage_table", 5, helper -> {
            Stage s = new Stage(helper);
            s.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            s.diamonds();
            s.pass(1);
            table(s, "diamond", 3.0, 8.0, 24.0);
            s.armour(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
            s.pass(1);
            table(s, "netherite", 2.8, 7.2, 20.8);
            var protection = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
            for (EquipmentSlot slot : EquipmentSlot.VALUES) if (!s.player.getItemBySlot(slot).isEmpty()) s.player.getItemBySlot(slot).enchant(protection, 4);
            table(s, "netherite, Protection IV", 1.0, 2.6, 7.5);
            s.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            s.pass(1);
            // The design says 18.7. Vanilla alone gives 18.647: (12 - 40 / 4.25) armour, then 48% off.
            table(s, "netherite, Protection IV, elytra", 3.2, 7.4, 18.65);
            Forms.wear(s.player, FormType.REAVER);
            s.pass(1);
            table(s, "reaver I", 3.0, 7.6, 22.1);
            Forms.wear(s.player, FormType.STALKER);
            s.pass(1);
            table(s, "stalker I", 4.27, 10.67, 28.16);
            Forms.host(s.player, null, 0);
            Forms.wear(s.player, FormType.RIVET);
            s.pass(1);
            table(s, "rivet", 2.1, 5.6, 16.8);
            s.helper.assertValueEqual(s.vitals().energy(), FULL - 70 * 200, "200 FE per point of incoming damage");
            ModAttachments.setVitals(s.player, s.vitals().withEnergy(0));
            s.pass(1);
            table(s, "rivet without power", 7.3, 17.3, 36.8);
            s.done();
        });
        tests.test("form_protection_grows", 5, helper -> {
            Stage s = new Stage(helper);
            begin(s, SceneType.RIVET_DRESS);
            double[][] steps = {{35, 0}, {1, 0.1}, {4, 0.2}, {6, 0.3}, {12, 0.65}, {24, 0.75}, {4, 0.85}, {22, 1}};
            for (double[] step : steps) {
                s.pass((int) step[0]);
                s.near(s.player.getAttributeValue(Attributes.ARMOR), 20 * step[1], 0.01, "armour at " + s.form());
                s.near(s.player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), 3 + 12 * step[1], 0.01, "safe fall at " + s.form());
                s.near(s.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1 * (1 - 0.1 * step[1]), 0.0001, "speed at " + s.form());
            }
            s.reset();
            begin(s, SceneType.SYMBIOTE_MANIFEST);
            s.pass(1);
            s.near(s.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.06, 0.0001, "40% slower during the scene");
            s.pass(49);
            s.near(s.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.11, 0.0001, "10% faster after it");
            ModAttachments.setVitals(s.player, Vitals.EMPTY);
            Forms.host(s.player, null, 0);
            Forms.wear(s.player, FormType.RIVET);
            ModAttachments.setVitals(s.player, Vitals.EMPTY);
            s.pass(1);
            s.near(s.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.06, 0.0001, "dead weight");
            s.check(!Forms.ready(s.player), "abilities without power");
            s.done();
        });
        tests.test("form_boosts", 5, helper -> {
            Stage s = new Stage(helper);
            double[] bare = body(s);
            for (FormType type : FormType.values()) {
                if (type.implanted()) continue;
                Forms.host(s.player, null, 0);
                Forms.wear(s.player, type);
                for (int again = 0; again < 3; again++) { // never twice
                    s.pass(1);
                    same(s, body(s), worn(type), "worn " + type);
                }
                if (type.isTech()) {
                    ModAttachments.setVitals(s.player, s.vitals().withEnergy(0));
                    s.pass(1);
                    same(s, body(s), type == FormType.RIVET ? new double[] {1, 3.6, 0.06, 0.42F, 0.6, 1, 0.8, 0.5, 15} : new double[] {1, 4, 0.06, 0.42F, 0.6, 1, 1, 0.4, 3}, "no energy: only drawbacks");
                } else {
                    ModAttachments.setVitals(s.player, s.vitals().withIchor(199));
                    s.pass(1);
                    same(s, body(s), new double[] {1, 4, Math.min(0.1, worn(type)[2]), 0.42F, 0.6, 1, 1, worn(type)[7], worn(type)[8]}, "hungry " + type);
                }
                Forms.wear(s.player, null);
                s.pass(1);
                same(s, body(s), bare, "after " + type);
            }
            s.done();
        });
        tests.test("form_boosts_follow_config", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.wear(s.player, FormType.STALKER);
            var jump = ModConfig.SYNCED.stats.get(FormType.STALKER).get(FormStat.JUMP);
            try {
                jump.set(0.0);
                s.pass(1);
                s.near(s.player.getAttributeValue(Attributes.JUMP_STRENGTH), 0.42F, 1e-6, "no extra jump");
                s.check(FormStat.lines(FormType.STALKER).size() == 7, "a stat that does nothing is not shown: " + FormStat.lines(FormType.STALKER));
            } finally {
                jump.set(jump.getDefault());
            }
            s.pass(1);
            same(s, body(s), worn(FormType.STALKER), "back to the default");
            s.done();
        });
        for (FormType type : FormType.values()) {
            if (type.implanted()) continue; // not worn yet, see SiltTests
            tests.test("form_boosts_travel_" + type.getSerializedName(), 5, helper -> {
                Stage s = new Stage(helper);
                double[] bare = body(s);
                Forms.wear(s.player, type);
                s.pass(1);
                net.neoforged.neoforge.event.EventHooks.firePlayerChangedDimensionEvent(s.player, net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER);
                s.pass(2);
                same(s, body(s), worn(type), "through a portal");

                var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess());
                s.player.saveWithoutId(tag);
                GameProfile profile = s.player.getGameProfile();
                Tests.remove(s.player);
                ServerPlayer again = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, s.player.clientInformation());
                again.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, s.player.registryAccess(), tag.buildResult()));
                s.player = join(helper, again);
                s.pass(2);
                same(s, body(s), worn(type), "after login");

                s.player.hurtServer(helper.getLevel(), s.player.damageSources().genericKill(), Float.MAX_VALUE);
                s.pass(3);
                s.player.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                        net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                s.player = s.player.connection.player;
                s.player.connection.markClientLoaded();
                s.home();
                s.pass(1);
                same(s, body(s), s.form().worn().isPresent() ? worn(type) : bare, "after death");
                s.done();
            });
        }
        tests.test("form_weaknesses", 5, helper -> {
            Stage s = new Stage(helper);
            s.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            var sources = s.player.damageSources();
            var warden = helper.spawnWithNoFreeWill(EntityTypes.WARDEN, new BlockPos(1, 0, 1));
            Forms.wear(s.player, FormType.REAVER);
            s.pass(1);
            s.near(hit(s, sources.sonicBoom(warden), 10), 15, 0.01, "sonic boom on a symbiote");
            s.near(hit(s, sources.onFire(), 4), 4 * 1.5 * 0.75, 0.01, "burning on a symbiote");
            s.near(hit(s, sources.starve(), 4), 4, 0.01, "hunger is not reduced");
            s.near(hit(s, sources.magic(), 4), 3, 0.01, "magic is");
            Forms.host(s.player, null, 0);
            Forms.wear(s.player, FormType.RIVET);
            s.pass(1);
            s.near(hit(s, sources.sonicBoom(warden), 10), 10, 0.01, "sonic boom on a suit");
            s.helper.assertValueEqual(s.vitals().energy(), FULL, "a sonic boom costs no energy");
            s.helper.assertValueEqual(s.vitals().lockedUntil(), helper.getLevel().getGameTime() + 40, "power cut");
            s.near(hit(s, sources.lightningBolt(), 5), 5 * 0.24 * 0.7, 0.05, "lightning on a suit");
            s.helper.assertValueEqual(s.vitals().energy(), FULL * 3 / 4 - 1000, "lightning takes a quarter");
            warden.discard();
            s.done();
        });
        tests.test("form_upkeep_tech", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.wear(s.player, FormType.RIVET);
            s.pass(200);
            s.helper.assertValueEqual(s.vitals().energy(), FULL - 1000, "5 FE per tick");
            for (int shot = 1; shot <= 16; shot++) {
                s.check(Forms.ready(s.player), "locked before shot " + shot);
                Forms.heat(s.player, 12F);
                if (shot < 16) s.pass(12);
            }
            s.check(!Forms.ready(s.player) && s.vitals().lockedUntil() == helper.getLevel().getGameTime() + 60, "the 16th shot opens the vents");
            s.pass(60);
            s.near(s.vitals().heat(), 70, 0.01, "cooling");
            s.check(!Forms.spend(s.player, FULL + 1) && Forms.spend(s.player, 1000), "spend");
            int energy = s.vitals().energy();
            s.player.setGameMode(GameType.CREATIVE);
            s.pass(50);
            s.check(Forms.spend(s.player, 5000) && s.vitals().energy() == energy, "creative costs nothing");
            s.player.setGameMode(GameType.SPECTATOR);
            s.pass(50);
            s.check(s.vitals().energy() == energy && s.wears(FormType.RIVET) && !Forms.ready(s.player), "paused as a spectator");
            s.player.setGameMode(GameType.SURVIVAL);
            begin(s, SceneType.RIVET_EJECT);
            s.pass(5);
            s.player.setGameMode(GameType.SPECTATOR);
            s.check(s.form().worn().isEmpty() && s.form().scene().isEmpty() && s.form().stowed(), "spectator in the middle of a scene: " + s.form());
            s.helper.assertValueEqual(s.count(Gantry.RIVET_SUIT.get()), 1, "suits");
            s.player.setGameMode(GameType.SURVIVAL);
            s.done();
        });
        tests.test("form_upkeep_symbiote", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.wear(s.player, FormType.REAVER);
            s.pass(200);
            s.helper.assertValueEqual(s.vitals().ichor(), 1980, "2 mB per second");
            s.player.igniteForTicks(100);
            s.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 200));
            s.pass(10);
            s.helper.assertValueEqual(s.vitals().ichor(), 1959, "fire burns 2 mB per tick");
            s.player.clearFire();
            hit(s, s.player.damageSources().magic(), 8);
            s.player.setHealth(10F);
            s.pass(59);
            s.near(s.player.getHealth(), 10, 0.01, "no healing for 60 ticks");
            int ichor = s.vitals().ichor();
            s.pass(60);
            s.near(s.player.getHealth(), 13, 0.01, "then 1 per 20 ticks");
            s.helper.assertValueEqual(s.vitals().ichor(), ichor - 3 * 40 - 6, "40 mB per health point");
            ModAttachments.setVitals(s.player, s.vitals().withIchor(199));
            s.pass(9);
            s.check(!Forms.ready(s.player) && s.form().vigor() == 1, "below a tenth: " + s.form());

            ModAttachments.setVitals(s.player, s.vitals().withIchor(0));
            s.player.setHealth(6.5F);
            s.pass(40);
            s.near(s.player.getHealth(), 5.5, 0.01, "it bites");
            s.pass(80);
            s.near(s.player.getHealth(), 4, 0.01, "but not below 4");
            s.pass(40 + 24);
            s.check(s.form().worn().isEmpty() && s.form().host() == Host.SYMBIOTE && s.form().vigor() == 0, "it lets go and hides: " + s.form());
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty(), "too weak to let it out");
            s.pass(100);
            s.near(s.player.getHealth(), 4, 0.01, "hidden it does nothing");
            s.done();
        });
        tests.test("form_ichor_is_free", 5, helper -> {
            Stage s = new Stage(helper);
            var cost = ModConfig.SYNCED.wornIchorCost;
            s.check(cost.getDefault() == 0, "by default only growing costs ichor");
            try {
                cost.set(0.0);
                Forms.wear(s.player, FormType.REAVER);
                ModAttachments.setVitals(s.player, s.vitals().withIchor(0));
                s.player.igniteForTicks(100);
                s.pass(200);
                s.check(s.wears(FormType.REAVER) && s.vitals().ichor() == 2000 && s.form().vigor() > 1, "never hungry: " + s.vitals() + s.form());
                s.check(Forms.spend(s.player, 40) && s.vitals().ichor() == 2000, "abilities are free");
            } finally {
                cost.set(1.0);
            }
            s.done();
        });
        tests.test("form_command_none_removes_everything", 5, helper -> {
            Stage s = new Stage(helper);
            double health = s.player.getMaxHealth(), step = s.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
            for (String wayOut : new String[] {"scultech form none", "scultech host empty"}) {
                for (String wayIn : new String[] {"scultech form reaver", "scultech host stalker 123456"}) {
                    s.diamonds();
                    command(s, wayIn);
                    s.check(s.form().host() == Host.SYMBIOTE, wayIn + ": " + s.form());
                    ModAttachments.setVitals(s.player, s.vitals().withCooldown("lash", helper.getLevel().getGameTime(), 1000));
                    command(s, wayOut);
                    s.check(s.form().host() == Host.EMPTY && s.form().genome().isEmpty() && s.form().worn().isEmpty() && s.form().scene().isEmpty(), wayOut + ": " + s.form());
                    s.check(s.vitals().ichor() == 0 && s.vitals().cooldowns().isEmpty(), wayOut + ", vitals: " + s.vitals());
                    s.check(s.player.getMaxHealth() == health && s.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT) == step, wayOut + ", attributes");
                    s.check(s.count(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE) + (s.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty() ? 0 : 1) >= 1, "armour is back");
                    command(s, "scultech form rivet");
                    s.check(s.wears(FormType.RIVET), "then a suit fits again: " + s.form());
                    command(s, "scultech form none");
                    s.reset();
                }
            }
            s.done();
        });
        tests.test("form_experience", 5, helper -> {
            Stage s = new Stage(helper);
            Forms.wear(s.player, FormType.REAVER);
            ModAttachments.setVitals(s.player, s.vitals().withIchor(500));
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.SCULK_CATALYST);
            kill(s);
            s.helper.assertValueEqual(s.vitals().ichor(), 600, "a zombie is 100 mB");
            s.helper.assertValueEqual(orbs(s), 0, "experience on the ground");
            s.check(!helper.getBlockState(new BlockPos(1, 0, 1)).getValue(net.minecraft.world.level.block.SculkCatalystBlock.PULSE), "the catalyst had it too");
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
            ModAttachments.setVitals(s.player, s.vitals().withIchor(1950));
            kill(s);
            s.helper.assertValueEqual(s.vitals().ichor(), 2000, "full");
            s.helper.assertValueEqual(orbs(s), 2, "only the rest drops");
            kill(s);
            s.helper.assertValueEqual(orbs(s), 7, "a full symbiote leaves everything");
            ModAttachments.setVitals(s.player, s.vitals().withIchor(500));
            Forms.wear(s.player, null);
            kill(s);
            s.helper.assertValueEqual(s.vitals().ichor(), 500, "hidden it drinks nothing");
            s.helper.assertValueEqual(orbs(s), 12, "orbs while hidden");
            for (ExperienceOrb orb : helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(helper.absolutePos(PAD)).inflate(7))) orb.discard();
            s.done();
        });

        tests.test("form_settings", 5, helper -> {
            Stage s = new Stage(helper);
            var speed = ModConfig.SYNCED.sceneSpeed;
            var energy = ModConfig.SYNCED.energyCost;
            var lose = ModConfig.SYNCED.loseSymbioteOnDeath;
            try {
                speed.set(2.0);
                begin(s, SceneType.SYMBIOTE_FIRST_BOND);
                s.pass(39);
                s.near(s.player.getHealth(), 12, 0.01, "no hit is skipped at double speed");
                s.check(s.form().scene().isPresent(), "too short");
                s.pass(1);
                s.check(s.form().ready(), "80 ticks in 40: " + s.form());
                lose.set(true);
                s.player.hurtServer(helper.getLevel(), s.player.damageSources().genericKill(), Float.MAX_VALUE);
                s.check(s.form().host() == Host.EMPTY && s.form().genome().isEmpty() && s.vitals().ichor() == 0, "it dies with its host: " + s.form());
                s.player.setHealth(20F);
                s.reset();
                energy.set(0.5);
                Forms.wear(s.player, FormType.RIVET);
                s.pass(20);
                Forms.spend(s.player, 1000);
                s.helper.assertValueEqual(s.vitals().energy(), FULL - 50 - 500, "energy at half price");
            } finally {
                speed.set(1.0);
                energy.set(1.0);
                lose.set(false);
            }
            s.done();
        });

        // The same rules with the machines the game really has.
        tests.test("form_real_pad", 10, helper -> {
            helper.setBlock(PAD, Gantry.PAD.get());
            BlockPos at = helper.absolutePos(PAD);
            BlockPos[] arms = {GantryPadBlock.armPos(at, helper.getBlockState(PAD), true), GantryPadBlock.armPos(at, helper.getBlockState(PAD), false)};
            var pad = helper.getBlockEntity(PAD, GantryPadBlockEntity.class);
            Stage s = new Stage(helper, pad);
            Item suit = Gantry.RIVET_SUIT.get();
            s.home();
            s.diamonds();
            pad.dock(suit(100_000));
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && !pad.suit().isEmpty(), "without arms");
            for (BlockPos arm : arms) {
                for (int part = 0; part < 3; part++) {
                    helper.getLevel().setBlock(arm.above(part), Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.PART, part), 2 | 16);
                }
            }
            Forms.toggle(s.player);
            s.check(s.form().scene().isEmpty() && !pad.suit().isEmpty(), "without power");
            pad.energy.set(50_000);
            Forms.toggle(s.player);
            s.check(s.form().scene().isPresent() && pad.suit().isEmpty(), "dressing: " + s.form());
            s.helper.assertValueEqual(pad.energy.getAmountAsInt(), 40_000, "the price");
            s.pass(120);
            s.check(s.wears(FormType.RIVET) && s.form().ready(), "dressed: " + s.form());
            s.helper.assertValueEqual(s.vitals().energy(), 100_000 - 600, "energy moved to the player");
            Forms.toggle(s.player);
            s.pass(60);
            s.check(s.form().worn().isEmpty() && Gantry.data(pad.suit()).energy() == 100_000 - 850 && s.armoured(), "hung up again: " + s.form());

            Forms.toggle(s.player);
            s.pass(60);
            helper.getLevel().destroyBlock(arms[1], false);
            s.pass(1);
            // The pad notices the arm in its own tick, or the scene does: either way before the next one is over.
            helper.runAfterDelay(2, () -> {
                s.pass(1);
                s.check(s.form().scene().isEmpty() && s.form().worn().isEmpty() && s.form().stowed() && s.count(suit) == 1, "an arm broke: " + s.form());
                s.check(s.armoured() && pad.suit().isEmpty(), "armour after the arm broke");
                for (int part = 0; part < 3; part++) {
                    helper.getLevel().setBlock(arms[1].above(part), Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.PART, part), 2 | 16);
                }
                Forms.wear(s.player, null);
                for (int i = 0; i < 36; i++) if (s.player.getInventory().getItem(i).is(suit)) s.player.getInventory().setItem(i, ItemStack.EMPTY);
                pad.dock(suit(100_000));
                s.home();
                Forms.toggle(s.player);
                s.pass(90);
                helper.getLevel().destroyBlock(at, false);
                s.pass(1);
                s.check(s.form().scene().isEmpty() && s.form().stowed() && s.count(suit) == 1 && s.dropped().isEmpty(), "the pad broke: " + s.form() + s.dropped());
                s.done();
            });
        });
        tests.test("form_real_cradle", 10, helper -> {
            Stage s = new Stage(helper);
            helper.setBlock(CRADLE, Cradle.INCUBATION_CRADLE.get());
            var cradle = helper.getBlockEntity(CRADLE, dev.scultech.cradle.CradleBlockEntity.class);
            cradle.fill(3_000);
            command(s, "scultech host stalker 123456");
            s.check(Forms.sever(s.player, cradle.getBlockPos()), "sever");
            s.pass(100);
            s.check(s.form().host() == Host.EMPTY && cradle.symbiote() != null && cradle.symbiote().ichor() == 2000 && cradle.ichor() == 3000, "" + s.form());
            s.check(cradle.bond(s.player, Strain.STALKER) && cradle.empty(), "bond");
            s.pass(80);
            s.check(s.wears(FormType.STALKER) && s.form().ready() && s.form().genome().get().colour() == 0x123456, "" + s.form());
            s.check(!Forms.sever(s.player, cradle.getBlockPos()), "worn");
            s.done();
        });
        tests.test("form_real_cradle_shares_experience", 10, helper -> {
            Stage s = new Stage(helper);
            helper.setBlock(CRADLE, Cradle.INCUBATION_CRADLE.get());
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.SCULK_CATALYST);
            var cradle = helper.getBlockEntity(CRADLE, dev.scultech.cradle.CradleBlockEntity.class);
            kill(s);
            s.helper.assertValueEqual(cradle.ichor(), 200, "the cradle drinks a zombie");
            Forms.wear(s.player, FormType.REAVER);
            ModAttachments.setVitals(s.player, s.vitals().withIchor(1960));
            kill(s);
            s.check(s.vitals().ichor() == 2000 && cradle.ichor() == 300, "half for the symbiote, half for the cradle: " + s.vitals().ichor() + ", " + cradle.ichor());
            s.helper.assertValueEqual(orbs(s), 0, "nothing is left");
            s.check(!helper.getBlockState(new BlockPos(1, 0, 1)).getValue(net.minecraft.world.level.block.SculkCatalystBlock.PULSE), "the catalyst had it too");
            s.done();
        });
    }

    private static ServerPlayer join(GameTestHelper helper, ServerPlayer player) {
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false));
        player.connection.markClientLoaded();
        return player;
    }

    private static void table(Stage s, String what, double... expected) {
        for (int i = 0; i < 3; i++) {
            float damage = 10 << i;
            s.near(hit(s, s.player.damageSources().cactus(), damage), expected[i], 0.05 + 1e-4, what + ", " + damage + " damage");
        }
    }

    /** The health one hit costs. */
    private static double hit(Stage s, net.minecraft.world.damagesource.DamageSource source, float damage) {
        s.player.setHealth(s.player.getMaxHealth());
        s.player.damageCooldownTime = 0;
        s.player.hurtServer(s.helper.getLevel(), source, damage);
        return s.player.getMaxHealth() - s.player.getHealth();
    }

    private static void kill(Stage s) {
        Zombie zombie = s.helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 0, 2));
        zombie.setBaby(false);
        for (EquipmentSlot slot : EquipmentSlot.VALUES) zombie.setItemSlot(slot, ItemStack.EMPTY); // worn things are worth more
        zombie.hurtServer(s.helper.getLevel(), s.player.damageSources().playerAttack(s.player), 1000F);
        s.check(zombie.isDeadOrDying(), "the zombie lives");
    }

    private static int orbs(Stage s) {
        int sum = 0;
        for (ExperienceOrb orb : s.helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(s.helper.absolutePos(PAD)).inflate(7))) {
            var tag = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, orb.registryAccess());
            orb.saveWithoutId(tag);
            sum += orb.getValue() * Math.max(1, tag.buildResult().getIntOr("Count", 1));
        }
        return sum;
    }

    private static void command(Stage s, String command) {
        s.player.level().getServer().getCommands().performPrefixedCommand(s.player.createCommandSourceStack()
                .withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput(), command);
    }

    private FormTests() {}
}
