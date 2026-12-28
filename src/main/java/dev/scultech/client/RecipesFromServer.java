package dev.scultech.client;

import dev.scultech.SculTech;
import dev.scultech.form.FormStat;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.DrillingRecipe;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.MachineRecipe;
import dev.scultech.machine.Machines;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/** The machine recipes the server sent. A client knows none by itself. Apart from the JEI plugin, whose class must not load without JEI. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class RecipesFromServer {
    private static RecipeMap recipes = RecipeMap.EMPTY;

    private RecipesFromServer() {}

    public static RecipeMap get() {
        return recipes;
    }

    /** The most common first. */
    public static List<RecipeHolder<DrillingRecipe>> ores() {
        return recipes.byType(Machines.DRILLING.get()).stream()
                .sorted(Comparator.<RecipeHolder<DrillingRecipe>>comparingInt(ore -> -ore.value().weight()).thenComparing(ore -> ore.id().identifier())).toList();
    }

    /** What one takes, or how likely an ore is, with the numbers of the config. */
    public static Component price(MachineRecipe recipe) {
        return switch (recipe) {
            case FocusingRecipe focusing -> Component.translatable("jei.scultech.pressing.cost", FormStat.plain((double) focusing.ticks() * focusing.cost()), FormStat.plain(focusing.ticks() / 20.0));
            case CrystalRecipe crystal -> Component.translatable("gui.scultech.geode.cost", FormStat.plain(crystal.ichor()), FormStat.plain(crystal.ticks() / 20.0));
            case DrillingRecipe ore -> Component.literal(FormStat.plain(100.0 * ore.weight() / ores().stream().mapToLong(any -> any.value().weight()).sum()) + "%");
            default -> Component.empty();
        };
    }

    /** First of all: JEI starts from the same event. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void received(RecipesReceivedEvent event) {
        recipes = event.getRecipeMap();
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        recipes = RecipeMap.EMPTY;
    }
}
