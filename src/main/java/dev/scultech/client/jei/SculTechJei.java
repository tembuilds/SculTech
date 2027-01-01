package dev.scultech.client.jei;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.RecipesFromServer;
import dev.scultech.client.guide.GuideClient;
import dev.scultech.cradle.Cradle;
import dev.scultech.form.FormStat;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SymbioteData;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.SuitSection;
import dev.scultech.gantry.SuitSection.Supply;
import dev.scultech.guide.GuideRecipes;
import dev.scultech.logistics.Ichor;
import dev.scultech.machine.CrystalRecipe;
import dev.scultech.machine.DrillingRecipe;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.MachineRecipe;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PressingRecipe;
import dev.scultech.registry.ModComponents;
import dev.scultech.research.Law;
import dev.scultech.research.Researcher;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.silt.Silt;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiGuiRuntime;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Everything that is not made at a crafting table. Found by JEI through the annotation, so without JEI this class is never loaded. */
@JeiPlugin
public final class SculTechJei implements IModPlugin {
    private static final IRecipeHolderType<PressingRecipe> PRESSING = IRecipeHolderType.create(SculTech.id("pressing"));
    private static final IRecipeHolderType<FocusingRecipe> FOCUSING = IRecipeHolderType.create(SculTech.id("focusing"));
    private static final IRecipeHolderType<CrystalRecipe> CRYSTAL_GROWING = IRecipeHolderType.create(SculTech.id("crystal_growing"));
    private static final IRecipeHolderType<DrillingRecipe> DRILLING = IRecipeHolderType.create(SculTech.id("drilling"));
    private static final IRecipeType<SuitSection> WELDING = IRecipeType.create(SculTech.id("welding"), SuitSection.class);
    private static final IRecipeType<Strain> GROWING = IRecipeType.create(SculTech.id("growing"), Strain.class);
    private static final IRecipeType<Strain> RESEARCH = IRecipeType.create(SculTech.id("research"), Strain.class);
    private static final IRecipeType<Integer> IMPLANTING = IRecipeType.create(SculTech.id("implanting"), Integer.class);
    private static final IRecipeType<Integer> FUSING = IRecipeType.create(SculTech.id("fusing"), Integer.class);
    private static final int GREY = 0xFF606060;

    @Override
    public Identifier getPluginUid() {
        return SculTech.id("jei");
    }

    /** Other words to find an item by, separated by commas: jei.scultech.alias.ITEM in src/main/lang/jei.json. */
    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        Language language = Language.getInstance();
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            String key = "jei.scultech.alias." + id.getPath();
            if (id.getNamespace().equals(SculTech.MODID) && language.has(key)) registration.addAliases(item, List.of(language.getOrDefault(key).split(", *")));
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new Pressing(gui), new Focusing(gui), new Crystals(gui), new Drilling(gui), new Welding(gui), new Implants(gui), new Fusing(gui), new Researching(gui), new Growing(gui));
    }

    /** Each strand is an ingredient of its own, or all would lead to the same pages. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerFromDataComponentTypes(Researcher.DNA_SAMPLE.get(), Researcher.STRAND.get());
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(PRESSING, List.copyOf(RecipesFromServer.get().byType(Machines.PRESSING.get())));
        registration.addRecipes(FOCUSING, List.copyOf(RecipesFromServer.get().byType(Machines.FOCUSING.get())));
        registration.addRecipes(CRYSTAL_GROWING, CrystalRecipe.all(RecipesFromServer.get()));
        registration.addRecipes(DRILLING, RecipesFromServer.ores());
        registration.addRecipes(WELDING, List.of(SuitSection.values()));
        registration.addRecipes(IMPLANTING, List.of(0));
        registration.addRecipes(FUSING, List.of(0));
        registration.addRecipes(RESEARCH, List.of(Strain.values()));
        registration.addRecipes(GROWING, List.of(Strain.values()));
        registration.addIngredientInfo(Cradle.SYMBIOTE_SPORE, Component.translatable("jei.scultech.spore"));
        registration.addIngredientInfo(Ichor.BUCKET, Component.translatable("jei.scultech.ichor_bucket"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(PRESSING, Machines.DIE_PRESS);
        registration.addCraftingStation(FOCUSING, Machines.LASER_FOCUSER);
        registration.addCraftingStation(CRYSTAL_GROWING, Machines.ICHOR_GEODE);
        registration.addCraftingStation(DRILLING, Machines.CORE_DRILL);
        registration.addCraftingStation(WELDING, Gantry.PAD, Gantry.ARM);
        registration.addCraftingStation(IMPLANTING, Silt.FABRICATOR_ITEM);
        registration.addCraftingStation(FUSING, Chamber.HEART_ITEM);
        registration.addCraftingStation(RESEARCH, Researcher.ITEM);
        registration.addCraftingStation(GROWING, Cradle.INCUBATION_CRADLE);
    }

    /** For "hold G": what the mouse is on in one of JEI's lists or pages, and whether its search field is being typed in. */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IJeiGuiRuntime gui = runtime.getGuiRuntime();
        GuideClient.hoveredElsewhere = () -> {
            ItemStack stack = gui.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
            if (stack == null) stack = gui.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
            if (stack == null) stack = gui.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY);
            return stack;
        };
        GuideClient.typingElsewhere = gui.getIngredientListOverlay()::hasKeyboardFocus;
    }

    @Override
    public void onRuntimeUnavailable() {
        GuideClient.hoveredElsewhere = () -> ItemStack.EMPTY;
        GuideClient.typingElsewhere = () -> false;
    }

    /** What the pages share. */
    private abstract static class Page<T> implements IRecipeCategory<T> {
        private final IRecipeType<T> type;
        private final IDrawable icon;
        private final int height;

        Page(IGuiHelper gui, IRecipeType<T> type, ItemLike icon, int height) {
            this.type = type;
            this.icon = gui.createDrawableItemLike(icon);
            this.height = height;
        }

        @Override
        public IRecipeType<T> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.scultech." + type.getUid().getPath());
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public int getWidth() {
            return 140;
        }

        @Override
        public int getHeight() {
            return height;
        }

        static void text(IRecipeExtrasBuilder extras, int y, String key, Object... args) {
            text(extras, y, Component.translatable("jei.scultech." + key, args));
        }

        static void text(IRecipeExtrasBuilder extras, int y, Component text) {
            extras.addText(text, 140, 10).setPosition(0, y).setColor(GREY);
        }

        static String number(int value) {
            return String.format(java.util.Locale.ROOT, "%,d", value);
        }
    }

    private static final class Pressing extends Page<RecipeHolder<PressingRecipe>> {
        Pressing(IGuiHelper gui) {
            super(gui, PRESSING, Machines.DIE_PRESS, 32);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<PressingRecipe> recipe, IFocusGroup focuses) {
            layout.addInputSlot(29, 1).setStandardSlotBackground().add(recipe.value().ingredient());
            layout.addOutputSlot(93, 1).setOutputSlotBackground().add(recipe.value().result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<PressingRecipe> recipe, IFocusGroup focuses) {
            extras.addAnimatedRecipeArrowWidget(recipe.value().ticks()).setPosition(56, 1);
            text(extras, 22, "pressing.cost", number(recipe.value().ticks() * recipe.value().energyPerTick()), recipe.value().ticks() / 20F);
        }

        @Override
        public Identifier getIdentifier(RecipeHolder<PressingRecipe> recipe) {
            return recipe.id().identifier();
        }
    }

    /** Pages of the machines whose recipes are {@link MachineRecipe}s: the price below. */
    private abstract static class Made<R extends MachineRecipe> extends Page<RecipeHolder<R>> {
        Made(IGuiHelper gui, IRecipeType<RecipeHolder<R>> type, ItemLike icon, int height) {
            super(gui, type, icon, height);
        }

        @Override
        public Identifier getIdentifier(RecipeHolder<R> recipe) {
            return recipe.id().identifier();
        }
    }

    private static final class Focusing extends Made<FocusingRecipe> {
        Focusing(IGuiHelper gui) {
            super(gui, FOCUSING, Machines.LASER_FOCUSER, 32);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<FocusingRecipe> recipe, IFocusGroup focuses) {
            int x = 1;
            for (SizedIngredient needed : recipe.value().ingredients()) {
                layout.addInputSlot(x, 1).setStandardSlotBackground().add(GuideRecipes.sized(needed));
                x += 20;
            }
            layout.addOutputSlot(97, 1).setOutputSlotBackground().add(recipe.value().result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<FocusingRecipe> recipe, IFocusGroup focuses) {
            extras.addAnimatedRecipeArrowWidget(recipe.value().ticks()).setPosition(64, 1);
            text(extras, 22, RecipesFromServer.price(recipe.value()));
        }
    }

    private static final class Crystals extends Made<CrystalRecipe> {
        Crystals(IGuiHelper gui) {
            super(gui, CRYSTAL_GROWING, Machines.ICHOR_GEODE, 32);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<CrystalRecipe> recipe, IFocusGroup focuses) {
            int ichor = Math.max(1, recipe.value().ichor());
            layout.addInputSlot(5, 1).setStandardSlotBackground().add(recipe.value().result().create().copyWithCount(1))
                    .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable("jei.scultech.crystal_growing.kept").withStyle(net.minecraft.ChatFormatting.GRAY)));
            layout.addInputSlot(29, 1).setStandardSlotBackground().setFluidRenderer(ichor, false, 16, 16).add(Ichor.FLUID.get(), ichor);
            layout.addInvisibleIngredients(RecipeIngredientRole.INPUT).add(Ichor.BUCKET); // its uses lead here too
            layout.addOutputSlot(93, 1).setOutputSlotBackground().add(recipe.value().result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<CrystalRecipe> recipe, IFocusGroup focuses) {
            extras.addAnimatedRecipeArrowWidget(recipe.value().ticks()).setPosition(56, 1);
            text(extras, 22, RecipesFromServer.price(recipe.value()));
        }
    }

    private static final class Drilling extends Made<DrillingRecipe> {
        Drilling(IGuiHelper gui) {
            super(gui, DRILLING, Machines.CORE_DRILL, 26);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<DrillingRecipe> recipe, IFocusGroup focuses) {
            layout.addOutputSlot(5, 5).setOutputSlotBackground().add(recipe.value().result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<DrillingRecipe> recipe, IFocusGroup focuses) {
            int ticks = ModConfig.SYNCED.drillTicks.get();
            Component energy = Component.translatable("jei.scultech.pressing.cost", FormStat.plain((double) ticks * ModConfig.SYNCED.drillEnergy.get()), FormStat.plain(ticks / 20.0));
            extras.addText(List.of(Component.translatable("jei.scultech.drilling.chance", RecipesFromServer.price(recipe.value())), energy), 108, 22).setPosition(32, 3).setColor(GREY);
        }
    }

    private static final class Welding extends Page<SuitSection> {
        Welding(IGuiHelper gui) {
            super(gui, WELDING, Gantry.PAD, 42);
        }

        private static ItemStack suit(SuitSection section, int sections) {
            ItemStack suit = new ItemStack(Gantry.suit(section.suit));
            suit.set(ModComponents.SUIT, SuitData.core(section.suit).withSections(sections));
            return suit;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, SuitSection section, IFocusGroup focuses) {
            layout.addInputSlot(1, 1).setStandardSlotBackground().add(suit(section, section.index()));
            int x = 27;
            for (Supply supply : Supply.of(section.suit)) {
                if (section.needs(supply) == 0) continue;
                layout.addInputSlot(x, 1).setStandardSlotBackground().add(new ItemStack(supply.example(), section.needs(supply)));
                x += 18;
            }
            layout.addOutputSlot(119, 1).setOutputSlotBackground().add(suit(section, section.index() + 1));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, SuitSection section, IFocusGroup focuses) {
            extras.addAnimatedRecipeArrowWidget(SuitSection.ticks(section.suit)).setPosition(86, 1);
            text(extras, 22, "welding.section", section.index() + 1, SuitSection.of(section.suit).size(), section.title());
            text(extras, 32, "pressing.cost", number(SuitSection.ticks(section.suit) * SuitSection.power(section.suit)), SuitSection.ticks(section.suit) / 20F);
        }

        @Override
        public Identifier getIdentifier(SuitSection section) {
            return SculTech.id("welding/" + section.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** The one thing the nanobot fabricator makes, inside the player. */
    private static final class Implants extends Page<Integer> {
        Implants(IGuiHelper gui) {
            super(gui, IMPLANTING, Silt.FABRICATOR_ITEM, 42);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Integer only, IFocusGroup focuses) {
            int x = 1;
            for (FabricatorBlockEntity.Part part : FabricatorBlockEntity.Part.values()) {
                layout.addInputSlot(x, 1).setStandardSlotBackground().add(new ItemStack(part.item(), part.count));
                x += 18;
            }
            layout.addOutputSlot(115, 1).setOutputSlotBackground().add(new ItemStack(Silt.IMPLANT.get()));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, Integer only, IFocusGroup focuses) {
            extras.addAnimatedRecipeArrowWidget(SceneType.IMPLANT.length).setPosition(80, 1);
            text(extras, 22, "pressing.cost", number(ModConfig.SYNCED.implantCost.get()), SceneType.IMPLANT.length / 20F);
            text(extras, 32, "implanting.how");
        }

        @Override
        public Identifier getIdentifier(Integer only) {
            return SculTech.id("implanting/silt");
        }
    }

    /** The one thing the fusion chamber makes. */
    private static final class Fusing extends Page<Integer> {
        Fusing(IGuiHelper gui) {
            super(gui, FUSING, Chamber.HEART_ITEM, 42);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Integer only, IFocusGroup focuses) {
            int x = 1;
            for (HeartBlockEntity.Ingredient each : HeartBlockEntity.Ingredient.values()) {
                layout.addInputSlot(x, 1).setStandardSlotBackground().add(each.example());
                x += 18;
            }
            layout.addOutputSlot(119, 1).setOutputSlotBackground().add(new ItemStack(Silt.SCULTECH.get()));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, Integer only, IFocusGroup focuses) {
            text(extras, 22, "fusing.cost", number(ModConfig.SYNCED.fusionPower.get()), number(ModConfig.SYNCED.fusionIchor.get()), ModConfig.SYNCED.fusionSeconds.get());
            text(extras, 32, "fusing.how");
        }

        @Override
        public Identifier getIdentifier(Integer only) {
            return SculTech.id("fusing/scultech");
        }
    }

    private static final class Researching extends Page<Strain> {
        Researching(IGuiHelper gui) {
            super(gui, RESEARCH, Researcher.ITEM, 54);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Strain strain, IFocusGroup focuses) {
            layout.addInputSlot(29, 1).setStandardSlotBackground().add(Researcher.GENE_VIAL);
            layout.addOutputSlot(93, 1).setOutputSlotBackground().add(Researcher.sample(strain));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, Strain strain, IFocusGroup focuses) {
            extras.addRecipeArrowWidget().setPosition(56, 1);
            Law law = Law.of(strain);
            text(extras, 22, "research.law");
            extras.addText(Component.translatable("gui.scultech.research.law." + law.getSerializedName()), 140, 20).setPosition(0, 32).setColor(GREY);
        }

        @Override
        public Identifier getIdentifier(Strain strain) {
            return SculTech.id("research/" + strain.getSerializedName());
        }
    }

    private static final class Growing extends Page<Strain> {
        Growing(IGuiHelper gui) {
            super(gui, GROWING, Cradle.INCUBATION_CRADLE, 32);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Strain strain, IFocusGroup focuses) {
            ItemStack symbiote = new ItemStack(Cradle.SYMBIOTE.get());
            symbiote.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(strain, 1, Genome.DEFAULT_COLOUR), strain.form().capacity));
            layout.addInputSlot(11, 1).setStandardSlotBackground().add(Cradle.SYMBIOTE_SPORE);
            layout.addInputSlot(29, 1).setStandardSlotBackground().add(Researcher.sample(strain));
            layout.addOutputSlot(93, 1).setOutputSlotBackground().add(symbiote);
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, Strain strain, IFocusGroup focuses) {
            extras.addRecipeArrowWidget().setPosition(56, 1);
            text(extras, 22, "growing.ichor", number(ModConfig.SYNCED.growthIchor.getAsInt()));

        }

        @Override
        public Identifier getIdentifier(Strain strain) {
            return SculTech.id("growing/" + strain.getSerializedName());
        }
    }
}
