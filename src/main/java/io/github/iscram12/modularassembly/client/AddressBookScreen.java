// Create: Modular Assembly - the screen of an Address Book.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.address.RecipeKeys;
import io.github.iscram12.modularassembly.book.AddressText;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepNameTable;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Edits one Address Book, drawn as an open book (our own texture, {@code textures/gui/address_book.png}, painted by
 * {@code tools/textures/paint_book_screen.py}, AI-made). The left page holds the book's name, the prefix and suffix
 * every address gets, where finished items, scrap and other items go, and examples of the result. The right page
 * renames: first whole step types ({@code deploy -> dep} for every Deployer step), then single steps; an empty box
 * keeps the name, and its grey hint shows what the address is now. Its second tab lists the book's lines: each has a
 * name (its address), a button for the steps it does and a Pair button that arms the book to pick the line's entry and
 * exit packagers. The third tab lists the sequenced recipes: open one to give any of its steps an address of its own,
 * for that recipe only. The book is sent to the server when it closes.
 */
public class AddressBookScreen extends AbstractSimiScreen {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "textures/gui/address_book.png");
    private static final int WIDTH = 340;
    private static final int HEIGHT = 200;
    /** The ribbon bookmark hangs below the cover. */
    private static final int RIBBON = 14;
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;

    private static final int TEXT = 0x311A00;
    private static final int HINT = 0x8D7F6B;
    private static final int LINE = 0x40311A00;

    /** Left page: labels at LEFT_X, boxes from FIELD_X to the page's right edge. */
    private static final int LEFT_X = 18;
    private static final int LEFT_W = 140;
    private static final int FIELD_X = 62;
    /** Right page. */
    private static final int RIGHT_X = 184;
    private static final int RIGHT_W = 136;
    private static final int ROWS = 6;
    private static final int ROW_HEIGHT = 22;
    private static final int FIRST_ROW = 34;

    /** Space between the right page's tab titles. */
    private static final int TAB_GAP = 10;

    /** Steps mode: rows are shorter, so more fit. */
    private static final int STEP_ROWS = 10;
    private static final int STEP_ROW_HEIGHT = 12;
    private static final int STEP_FIRST_ROW = 38;

    /** One rename on the right page: a whole step type, or a single step address. */
    private record Row(String key, boolean word) {
    }

    /** What the right page shows. */
    private enum Mode {
        RENAMES, LINES, STEPS, RECIPES, RECIPE
    }

    /** Recipes mode: one row per recipe, with its result's icon. */
    private static final int RECIPE_ROWS = 6;
    private static final int RECIPE_ROW_HEIGHT = 20;
    private static final int RECIPE_FIRST_ROW = 38;

    /**
     * A sequenced recipe as the Recipes tab lists it.
     *
     * @param steps for each step of its sequence, its automatic address (every choice, joined with " | ")
     * @param automatic for each step, the automatic address of its first choice, for the hint
     */
    private record RecipeRow(ResourceLocation id, ItemStack result, String name, List<String> steps,
                             List<String> automatic) {
    }

    /** A line as it is being edited. */
    private static final class EditLine {
        final int id;
        String name;
        final LinkedHashSet<String> steps;

        EditLine(int id, String name, List<String> steps) {
            this.id = id;
            this.name = name;
            this.steps = new LinkedHashSet<>(steps);
        }
    }

    private final UUID id;
    private final BookTable original;
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, String> renames = new LinkedHashMap<>();
    private final Map<String, String> words = new LinkedHashMap<>();
    private String name;
    private String prefix;
    private String suffix;
    private String output;
    private String scrap;
    private String unknown;
    private int page;
    private Mode mode = Mode.RENAMES;
    private final List<EditLine> lines = new ArrayList<>();
    private int nextLineId;
    /** In steps mode: the line whose steps are shown. */
    private EditLine editing;
    private String filter = "";
    /** Every automatic step address the recipes use, sorted. */
    private final List<String> allSteps = new ArrayList<>();
    /** The steps listed in steps mode: the line's own first, then the rest, filtered. */
    private final List<String> shownSteps = new ArrayList<>();
    /** A line to pair once the book is saved, set by a Pair button. */
    private int armLine;
    private final List<net.minecraft.client.gui.components.AbstractWidget> pageWidgets = new ArrayList<>();
    /** Per-recipe addresses as edited, keyed like {@link RecipeKeys}. */
    private final Map<String, String> recipeRenames = new LinkedHashMap<>();
    private final List<RecipeRow> allRecipes = new ArrayList<>();
    private final List<RecipeRow> shownRecipes = new ArrayList<>();
    private String recipeFilter = "";
    /** In recipe mode: the recipe whose steps are shown. */
    private RecipeRow openRecipe;

    private final List<EditBox> rowBoxes = new ArrayList<>();
    private PageButton forward;
    private PageButton backward;

    public AddressBookScreen(UUID id, BookTable table) {
        super(Component.translatable("item.create_modular_assembly.address_book"));
        this.id = id;
        this.original = table;
        this.name = table.name();
        this.prefix = table.prefix();
        this.suffix = table.suffix();
        this.output = table.output();
        this.scrap = table.scrap();
        this.unknown = table.unknown();
        this.renames.putAll(table.renames());
        this.words.putAll(table.words());
        for (BookTable.Line line : table.lines()) {
            lines.add(new EditLine(line.id(), line.name(), line.steps()));
        }
        this.nextLineId = table.nextLineId();
        this.recipeRenames.putAll(table.recipeRenames());
    }

    @Override
    protected void init() {
        setWindowSize(WIDTH, HEIGHT + RIBBON);
        super.init();
        clearWidgets();
        collectRows();

        int x = guiLeft;
        int y = guiTop;
        box(x + LEFT_X, y + 12, LEFT_W, name, BookTable.MAX_NAME, value -> name = value, null);
        box(x + FIELD_X, y + 32, LEFT_X + LEFT_W - FIELD_X, prefix, BookTable.MAX_AFFIX, value -> prefix = value, null);
        box(x + FIELD_X, y + 46, LEFT_X + LEFT_W - FIELD_X, suffix, BookTable.MAX_AFFIX, value -> suffix = value, null);
        box(x + FIELD_X, y + 66, LEFT_X + LEFT_W - FIELD_X, output, BookTable.MAX_PATTERN, value -> output = value,
            hint(serverPattern(true)));
        box(x + FIELD_X, y + 80, LEFT_X + LEFT_W - FIELD_X, scrap, BookTable.MAX_PATTERN, value -> scrap = value,
            hint(serverPattern(false)));
        box(x + FIELD_X, y + 94, LEFT_X + LEFT_W - FIELD_X, unknown, BookTable.MAX_ADDRESS, value -> unknown = value,
            hint(Component.translatable("create_modular_assembly.book.unknown_empty").getString()));

        backward = new PageButton(x + RIGHT_X - 2, y + HEIGHT - 26, false, button -> changePage(-1), true);
        forward = new PageButton(x + RIGHT_X + 46, y + HEIGHT - 26, true, button -> changePage(1), true);
        addRenderableWidget(backward);
        addRenderableWidget(forward);

        IconButton close = new IconButton(x + RIGHT_X + RIGHT_W - 18, y + HEIGHT - 29, AllIcons.I_CONFIRM);
        close.withCallback(this::onClose);
        addRenderableWidget(close);

        buildPage();
    }

    private EditBox box(int x, int y, int width, String value, int maxLength, Consumer<String> responder,
                        Component hint) {
        EditBox box = new EditBox(new NoShadowFontWrapper(font), x, y, width, 10, Component.empty());
        box.setBordered(false);
        box.setMaxLength(maxLength);
        box.setTextColor(TEXT);
        box.setValue(value);
        box.setResponder(responder);
        if (hint != null) {
            box.setHint(hint);
        }
        addRenderableWidget(box);
        return box;
    }

    private static Component hint(String text) {
        return Component.literal(text).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(HINT)).withItalic(true));
    }

    /** The server's output or scrap pattern, shown in an empty box. */
    private static String serverPattern(boolean output) {
        try {
            return (output ? MAConfig.OUTPUT_PATTERN : MAConfig.SCRAP_PATTERN).get();
        } catch (IllegalStateException notLoaded) {
            return output ? "output/" + AddressText.ITEM : "scrap/" + AddressText.ITEM;
        }
    }

    /**
     * Every step word and every step address the loaded recipes use, in automatic form, sorted. A step with a choice
     * (Track: iron or zinc nuggets) has an address for each choice. Renames for steps no recipe uses any more stay
     * listed, so they can be cleared.
     */
    private void collectRows() {
        rows.clear();
        TreeSet<String> stepWords = new TreeSet<>(words.keySet());
        TreeSet<String> stepAddresses = new TreeSet<>(renames.keySet());
        if (minecraft != null && minecraft.level != null) {
            allRecipes.clear();
            for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(minecraft.level.getRecipeManager())) {
                List<SequencedRecipe<?>> sequence = holder.value().getSequence();
                List<String> recipeSteps = new ArrayList<>();
                List<String> recipeAutomatic = new ArrayList<>();
                for (int index = 0; index < sequence.size(); index++) {
                    List<String> alternatives = new ArrayList<>();
                    for (StepNameTable.Entry choice : StepNameTable.clientChoices(holder.id(), index, sequence.get(index))) {
                        stepWords.add(choice.key().step());
                        String automatic = Addresses.AUTOMATIC.stepAddress(choice.key());
                        stepAddresses.add(automatic);
                        alternatives.add(automatic);
                    }
                    recipeSteps.add(String.join(" | ", alternatives));
                    recipeAutomatic.add(alternatives.isEmpty() ? "" : alternatives.getFirst());
                }
                ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
                allRecipes.add(new RecipeRow(holder.id(), result, result.getHoverName().getString(), recipeSteps,
                    recipeAutomatic));
            }
            allRecipes.sort(java.util.Comparator.comparing(RecipeRow::name).thenComparing(row -> row.id().toString()));
        }
        stepWords.forEach(word -> rows.add(new Row(word, true)));
        stepAddresses.forEach(address -> rows.add(new Row(address, false)));
        allSteps.clear();
        TreeSet<String> steps = new TreeSet<>(stepAddresses);
        lines.forEach(line -> steps.addAll(line.steps));
        allSteps.addAll(steps);
    }

    private int pages() {
        int count = switch (mode) {
            case RENAMES -> rows.size();
            case LINES -> lines.size() + (lines.size() < BookTable.MAX_LINES ? 1 : 0);
            case STEPS -> shownSteps.size();
            case RECIPES -> shownRecipes.size();
            case RECIPE -> openRecipe != null ? openRecipe.steps().size() : 0;
        };
        int perPage = switch (mode) {
            case STEPS -> STEP_ROWS;
            case RECIPES -> RECIPE_ROWS;
            default -> ROWS;
        };
        return Math.max(1, (count + perPage - 1) / perPage);
    }

    private void changePage(int delta) {
        page = Math.max(0, Math.min(pages() - 1, page + delta));
        buildPage();
    }

    private void setMode(Mode newMode) {
        mode = newMode;
        page = 0;
        if (mode == Mode.STEPS) {
            filter = "";
        }
        buildPage();
    }

    private void buildRecipes() {
        EditBox search = box(guiLeft + RIGHT_X + 6, guiTop + 24, RIGHT_W - 6, recipeFilter, 32, value -> {
            recipeFilter = value;
            int keep = page;
            refreshShownRecipes();
            page = Math.min(keep, pages() - 1);
            forward.visible = page < pages() - 1;
            backward.visible = page > 0;
        }, hint(Component.translatable("create_modular_assembly.book.line_search").getString()));
        pageWidget(search);
        refreshShownRecipes();
    }

    private void refreshShownRecipes() {
        shownRecipes.clear();
        String needle = recipeFilter.strip().toLowerCase(Locale.ROOT);
        for (RecipeRow row : allRecipes) {
            if (row.name().toLowerCase(Locale.ROOT).contains(needle) || row.id().toString().contains(needle)) {
                shownRecipes.add(row);
            }
        }
    }

    /** One box per step of the open recipe: an address for this recipe's step only. */
    private void buildRecipe() {
        if (openRecipe == null) {
            mode = Mode.RECIPES;
            buildRecipes();
            return;
        }
        IconButton back = pageWidget(new IconButton(guiLeft + RIGHT_X + RIGHT_W - 18, guiTop + 6, AllIcons.I_CONFIG_BACK));
        back.setToolTip(Component.translatable("create_modular_assembly.book.recipe_back"));
        back.withCallback(() -> setMode(Mode.RECIPES));
        addRenderableWidget(back);
        for (int slot = 0; slot < ROWS; slot++) {
            int index = page * ROWS + slot;
            if (index >= openRecipe.steps().size()) {
                break;
            }
            String key = RecipeKeys.key(openRecipe.id(), index);
            int rowY = guiTop + FIRST_ROW + slot * ROW_HEIGHT;
            EditBox box = box(guiLeft + RIGHT_X + 6, rowY + 10, RIGHT_W - 6, recipeRenames.getOrDefault(key, ""),
                BookTable.MAX_ADDRESS, value -> {
                    if (value.isBlank()) {
                        recipeRenames.remove(key);
                    } else {
                        recipeRenames.put(key, value);
                    }
                }, null);
            rowBoxes.add(box);
            pageWidget(box);
        }
    }

    /** Rebuilds the right page's widgets for the current mode and page. */
    private void buildPage() {
        pageWidgets.forEach(this::removeWidget);
        pageWidgets.clear();
        rowBoxes.clear();
        switch (mode) {
            case RENAMES -> buildRows();
            case LINES -> buildLines();
            case STEPS -> buildSteps();
            case RECIPES -> buildRecipes();
            case RECIPE -> buildRecipe();
        }
        forward.visible = page < pages() - 1;
        backward.visible = page > 0;
    }

    private <T extends net.minecraft.client.gui.components.AbstractWidget> T pageWidget(T widget) {
        pageWidgets.add(widget);
        return widget;
    }

    private void buildLines() {
        for (int slot = 0; slot < ROWS; slot++) {
            int index = page * ROWS + slot;
            int rowY = guiTop + FIRST_ROW + slot * ROW_HEIGHT;
            if (index == lines.size() && lines.size() < BookTable.MAX_LINES) {
                IconButton add = pageWidget(new IconButton(guiLeft + RIGHT_X, rowY + 2, AllIcons.I_ADD));
                add.setToolTip(Component.translatable("create_modular_assembly.book.line_add"));
                add.withCallback(() -> {
                    int id = nextLineId++;
                    lines.add(new EditLine(id, "line" + id, List.of()));
                    buildPage();
                });
                addRenderableWidget(add);
                break;
            }
            if (index >= lines.size()) {
                break;
            }
            EditLine line = lines.get(index);
            EditBox name = box(guiLeft + RIGHT_X + 6, rowY + 10, RIGHT_W - 48, line.name, BookTable.MAX_ADDRESS,
                value -> line.name = value, null);
            pageWidget(name);
            rowBoxes.add(name);
            IconButton steps = pageWidget(new IconButton(guiLeft + RIGHT_X + RIGHT_W - 40, rowY + 2,
                AllIcons.I_CONFIG_OPEN));
            steps.setToolTip(Component.translatable("create_modular_assembly.book.line_steps"));
            steps.withCallback(() -> {
                editing = line;
                setMode(Mode.STEPS);
            });
            addRenderableWidget(steps);
            IconButton pair = pageWidget(new IconButton(guiLeft + RIGHT_X + RIGHT_W - 20, rowY + 2, AllIcons.I_TARGET));
            pair.setToolTip(Component.translatable("create_modular_assembly.book.line_pair"));
            pair.withCallback(() -> {
                if (!BookTable.clean(line.name, BookTable.MAX_ADDRESS).isEmpty()) {
                    armLine = line.id;
                    onClose();
                }
            });
            addRenderableWidget(pair);
        }
    }

    private void buildSteps() {
        if (editing == null) {
            mode = Mode.LINES;
            buildLines();
            return;
        }
        IconButton back = pageWidget(new IconButton(guiLeft + RIGHT_X + RIGHT_W - 18, guiTop + 6, AllIcons.I_CONFIG_BACK));
        back.setToolTip(Component.translatable("create_modular_assembly.book.line_back"));
        back.withCallback(() -> setMode(Mode.LINES));
        addRenderableWidget(back);
        EditBox search = box(guiLeft + RIGHT_X + 6, guiTop + 24, RIGHT_W - 6, filter, 32, value -> {
            filter = value;
            int keep = page;
            refreshShownSteps();
            page = Math.min(keep, pages() - 1);
            forward.visible = page < pages() - 1;
            backward.visible = page > 0;
        }, hint(Component.translatable("create_modular_assembly.book.line_search").getString()));
        pageWidget(search);
        refreshShownSteps();
    }

    /** The line's own steps first, then every other step, both matching the search text. */
    private void refreshShownSteps() {
        shownSteps.clear();
        String needle = filter.strip().toLowerCase(Locale.ROOT);
        for (String step : editing.steps) {
            if (step.contains(needle)) {
                shownSteps.add(step);
            }
        }
        for (String step : allSteps) {
            if (!editing.steps.contains(step) && step.contains(needle)) {
                shownSteps.add(step);
            }
        }
    }

    /** The other line that does a step, if any. */
    private EditLine ownerOf(String step) {
        for (EditLine line : lines) {
            if (line != editing && line.steps.contains(step)) {
                return line;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = guiLeft;
        int y = guiTop;
        if (button == 0 && mouseY >= y + 10 && mouseY < y + 21 && mode != Mode.STEPS && mode != Mode.RECIPE) {
            int renamesWidth = font.width(Component.translatable("create_modular_assembly.book.renames"));
            if (mouseX >= x + RIGHT_X && mouseX < x + RIGHT_X + renamesWidth) {
                setMode(Mode.RENAMES);
                return true;
            }
            int linesX = x + RIGHT_X + renamesWidth + TAB_GAP;
            int linesWidth = font.width(Component.translatable("create_modular_assembly.book.lines"));
            if (mouseX >= linesX && mouseX < linesX + linesWidth) {
                setMode(Mode.LINES);
                return true;
            }
            int recipesX = linesX + linesWidth + TAB_GAP;
            int recipesWidth = font.width(Component.translatable("create_modular_assembly.book.recipes"));
            if (mouseX >= recipesX && mouseX < recipesX + recipesWidth) {
                setMode(Mode.RECIPES);
                return true;
            }
        }
        if (button == 0 && mode == Mode.RECIPES && mouseX >= x + RIGHT_X && mouseX < x + RIGHT_X + RIGHT_W
            && mouseY >= y + RECIPE_FIRST_ROW && mouseY < y + RECIPE_FIRST_ROW + RECIPE_ROWS * RECIPE_ROW_HEIGHT) {
            int index = page * RECIPE_ROWS + (int) ((mouseY - y - RECIPE_FIRST_ROW) / RECIPE_ROW_HEIGHT);
            if (index < shownRecipes.size()) {
                openRecipe = shownRecipes.get(index);
                setMode(Mode.RECIPE);
                return true;
            }
        }
        if (button == 0 && mode == Mode.STEPS && editing != null && mouseX >= x + RIGHT_X
            && mouseX < x + RIGHT_X + RIGHT_W && mouseY >= y + STEP_FIRST_ROW
            && mouseY < y + STEP_FIRST_ROW + STEP_ROWS * STEP_ROW_HEIGHT) {
            int index = page * STEP_ROWS + (int) ((mouseY - y - STEP_FIRST_ROW) / STEP_ROW_HEIGHT);
            if (index < shownSteps.size()) {
                String step = shownSteps.get(index);
                if (!editing.steps.remove(step)) {
                    // A step belongs to one line: ticking it here takes it from the other line.
                    EditLine owner = ownerOf(step);
                    if (owner != null) {
                        owner.steps.remove(step);
                    }
                    editing.steps.add(step);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void buildRows() {
        for (int line = 0; line < ROWS; line++) {
            int index = page * ROWS + line;
            if (index >= rows.size()) {
                break;
            }
            Row row = rows.get(index);
            Map<String, String> target = row.word() ? words : renames;
            EditBox box = box(guiLeft + RIGHT_X + 6, guiTop + FIRST_ROW + line * ROW_HEIGHT + 10, RIGHT_W - 6,
                target.getOrDefault(row.key(), ""), row.word() ? BookTable.MAX_WORD : BookTable.MAX_ADDRESS, value -> {
                    if (value.isBlank()) {
                        target.remove(row.key());
                    } else {
                        target.put(row.key(), value);
                    }
                }, null);
            rowBoxes.add(box);
            pageWidget(box);
        }
    }

    /** The book as edited so far, cleaned as the server will clean it. */
    private BookTable edited() {
        List<BookTable.Line> bookLines = new ArrayList<>();
        for (EditLine line : lines) {
            bookLines.add(new BookTable.Line(line.id, line.name, new ArrayList<>(line.steps)));
        }
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, unknown, bookLines,
            recipeRenames).cleaned();
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = guiLeft;
        int y = guiTop;
        graphics.blit(TEXTURE, x, y, 0, 0, WIDTH, HEIGHT + RIBBON, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        AddressResolver resolver = Addresses.forBook(edited());

        // Left page: name, the simple mode, where items go, and what the addresses look like.
        underline(graphics, x + LEFT_X, y + 22, LEFT_W);
        label(graphics, "create_modular_assembly.book.prefix", x + LEFT_X, y + 32);
        underline(graphics, x + FIELD_X, y + 42, LEFT_X + LEFT_W - FIELD_X);
        label(graphics, "create_modular_assembly.book.suffix", x + LEFT_X, y + 46);
        underline(graphics, x + FIELD_X, y + 56, LEFT_X + LEFT_W - FIELD_X);
        label(graphics, "create_modular_assembly.book.output", x + LEFT_X, y + 66);
        underline(graphics, x + FIELD_X, y + 76, LEFT_X + LEFT_W - FIELD_X);
        label(graphics, "create_modular_assembly.book.scrap", x + LEFT_X, y + 80);
        underline(graphics, x + FIELD_X, y + 90, LEFT_X + LEFT_W - FIELD_X);
        label(graphics, "create_modular_assembly.book.unknown", x + LEFT_X, y + 94);
        underline(graphics, x + FIELD_X, y + 104, LEFT_X + LEFT_W - FIELD_X);

        graphics.drawString(font, Component.translatable("create_modular_assembly.book.examples"), x + LEFT_X,
            y + 114, TEXT, false);
        String others = resolver.unknownAddress();
        example(graphics, "create_modular_assembly.book.example_step", resolver.fromAutomatic("deploy/cogwheel"),
            x + LEFT_X, y + 126);
        example(graphics, "create_modular_assembly.book.example_output", resolver.outputAddress("track"), x + LEFT_X,
            y + 138);
        example(graphics, "create_modular_assembly.book.example_scrap", resolver.scrapAddress("iron_nugget"),
            x + LEFT_X, y + 150);
        example(graphics, "create_modular_assembly.book.example_unknown", others.isEmpty()
            ? Component.translatable("create_modular_assembly.book.unknown_empty").getString() : others,
            x + LEFT_X, y + 162);
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("create_modular_assembly.book.link_hint").getString(), LEFT_W), x + LEFT_X,
            y + HEIGHT - 22, HINT, false);

        // Right page: three tabs (renames, lines, recipes); a line's steps or a recipe's steps in place of the tabs.
        if (mode == Mode.STEPS && editing != null) {
            renderSteps(graphics, resolver, x, y);
        } else if (mode == Mode.RECIPE && openRecipe != null) {
            renderRecipe(graphics, resolver, x, y);
        } else {
            Component renamesTab = Component.translatable("create_modular_assembly.book.renames");
            Component linesTab = Component.translatable("create_modular_assembly.book.lines");
            Component recipesTab = Component.translatable("create_modular_assembly.book.recipes");
            int linesX = x + RIGHT_X + font.width(renamesTab) + TAB_GAP;
            int recipesX = linesX + font.width(linesTab) + TAB_GAP;
            graphics.drawString(font, renamesTab, x + RIGHT_X, y + 12, mode == Mode.RENAMES ? TEXT : HINT, false);
            graphics.drawString(font, linesTab, linesX, y + 12, mode == Mode.LINES ? TEXT : HINT, false);
            graphics.drawString(font, recipesTab, recipesX, y + 12, mode == Mode.RECIPES ? TEXT : HINT, false);
            if (mode == Mode.RENAMES) {
                underline(graphics, x + RIGHT_X, y + 21, font.width(renamesTab));
                renderRenames(graphics, resolver, x, y);
            } else if (mode == Mode.LINES) {
                underline(graphics, linesX, y + 21, font.width(linesTab));
                renderLines(graphics, x, y);
            } else {
                underline(graphics, recipesX, y + 21, font.width(recipesTab));
                renderRecipes(graphics, x, y);
            }
        }
        String pageText = (page + 1) + "/" + pages();
        graphics.drawString(font, pageText, x + RIGHT_X + 33 - font.width(pageText) / 2, y + HEIGHT - 23, HINT, false);
    }

    private void renderRenames(GuiGraphics graphics, AddressResolver resolver, int x, int y) {
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("create_modular_assembly.book.renames_hint").getString(), RIGHT_W), x + RIGHT_X,
            y + 24, HINT, false);
        for (int line = 0; line < rowBoxes.size(); line++) {
            Row row = rows.get(page * ROWS + line);
            int rowY = y + FIRST_ROW + line * ROW_HEIGHT;
            String label = row.word()
                ? Component.translatable("create_modular_assembly.book.word_row", row.key()).getString()
                : row.key();
            graphics.drawString(font, trimmed(label, RIGHT_W), x + RIGHT_X, rowY, HINT, false);
            underline(graphics, x + RIGHT_X + 6, rowY + 20, RIGHT_W - 6);
            String now = row.word() ? row.key() : resolver.fromAutomatic(row.key());
            rowBoxes.get(line).setHint(hint(trimmed(now, RIGHT_W - 6)));
        }
        if (rows.isEmpty()) {
            graphics.drawString(font, Component.translatable("create_modular_assembly.book.no_steps"), x + RIGHT_X,
                y + FIRST_ROW, HINT, false);
        }
    }

    private void renderLines(GuiGraphics graphics, int x, int y) {
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("create_modular_assembly.book.lines_hint").getString(), RIGHT_W), x + RIGHT_X,
            y + 24, HINT, false);
        for (int slot = 0; slot < ROWS; slot++) {
            int index = page * ROWS + slot;
            int rowY = y + FIRST_ROW + slot * ROW_HEIGHT;
            if (index == lines.size()) {
                if (lines.size() < BookTable.MAX_LINES) {
                    graphics.drawString(font, Component.translatable("create_modular_assembly.book.line_add"),
                        x + RIGHT_X + 22, rowY + 7, HINT, false);
                }
                break;
            }
            EditLine line = lines.get(index);
            graphics.drawString(font, Component.translatable(line.steps.size() == 1
                ? "create_modular_assembly.book.line_row_one" : "create_modular_assembly.book.line_row", line.steps.size()), x + RIGHT_X, rowY, HINT, false);
            underline(graphics, x + RIGHT_X + 6, rowY + 20, RIGHT_W - 48);
        }
    }

    private void renderRecipes(GuiGraphics graphics, int x, int y) {
        underline(graphics, x + RIGHT_X + 6, y + 34, RIGHT_W - 6);
        for (int slot = 0; slot < RECIPE_ROWS; slot++) {
            int index = page * RECIPE_ROWS + slot;
            if (index >= shownRecipes.size()) {
                break;
            }
            RecipeRow row = shownRecipes.get(index);
            int rowY = y + RECIPE_FIRST_ROW + slot * RECIPE_ROW_HEIGHT;
            graphics.renderItem(row.result(), x + RIGHT_X, rowY);
            long own = java.util.stream.IntStream.range(0, row.steps().size())
                .filter(step -> recipeRenames.containsKey(RecipeKeys.key(row.id(), step))).count();
            String text = row.name() + (own > 0 ? " (" + own + ")" : "");
            graphics.drawString(font, trimmed(text, RIGHT_W - 20), x + RIGHT_X + 19, rowY + 4, own > 0 ? TEXT : HINT,
                false);
        }
        if (shownRecipes.isEmpty()) {
            graphics.drawString(font, Component.translatable("create_modular_assembly.book.no_steps"), x + RIGHT_X,
                y + RECIPE_FIRST_ROW, HINT, false);
        }
    }

    private void renderRecipe(GuiGraphics graphics, AddressResolver resolver, int x, int y) {
        graphics.renderItem(openRecipe.result(), x + RIGHT_X, y + 7);
        graphics.drawString(font, trimmed(openRecipe.name(), RIGHT_W - 40), x + RIGHT_X + 19, y + 12, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("create_modular_assembly.book.recipe_hint").getString(), RIGHT_W), x + RIGHT_X,
            y + 24, HINT, false);
        for (int line = 0; line < rowBoxes.size(); line++) {
            int index = page * ROWS + line;
            int rowY = y + FIRST_ROW + line * ROW_HEIGHT;
            graphics.drawString(font, trimmed((index + 1) + ". " + openRecipe.steps().get(index), RIGHT_W), x + RIGHT_X,
                rowY, HINT, false);
            underline(graphics, x + RIGHT_X + 6, rowY + 20, RIGHT_W - 6);
            String automatic = openRecipe.automatic().get(index);
            rowBoxes.get(line).setHint(hint(trimmed(automatic.isEmpty() ? "" : resolver.fromAutomatic(automatic),
                RIGHT_W - 6)));
        }
    }

    private void renderSteps(GuiGraphics graphics, AddressResolver resolver, int x, int y) {
        graphics.drawString(font, trimmed(Component.translatable("create_modular_assembly.book.line_steps_of",
            editing.name).getString(), RIGHT_W - 22), x + RIGHT_X, y + 12, TEXT, false);
        underline(graphics, x + RIGHT_X + 6, y + 34, RIGHT_W - 6);
        for (int slot = 0; slot < STEP_ROWS; slot++) {
            int index = page * STEP_ROWS + slot;
            if (index >= shownSteps.size()) {
                break;
            }
            String step = shownSteps.get(index);
            boolean ticked = editing.steps.contains(step);
            EditLine owner = ticked ? null : ownerOf(step);
            String text = (ticked ? "\u2611 " : "\u2610 ") + step + (owner != null ? " (" + owner.name + ")" : "");
            graphics.drawString(font, trimmed(text, RIGHT_W), x + RIGHT_X, y + STEP_FIRST_ROW + slot * STEP_ROW_HEIGHT,
                ticked ? TEXT : HINT, false);
        }
        if (shownSteps.isEmpty()) {
            graphics.drawString(font, Component.translatable("create_modular_assembly.book.no_steps"), x + RIGHT_X,
                y + STEP_FIRST_ROW, HINT, false);
        }
    }

    private void label(GuiGraphics graphics, String key, int x, int y) {
        graphics.drawString(font, Component.translatable(key), x, y, HINT, false);
    }

    /** One example line: a grey label and the address it becomes. */
    private void example(GuiGraphics graphics, String key, String address, int x, int y) {
        Component label = Component.translatable(key);
        int labelWidth = FIELD_X - LEFT_X;
        graphics.drawString(font, label, x, y, HINT, false);
        graphics.drawString(font, trimmed(address, LEFT_W - labelWidth), x + labelWidth, y, TEXT, false);
    }

    /** Text cut to a width, ending in "..." when it was cut. */
    private String trimmed(String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    private static void underline(GuiGraphics graphics, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 1, LINE);
    }

    @Override
    public void removed() {
        BookTable edited = edited();
        if (!edited.equals(original.cleaned())) {
            PacketDistributor.sendToServer(new BookPayloads.UpdateBook(id, edited));
        }
        if (armLine != 0 && edited.line(armLine) != null) {
            // After the book itself, so a line just added exists on the server when the book is armed.
            PacketDistributor.sendToServer(new BookPayloads.ArmBook(id, armLine));
        }
        super.removed();
    }
}
