package dev.scultech.gametest;

import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.NodeMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What the clients show of the logistics. How the screen behaves is tested in the real game: "bash photo.sh clientAttack". */
final class ClientAttackTests {
    static void add(Tests tests) {
        tests.test("client_attack_texts", 20, ClientAttackTests::texts);
    }

    /** Keys that are put together from an enum: nothing notices when a new value has no text. */
    private static void texts(GameTestHelper helper) {
        List<String> keys = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            keys.add("kind." + kind.getSerializedName());
            keys.add("kind." + kind.getSerializedName() + ".hint");
            String refused = NodeMenu.refuses(kind, new ItemStack(Items.STICK), helper.getLevel().registryAccess());
            if (refused != null) keys.add("refused." + refused);
        }
        for (Mode mode : Mode.values()) {
            keys.add("mode." + mode.getSerializedName());
            if (mode != Mode.OFF) keys.add("mode." + mode.getSerializedName() + ".hint");
        }
        List<String> missing = keys.stream().map(key -> "gui.scultech.node." + key).filter(key -> !Language.getInstance().has(key)).toList();
        helper.assertTrue(missing.isEmpty(), "no text for " + missing);
        helper.succeed();
    }

    private ClientAttackTests() {}
}
