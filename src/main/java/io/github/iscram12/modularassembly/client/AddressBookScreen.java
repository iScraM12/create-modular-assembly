// Create: Modular Assembly - the Address Book's editor.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Edits one Address Book on Create's clipboard background: its name, the prefix and suffix every address gets (the
 * simple mode), and renames of single steps. Every step address the game's recipes use is listed with a box for its
 * new name; an empty box keeps the automatic name. The book is sent to the server when the screen closes.
 */
public class AddressBookScreen extends AbstractSimiScreen {
    private static final int TEXT = 0x311A00;
    private static final int HINT = 0x8D7F6B;
    private static final int ROWS = 5;
    private static final int ROW_HEIGHT = 22;
    private static final int FIRST_ROW = 104;
    private static final int LEFT = 44;
    private static final int RIGHT = 212;

    private final UUID id;
    private final BookTable original;
    private final List<String> steps = new ArrayList<>();
    private final Map<String, String> renames = new HashMap<>();
    private String name;
    private String prefix;
    private String suffix;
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
        this.renames.putAll(table.renames());
    }

    @Override
    protected void init() {
        setWindowSize(256, 256);
        super.init();
        clearWidgets();
        collectSteps();

        int x = guiLeft;
        int y = guiTop;
        EditBox nameBox = box(x + LEFT, y + 34, RIGHT - LEFT, name, BookTable.MAX_NAME);
        nameBox.setResponder(value -> name = value);
        EditBox prefixBox = box(x + 90, y + 52, RIGHT - 90, prefix, BookTable.MAX_AFFIX);
        prefixBox.setResponder(value -> prefix = value);
        EditBox suffixBox = box(x + 90, y + 64, RIGHT - 90, suffix, BookTable.MAX_AFFIX);
        suffixBox.setResponder(value -> suffix = value);

        forward = new PageButton(x + 176, y + 229, true, button -> changePage(1), true);
        backward = new PageButton(x + 53, y + 229, false, button -> changePage(-1), true);
        addRenderableWidget(forward);
        addRenderableWidget(backward);

        IconButton close = new IconButton(x + 234, y + 175, AllIcons.I_CONFIRM);
        close.withCallback(this::onClose);
        addRenderableWidget(close);

        buildRows();
    }

    private EditBox box(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(new NoShadowFontWrapper(font), x, y, width, 10, Component.empty());
        box.setBordered(false);
        box.setMaxLength(maxLength);
        box.setTextColor(TEXT);
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    /** Every step address the loaded recipes use, in automatic form, sorted. */
    private void collectSteps() {
        steps.clear();
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(minecraft.level.getRecipeManager())) {
            for (SequencedRecipe<?> step : holder.value().getSequence()) {
                sorted.add(Addresses.AUTOMATIC.stepAddress(StepNamers.name(step)));
            }
        }
        // Renames of steps no recipe uses any more stay listed, so they can be cleared.
        sorted.addAll(renames.keySet());
        steps.addAll(sorted);
    }

    private int pages() {
        return Math.max(1, (steps.size() + ROWS - 1) / ROWS);
    }

    private void changePage(int delta) {
        page = Math.max(0, Math.min(pages() - 1, page + delta));
        buildRows();
    }

    private void buildRows() {
        rowBoxes.forEach(this::removeWidget);
        rowBoxes.clear();
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= steps.size()) {
                break;
            }
            String step = steps.get(index);
            EditBox box = box(guiLeft + LEFT + 8, guiTop + FIRST_ROW + row * ROW_HEIGHT + 10, RIGHT - LEFT - 8,
                renames.getOrDefault(step, ""), BookTable.MAX_ADDRESS);
            box.setResponder(value -> {
                if (value.isBlank()) {
                    renames.remove(step);
                } else {
                    renames.put(step, value);
                }
            });
            rowBoxes.add(box);
        }
        forward.visible = page < pages() - 1;
        backward.visible = page > 0;
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = guiLeft;
        int y = guiTop;
        AllGuiTextures.CLIPBOARD.render(graphics, x, y);
        graphics.drawString(font, Component.translatable("book.pageIndicator", page + 1, pages()), x + 150, y + 9,
            0x43ffffff, false);

        underline(graphics, x + LEFT, y + 44, RIGHT - LEFT);
        graphics.drawString(font, Component.translatable("create_modular_assembly.book.prefix"), x + LEFT, y + 52,
            HINT, false);
        underline(graphics, x + 90, y + 61, RIGHT - 90);
        graphics.drawString(font, Component.translatable("create_modular_assembly.book.suffix"), x + LEFT, y + 64,
            HINT, false);
        underline(graphics, x + 90, y + 73, RIGHT - 90);

        String example = BookTable.clean(prefix, BookTable.MAX_AFFIX) + "deploy/cogwheel"
            + BookTable.clean(suffix, BookTable.MAX_AFFIX);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("create_modular_assembly.book.example",
            example).getString(), RIGHT - LEFT), x + LEFT, y + 78, HINT, false);
        graphics.drawString(font, Component.translatable("create_modular_assembly.book.renames"), x + LEFT, y + 92,
            TEXT, false);

        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= steps.size()) {
                break;
            }
            int rowY = y + FIRST_ROW + row * ROW_HEIGHT;
            graphics.drawString(font, font.plainSubstrByWidth(steps.get(index) + " →", RIGHT - LEFT), x + LEFT,
                rowY, HINT, false);
            underline(graphics, x + LEFT + 8, rowY + 19, RIGHT - LEFT - 8);
        }
        if (steps.isEmpty()) {
            graphics.drawString(font, Component.translatable("create_modular_assembly.book.no_steps"), x + LEFT,
                y + FIRST_ROW, HINT, false);
        }
    }

    private static void underline(GuiGraphics graphics, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 1, 0x40311A00);
    }

    @Override
    public void removed() {
        BookTable edited = new BookTable(name, prefix, suffix, renames).cleaned();
        if (!edited.equals(original.cleaned())) {
            PacketDistributor.sendToServer(new BookPayloads.UpdateBook(id, edited));
        }
        super.removed();
    }
}
