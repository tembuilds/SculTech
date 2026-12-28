# Guide book

- `guide/Guide.java`: chapters, pages, which items a page explains, and the item. Words: `src/main/lang/guide.json`.
- `guide/GuideRecipes.java`: clients know no recipes, so the server sends those of this mod (crafting, smelting, press, focuser) on login and after /reload.
- `guide/GuideBookItem.java`: runs `opener`, which only the client sets. No client class is named in common code.
- `client/guide/GuideScreen.java`: the screen. `client/guide/GuideClient.java`: key, tooltip line, holding.
- Art: `bash tools/guide_art.sh`.

## A new page
1. One `page("id", "item", ...)` in `Guide.CHAPTERS`. An item belongs to the first page that names it; there its recipes appear by themselves.
2. `guide.scultech.page.id` (title, at most about 14 letters, it has to fit the list at GUI scale 4) and `guide.scultech.page.id.text` in guide.json.
   New line = paragraph, `# ` = heading, `- ` = point, `{form}` `{strike}` `{move}` `{sneak}` `{guide}` = real keys, numbers: `Guide.value`.
   `{sections}` shows the sections of the suit whose item the page names (`Page.suit`), `{stats_starling}` the stats of any form,
   `{made}` what the machine of the page makes, with price or chance, from the recipes of the server (focuser, crystallarium, drill).
- Icons in the list: a page shows its first item, or what `.with(...)` gives. A chapter with one page has no rows of its own below it.
- The list on the left shows whole rows only and moves by wheel or by the arrows at its ends (`GuideScreen.list`); it follows the open page by itself.
- `guide_complete` fails when an item has no page, a page has no icon, or a page names an item that does not exist. After merging the components:
  empty `COMING` in `gametest/GuideTests`.

## Holding the key
- Only events of screens are used, so in the world G is free for the form key. A focused text field (`Screen.isInputCaptured`) switches it off, and so does
  any letter that somebody takes (`CharacterTyped.Pre` came, `Post` did not).
- The item is the one whose tooltip was drawn last (`RenderTooltipEvent.Pre`). In the creative search the field always has the focus: no hint there.
- The book is a layer (`gui.pushScreenLayer`), so the menu below is never closed and the item on the mouse stays.
- The controls screen marks the form key and the guide key red if both are G. That is only a colour: one is for the world, one for menus.

## Hooks for the JEI plugin (not tried, there is no JEI in the workspace)
- `GuideClient.hoveredElsewhere = () -> stack under the mouse in the item list or the recipe screen`, `ItemStack.EMPTY` for none.
- `GuideClient.typingElsewhere = () -> the filter has the text focus`.
- They may not be needed: JEI's tooltips should pass through `RenderTooltipEvent` with their stack. Try without them first.

## Words JEI also finds our items by
- One language key per item, `jei.scultech.alias.ITEM`, words separated by commas (`src/main/lang/jei.json`). `client/jei/SculTechJei.registerIngredientAliases` hands them to JEI.
- `bash photo.sh polish` types them into the real JEI and compares what is found (its jar must be in `run-visual/mods`).
