package dev.scultech.guide;

import dev.scultech.SculTech;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PressingRecipe;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.silt.Silt;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Clients no longer know recipes. The few of this mod are sent on login and after /reload, so the book shows what the server really has. */
@EventBusSubscriber(modid = SculTech.MODID)
public record GuideRecipes(List<Shown> recipes) implements CustomPacketPayload {
    /** in: row by row. station: what it is made in. */
    public record Shown(int columns, List<SlotDisplay> in, SlotDisplay out, SlotDisplay station) {
        static final StreamCodec<RegistryFriendlyByteBuf, Shown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Shown::columns, SlotDisplay.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::in,
                SlotDisplay.STREAM_CODEC, Shown::out, SlotDisplay.STREAM_CODEC, Shown::station, Shown::new);
    }

    public static final Type<GuideRecipes> TYPE = new Type<>(SculTech.id("guide_recipes"));
    static final StreamCodec<RegistryFriendlyByteBuf, GuideRecipes> CODEC = Shown.CODEC.apply(ByteBufCodecs.list()).map(GuideRecipes::new, GuideRecipes::recipes);

    /** Client only: the latest from the server. */
    public static volatile List<Shown> known = List.of();

    @Override
    public Type<GuideRecipes> type() {
        return TYPE;
    }

    public static List<Shown> of(Stream<RecipeHolder<?>> all) {
        return all.filter(recipe -> recipe.id().identifier().getNamespace().equals(SculTech.MODID))
                .sorted(Comparator.comparing(recipe -> recipe.id().identifier())).flatMap(recipe -> shown(recipe.value())).toList();
    }

    private static Stream<Shown> shown(Recipe<?> recipe) {
        if (recipe instanceof PressingRecipe press) {
            return Stream.of(new Shown(1, List.of(press.ingredient().display()), new SlotDisplay.ItemStackSlotDisplay(press.result()),
                    new SlotDisplay.ItemSlotDisplay(Machines.DIE_PRESS_ITEM)));
        }
        if (recipe instanceof FocusingRecipe focusing) {
            return Stream.of(new Shown(focusing.ingredients().size(), focusing.ingredients().stream().map(GuideRecipes::sized).toList(), new SlotDisplay.ItemStackSlotDisplay(focusing.result()),
                    new SlotDisplay.ItemSlotDisplay(Machines.LASER_FOCUSER_ITEM)));
        }
        // Crystals and drilled ores are made of no item: the pages of their machines list them.
        return recipe.display().stream().flatMap(display -> switch (display) {
            case ShapedCraftingRecipeDisplay shaped -> Stream.of(new Shown(shaped.width(), shaped.ingredients(), shaped.result(), shaped.craftingStation()));
            case ShapelessCraftingRecipeDisplay loose -> Stream.of(new Shown(Math.min(3, loose.ingredients().size()), loose.ingredients(), loose.result(), loose.craftingStation()));
            case FurnaceRecipeDisplay oven -> Stream.of(new Shown(1, List.of(oven.ingredient()), oven.result(), oven.craftingStation()));
            default -> Stream.empty();
        });
    }

    /** No recipe of the game: what the nanobot fabricator turns into an implant. */
    static Shown implant() {
        List<SlotDisplay> parts = Stream.of(FabricatorBlockEntity.Part.values()).<SlotDisplay>map(part -> new SlotDisplay.ItemStackSlotDisplay(new ItemStackTemplate(part.item(), part.count))).toList();
        return new Shown(2, parts, new SlotDisplay.ItemSlotDisplay(Silt.IMPLANT), new SlotDisplay.ItemSlotDisplay(Silt.FABRICATOR_ITEM));
    }

    /** And what the fusion chamber makes. */
    static Shown fusion() {
        List<SlotDisplay> parts = Stream.of(HeartBlockEntity.Ingredient.values()).<SlotDisplay>map(each -> new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(each.example()))).toList();
        return new Shown(3, parts, new SlotDisplay.ItemSlotDisplay(Silt.SCULTECH), new SlotDisplay.ItemSlotDisplay(Chamber.HEART_ITEM));
    }

    /** With its count, which an ingredient alone does not show. */
    public static SlotDisplay sized(SizedIngredient needed) {
        return new SlotDisplay.Composite(needed.ingredient().items().<SlotDisplay>map(item -> new SlotDisplay.ItemStackSlotDisplay(new ItemStackTemplate(item, needed.count()))).toList());
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> known = payload.recipes);
    }

    @SubscribeEvent
    static void send(OnDatapackSyncEvent event) {
        GuideRecipes payload = new GuideRecipes(Stream.concat(of(event.getPlayerList().getServer().getRecipeManager().getRecipes().stream()).stream(), Stream.of(implant(), fusion())).toList());
        event.getRelevantPlayers().filter(player -> player.connection.hasChannel(TYPE)) // the players of the game tests have none
                .forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }
}
