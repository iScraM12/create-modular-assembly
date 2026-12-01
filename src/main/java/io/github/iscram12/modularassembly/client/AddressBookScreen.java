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
import io.github.iscram12.modularassembly.book.AddressText;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepNameTable;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Edits one Address Book, drawn as an open book (our own texture, {@code textures/gui/address_book.png}, painted by
 * {@code tools/textures/paint_book_screen.py}, AI-made). The left page holds the book's name, the prefix and suffix
 * every address gets, where finished items, scrap and other items go, and examples of the result. The right page
 * renames: first whole step types ({@code deploy -> dep} for every Deployer step), then single steps; an empty box
 * keeps the name, and its grey hint shows what the address is now. The book is sent to the server when it closes.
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

    /** One rename on the right page: a whole step type, or a single step address. */
    private record Row(String key, boolean word) {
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

        buildRows();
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
            for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(minecraft.level.getRecipeManager())) {
                List<SequencedRecipe<?>> sequence = holder.value().getSequence();
                for (int index = 0; index < sequence.size(); index++) {
                    for (StepNameTable.Entry choice : StepNameTable.clientChoices(holder.id(), index, sequence.get(index))) {
                        stepWords.add(choice.key().step());
                        stepAddresses.add(Addresses.AUTOMATIC.stepAddress(choice.key()));
                    }
                }
            }
        }
        stepWords.forEach(word -> rows.add(new Row(word, true)));
        stepAddresses.forEach(address -> rows.add(new Row(address, false)));
    }

    private int pages() {
        return Math.max(1, (rows.size() + ROWS - 1) / ROWS);
    }

    private void changePage(int delta) {
        page = Math.max(0, Math.min(pages() - 1, page + delta));
        buildRows();
    }

    private void buildRows() {
        rowBoxes.forEach(this::removeWidget);
        rowBoxes.clear();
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
        }
        forward.visible = page < pages() - 1;
        backward.visible = page > 0;
    }

    /** The book as edited so far, cleaned as the server will clean it. */
    private BookTable edited() {
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, unknown).cleaned();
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

        // Right page: renames, each with the address it gives now as the box's hint.
        graphics.drawString(font, Component.translatable("create_modular_assembly.book.renames"), x + RIGHT_X, y + 12,
            TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("create_modular_assembly.book.renames_hint").getString(), RIGHT_W), x + RIGHT_X,
            y + 22, HINT, false);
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
        String pageText = (page + 1) + "/" + pages();
        graphics.drawString(font, pageText, x + RIGHT_X + 33 - font.width(pageText) / 2, y + HEIGHT - 23, HINT, false);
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
        super.removed();
    }
}
