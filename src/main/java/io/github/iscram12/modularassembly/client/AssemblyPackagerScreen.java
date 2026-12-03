// Create: Modular Assembly - the Assembly Packager's screen.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.content.logistics.box.PackageStyles;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.address.RecipeKeys;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.naming.StepNameTable;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.StepTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.iscram12.modularassembly.network.ConfigurePackagerPayload;
import io.github.iscram12.modularassembly.network.StepsForItemPayloads;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.gui.widget.AbstractSimiWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.locale.Language;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Picks what an Assembly Packager does: the step a station serves, or the recipe a start station starts. Its brass
 * background is our own ({@code textures/gui/assembly_packager.png}, painted by {@code tools/textures/paint_screen.py},
 * AI-made), laid out like Create's Frogport window so Create's buttons and icons fit. The choice is sent to the server
 * when the screen closes, as Create's screens do.
 */
public class AssemblyPackagerScreen extends AbstractSimiScreen {
    private static final int COLUMNS = 9;
    private static final int ROWS = 2;
    private static final int SLOT = 18;
    /** Where the first slot of Create's Frogport grid sits in its background texture. */
    private static final int GRID_X = 26;
    private static final int GRID_Y = 8;
    private static final int TEXT_COLOR = 0x3D3C48;
    private static final int TOOLTIP_WIDTH = 220;
    /** The width of the block drawn right of the window (scaled 4x, 6 pixels away). */
    private static final int BLOCK_ICON_SPACE = 74;

    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "textures/gui/assembly_packager.png");

    private record Entry(String key, ItemStack icon, List<Component> tooltip) {
    }

    /** A part of the screen texture. */
    private record Sprite(int u, int v, int getWidth, int getHeight) {
        void render(GuiGraphics graphics, int x, int y) {
            graphics.blit(TEXTURE, x, y, u, v, getWidth, getHeight);
        }
    }

    private final AssemblyPackagerBlockEntity be;
    private final Sprite header = new Sprite(0, 0, 214, 17);
    private final Sprite background = new Sprite(0, 24, 220, 82);
    private final Sprite itemButton = new Sprite(0, 112, 18, 18);
    private final Sprite itemButtonHovered = new Sprite(18, 112, 18, 18);
    /**
     * Where the start station's settings sit in the body: right of the grid, one under the other. The batch size
     * button comes first, then the ingredient choice button.
     */
    private static final int CHOICE_X = 191;
    private static final int CHOICE_Y = 8;
    private static final int MAX_CHOICE_GROUPS = 1;
    private final ItemStack blockIcon;
    private final ItemStack packageIcon = PackageStyles.getDefaultBox();

    private final List<Entry> recipes = new ArrayList<>();
    private final List<Entry> steps = new ArrayList<>();
    private String station;
    @Nullable
    private ResourceLocation start;
    /** The ingredient choices for the start recipe (Track: {@code nuggets_zinc}), sent with every base item. */
    private List<String> chosen;
    /** How many base items a start station sends per package. */
    private int batchSize;
    /** Whether a start station waits for full batches (the button left of the grid). */
    private boolean fullBatches;
    private boolean startMode;
    private int scrollRow;

    private IconButton stationButton;
    private IconButton startButton;
    private IconButton fullButton;
    private IconButton sendNowButton;
    /** A short message in place of the status line, after an item was dropped from JEI; shown until this time. */
    private Component notice = Component.empty();
    private long noticeUntil;

    public AssemblyPackagerScreen(AssemblyPackagerBlockEntity be) {
        super(Component.translatable("create_modular_assembly.screen.title"));
        this.be = be;
        this.blockIcon = new ItemStack(be.getBlockState().getBlock().asItem());
        this.station = be.getStationAddress();
        this.start = be.getStartRecipe();
        this.chosen = new ArrayList<>(be.getStartChoices());
        this.batchSize = be.getBatchSize();
        this.fullBatches = be.isFullBatches();
        this.startMode = start != null;
    }

    @Override
    protected void init() {
        setWindowSize(background.getWidth(), background.getHeight() + header.getHeight());
        super.init();
        clearWidgets();
        buildEntries();

        int x = guiLeft;
        int y = guiTop + header.getHeight();
        int buttonY = y + background.getHeight() - 24;

        stationButton = new IconButton(x + 8, buttonY, AllIcons.I_TARGET);
        stationButton.withCallback(() -> setMode(false));
        stationButton.setToolTip(Component.translatable("create_modular_assembly.screen.mode_station"));
        stationButton.getToolTip().add(hint("create_modular_assembly.screen.mode_station_hint"));
        addRenderableWidget(stationButton);

        startButton = new IconButton(x + 26, buttonY, AllIcons.I_PLAY);
        startButton.withCallback(() -> setMode(true));
        startButton.setToolTip(Component.translatable("create_modular_assembly.screen.mode_start"));
        startButton.getToolTip().add(hint("create_modular_assembly.screen.mode_start_hint"));
        addRenderableWidget(startButton);

        // Left of the grid, as the batch size button is right of it: full batches only, and send the rest now.
        fullButton = new IconButton(x + 5, y + GRID_Y, AllIcons.I_PARTIAL_REQUESTS);
        fullButton.withCallback(() -> {
            fullBatches = !fullBatches;
            updateBatchButtons();
        });
        addRenderableWidget(fullButton);

        sendNowButton = new IconButton(x + 5, y + GRID_Y + SLOT + 2, AllIcons.I_SEND_ONLY);
        sendNowButton.withCallback(this::sendNow);
        sendNowButton.setToolTip(Component.translatable("create_modular_assembly.screen.send_now"));
        sendNowButton.getToolTip().add(hint("create_modular_assembly.screen.send_now_hint"));
        addRenderableWidget(sendNowButton);

        IconButton confirmButton = new IconButton(x + background.getWidth() - 33, buttonY, AllIcons.I_CONFIRM);
        confirmButton.withCallback(this::onClose);
        addRenderableWidget(confirmButton);

        setMode(startMode);
    }

    private static Component hint(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    private void setMode(boolean start) {
        startMode = start;
        scrollRow = 0;
        stationButton.green = !start;
        startButton.green = start;
        updateBatchButtons();
    }

    private void updateBatchButtons() {
        fullButton.visible = startMode;
        fullButton.setIcon(fullBatches ? AllIcons.I_FULL_REQUESTS : AllIcons.I_PARTIAL_REQUESTS);
        fullButton.green = fullBatches;
        fullButton.getToolTip().clear();
        String key = fullBatches ? "create_modular_assembly.screen.full_batches_on"
            : "create_modular_assembly.screen.full_batches_off";
        fullButton.getToolTip().add(Component.translatable(key));
        fullButton.getToolTip().add(hint(key + "_hint"));
        sendNowButton.visible = startMode && fullBatches;
    }

    /** Applies the screen's choice now and asks the start station to send the base items it has, batch full or not. */
    private void sendNow() {
        if (start == null) {
            return;
        }
        PacketDistributor.sendToServer(new ConfigurePackagerPayload(be.getBlockPos(), "", Optional.of(start),
            List.copyOf(chosen), batchSize, fullBatches, true));
    }

    // Entries

    private void buildEntries() {
        recipes.clear();
        steps.clear();
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        RecipeManager recipeManager = minecraft.level.getRecipeManager();
        HolderLookup.Provider registries = minecraft.level.registryAccess();
        // Steps are kept by their automatic address (what the station stores) and shown as this packager's book names them.
        AddressResolver resolver = be.resolver();
        int headerColor = AbstractSimiWidget.HEADER_RGB.getRGB();

        Map<String, ItemStack> stepIcons = new TreeMap<>();
        Map<String, Set<String>> stepUsers = new TreeMap<>();
        // For the book's per-recipe addresses: each key's step (its first choice's automatic address) and recipe.
        Map<String, String> keySteps = new java.util.HashMap<>();
        Map<String, String> keyRecipes = new java.util.HashMap<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipeManager)) {
            SequencedAssemblyRecipe recipe = holder.value();
            ItemStack result = recipe.getResultItem(registries);
            List<String> addresses = new ArrayList<>();
            List<SequencedRecipe<?>> recipeSteps = recipe.getSequence();
            for (int index = 0; index < recipeSteps.size(); index++) {
                SequencedRecipe<?> step = recipeSteps.get(index);
                List<String> alternatives = new ArrayList<>();
                // Names as the server gives them; a step that offers a choice (Track: iron or zinc nuggets) has a
                // station address for each.
                for (StepNameTable.Entry choice : StepNameTable.clientChoices(holder.id(), index, step)) {
                    String automatic = Addresses.AUTOMATIC.stepAddress(choice.key());
                    alternatives.add(resolver.fromAutomatic(automatic));
                    ItemStack icon = choice.iconStack();
                    stepIcons.computeIfAbsent(automatic, a -> !icon.isEmpty() ? icon
                        : stepIcon(step, choice.key().ingredient() == null));
                    stepUsers.computeIfAbsent(automatic, a -> new LinkedHashSet<>()).add(result.getHoverName().getString());
                    keySteps.putIfAbsent(RecipeKeys.key(holder.id(), index), automatic);
                    keyRecipes.putIfAbsent(RecipeKeys.key(holder.id(), index), result.getHoverName().getString());
                }
                addresses.add(String.join(" | ", alternatives));
            }
            String sequence = String.join(" > ", addresses);
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(result.getHoverName().copy().withStyle(Style.EMPTY.withColor(headerColor)));
            tooltip.add(Component.translatable(recipe.getLoops() == 1 ? "create_modular_assembly.screen.steps_one"
                : "create_modular_assembly.screen.steps", sequence, recipe.getLoops()).withStyle(ChatFormatting.GRAY));
            recipes.add(new Entry(holder.id().toString(), result, tooltip));
        }
        for (Map.Entry<String, ItemStack> step : stepIcons.entrySet()) {
            List<Component> tooltip = new ArrayList<>();
            String shown = resolver.fromAutomatic(step.getKey());
            tooltip.add(Component.literal(shown).withStyle(Style.EMPTY.withColor(headerColor)));
            if (!shown.equals(step.getKey())) {
                tooltip.add(Component.translatable("create_modular_assembly.screen.automatic", step.getKey())
                    .withStyle(ChatFormatting.DARK_GRAY));
            }
            tooltip.add(Component.translatable("create_modular_assembly.screen.used_by",
                String.join(", ", stepUsers.get(step.getKey()))).withStyle(ChatFormatting.GRAY));
            steps.add(new Entry(step.getKey(), step.getValue(), tooltip));
        }
        BookTable book = be.bookTable();
        if (book != null) {
            for (Map.Entry<String, String> own : book.recipeRenames().entrySet()) {
                String step = keySteps.get(own.getKey());
                if (step == null) {
                    continue;
                }
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal(resolver.fromAutomatic(own.getKey()))
                    .withStyle(Style.EMPTY.withColor(headerColor)));
                tooltip.add(Component.translatable("create_modular_assembly.screen.recipe_own", step,
                    keyRecipes.get(own.getKey())).withStyle(ChatFormatting.GRAY));
                steps.add(new Entry(own.getKey(), stepIcons.getOrDefault(step, ItemStack.EMPTY), tooltip));
            }
        }
    }

    /** An item that stands for a step: what it uses, a bucket of the fluid it fills, or the machine that does it. */
    private static ItemStack stepIcon(SequencedRecipe<?> step, boolean noIngredientWord) {
        IAssemblyRecipe assembly = step.getAsAssemblyRecipe();
        StepTypes.Definition definition = StepTypes.get(
            BuiltInRegistries.RECIPE_TYPE.getKey(step.getRecipe().getType()));
        if (definition != null && definition.machine().isPresent()
            && (!definition.ingredient() || noIngredientWord)) {
            return new ItemStack(BuiltInRegistries.ITEM.get(definition.machine().get()));
        }
        List<Ingredient> items = new ArrayList<>();
        assembly.addAssemblyIngredients(items);
        for (Ingredient ingredient : items) {
            if (ingredient != null && !ingredient.isEmpty() && ingredient.getItems().length > 0) {
                return ingredient.getItems()[0].copyWithCount(1);
            }
        }
        List<SizedFluidIngredient> fluids = new ArrayList<>();
        assembly.addAssemblyFluidIngredients(fluids);
        for (SizedFluidIngredient ingredient : fluids) {
            for (FluidStack fluid : ingredient.getFluids()) {
                Item bucket = fluid.getFluid().getBucket();
                if (bucket != Items.AIR) {
                    return new ItemStack(bucket);
                }
            }
        }
        Set<ItemLike> machines = new LinkedHashSet<>();
        assembly.addRequiredMachines(machines);
        for (ItemLike machine : machines) {
            return new ItemStack(machine);
        }
        return new ItemStack(Items.PAPER);
    }

    private List<Entry> entries() {
        return startMode ? recipes : steps;
    }

    private int maxScroll() {
        int rows = (entries().size() + COLUMNS - 1) / COLUMNS;
        return Math.max(0, rows - ROWS);
    }

    @Nullable
    private Entry entryAt(double mouseX, double mouseY) {
        int gridLeft = guiLeft + GRID_X;
        int gridTop = guiTop + header.getHeight() + GRID_Y;
        if (mouseX < gridLeft || mouseY < gridTop) {
            return null;
        }
        int column = (int) ((mouseX - gridLeft) / SLOT);
        int row = (int) ((mouseY - gridTop) / SLOT);
        if (column >= COLUMNS || row >= ROWS) {
            return null;
        }
        int index = (row + scrollRow) * COLUMNS + column;
        List<Entry> entries = entries();
        return index < entries.size() ? entries.get(index) : null;
    }

    private boolean isSelected(Entry entry) {
        return startMode ? start != null && entry.key().equals(start.toString()) : entry.key().equals(station);
    }

    private void select(Entry entry) {
        if (startMode) {
            start = isSelected(entry) ? null : ResourceLocation.tryParse(entry.key());
        } else {
            station = isSelected(entry) ? "" : entry.key();
            start = null;
        }
    }

    // Input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 0 || button == 1) && onBatchButton(mouseX, mouseY)) {
            // Left click for more, right click for fewer, wrapping around.
            batchSize = button == 0 ? batchSize % AssemblyPackagerBlockEntity.MAX_BATCH + 1
                : (batchSize + AssemblyPackagerBlockEntity.MAX_BATCH - 2) % AssemblyPackagerBlockEntity.MAX_BATCH + 1;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        int group = button == 0 ? choiceGroupAt(mouseX, mouseY) : -1;
        if (group >= 0) {
            cycleChoice(choiceGroups().get(group));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        Entry entry = button == 0 ? entryAt(mouseX, mouseY) : null;
        if (entry != null) {
            select(entry);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && onBatchButton(mouseX, mouseY)) {
            batchSize = Math.max(1, Math.min(AssemblyPackagerBlockEntity.MAX_BATCH, batchSize + (int) Math.signum(scrollY)));
            return true;
        }
        if (maxScroll() > 0 && scrollY != 0) {
            scrollRow = Math.max(0, Math.min(maxScroll(), scrollRow - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // Rendering

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = guiLeft;
        int y = guiTop + header.getHeight();
        header.render(graphics, x, guiTop);
        background.render(graphics, x, y);

        Component title = selectionTitle();
        graphics.drawString(font, title, x + header.getWidth() / 2 - font.width(title) / 2, guiTop + 5, TEXT_COLOR,
            false);

        List<Entry> entries = entries();
        Entry hovered = entryAt(mouseX, mouseY);
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int index = (row + scrollRow) * COLUMNS + column;
                if (index >= entries.size()) {
                    break;
                }
                Entry entry = entries.get(index);
                int slotX = x + GRID_X + column * SLOT;
                int slotY = y + GRID_Y + row * SLOT;
                if (isSelected(entry)) {
                    graphics.fill(slotX + 1, slotY + 1, slotX + 17, slotY + 17, 0xA0E3A53A);
                } else if (entry == hovered) {
                    graphics.fill(slotX + 1, slotY + 1, slotX + 17, slotY + 17, 0x60FFFFFF);
                }
                graphics.renderItem(entry.icon(), slotX + 1, slotY + 1);
            }
        }
        if (maxScroll() > 0) {
            String page = (scrollRow + 1) + "/" + (maxScroll() + 1);
            graphics.drawString(font, page, x + GRID_X + COLUMNS * SLOT - font.width(page), y + GRID_Y + ROWS * SLOT + 2,
                0xFFFFFF, false);
        }
        boolean batchHovered = onBatchButton(mouseX, mouseY);
        if (startMode) {
            int buttonX = x + CHOICE_X;
            int buttonY = y + CHOICE_Y;
            (batchHovered ? itemButtonHovered : itemButton).render(graphics, buttonX, buttonY);
            graphics.renderItem(packageIcon, buttonX + 1, buttonY + 1);
            graphics.renderItemDecorations(font, packageIcon, buttonX + 1, buttonY + 1, String.valueOf(batchSize));
        }
        List<List<StepNameTable.Entry>> groups = choiceGroups();
        int hoveredGroup = choiceGroupAt(mouseX, mouseY);
        for (int i = 0; i < groups.size(); i++) {
            int buttonX = x + CHOICE_X;
            int buttonY = y + CHOICE_Y + (i + 1) * (SLOT + 2);
            (i == hoveredGroup ? itemButtonHovered : itemButton).render(graphics, buttonX, buttonY);
            graphics.renderItem(choiceIcon(chosenIn(groups.get(i))), buttonX + 1, buttonY + 1);
        }

        // The status line: what the packager is doing now, as the server last reported it.
        int textLeft = x + 48;
        int textWidth = background.getWidth() - 33 - 4 - 48;
        Component statusLine = System.currentTimeMillis() < noticeUntil ? notice : be.getStatus();
        String status = statusLine.getString();
        FormattedText trimmed = font.substrByWidth(FormattedText.of(status), textWidth);
        graphics.drawString(font, Language.getInstance().getVisualOrder(trimmed), textLeft,
            y + background.getHeight() - 18, TEXT_COLOR, false);

        GuiGameElement.of(blockIcon).<GuiGameElement.GuiRenderBuilder>at(x + background.getWidth() + 6,
            y + background.getHeight() - 56, -200).scale(4).render(graphics);

        if (batchHovered) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable("create_modular_assembly.screen.batch", batchSize)
                .withStyle(Style.EMPTY.withColor(AbstractSimiWidget.HEADER_RGB.getRGB())));
            tooltip.add(hint("create_modular_assembly.screen.batch_hint"));
            renderWrapped(graphics, tooltip, mouseX, mouseY);
        } else if (hoveredGroup >= 0) {
            List<StepNameTable.Entry> group = groups.get(hoveredGroup);
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable("create_modular_assembly.screen.choice",
                choiceIcon(chosenIn(group)).getHoverName()).withStyle(Style.EMPTY.withColor(AbstractSimiWidget.HEADER_RGB.getRGB())));
            List<String> names = group.stream().map(choice -> choiceIcon(choice).getHoverName().getString()).toList();
            tooltip.add(hint("create_modular_assembly.screen.choice_hint").copy().append(String.join(", ", names)));
            renderWrapped(graphics, tooltip, mouseX, mouseY);
        } else if (hovered != null) {
            List<Component> tooltip = new ArrayList<>(hovered.tooltip());
            tooltip.add(hint(isSelected(hovered) ? "create_modular_assembly.screen.click_clear"
                : startMode ? "create_modular_assembly.screen.click_start"
                : "create_modular_assembly.screen.click_station"));
            renderWrapped(graphics, tooltip, mouseX, mouseY);
        } else if (mouseX >= textLeft && mouseX < textLeft + textWidth && mouseY >= y + background.getHeight() - 22
            && mouseY < y + background.getHeight() - 6 && font.width(status) > textWidth) {
            renderWrapped(graphics, List.of(statusLine), mouseX, mouseY);
        }
    }

    private Component selectionTitle() {
        if (start != null) {
            for (Entry entry : recipes) {
                if (entry.key().equals(start.toString())) {
                    return Component.translatable("create_modular_assembly.role.start", entry.icon().getHoverName());
                }
            }
            return Component.translatable("create_modular_assembly.role.start", start.toString());
        }
        if (!station.isEmpty()) {
            return Component.translatable("create_modular_assembly.role.station", be.resolver().fromAutomatic(station));
        }
        return title;
    }

    // Recipe viewers (JEI)

    /** The window on screen, so a recipe viewer can place its item list beside it. */
    public int left() {
        return guiLeft;
    }

    public int top() {
        return guiTop;
    }

    /** Includes the block drawn right of the window, so a recipe viewer's item list does not cover it. */
    public int windowWidth() {
        return windowWidth + BLOCK_ICON_SPACE;
    }

    public int windowHeight() {
        return windowHeight;
    }

    /** Whether the screen picks a station's step (not a start recipe); only then does it take dropped items. */
    public boolean picksStep() {
        return !startMode;
    }

    /**
     * The item drawn under the mouse (a grid entry or a choice button) and its area as x, y, width, height, so a
     * recipe viewer can show its recipes and uses; null when there is none.
     */
    @Nullable
    public ShownItem itemAt(double mouseX, double mouseY) {
        int y = guiTop + header.getHeight();
        Entry entry = entryAt(mouseX, mouseY);
        if (entry != null) {
            int column = (int) ((mouseX - guiLeft - GRID_X) / SLOT);
            int row = (int) ((mouseY - y - GRID_Y) / SLOT);
            return new ShownItem(entry.icon(), guiLeft + GRID_X + column * SLOT + 1, y + GRID_Y + row * SLOT + 1);
        }
        int group = choiceGroupAt(mouseX, mouseY);
        if (group >= 0) {
            return new ShownItem(choiceIcon(chosenIn(choiceGroups().get(group))), guiLeft + CHOICE_X + 1,
                y + CHOICE_Y + (group + 1) * (SLOT + 2) + 1);
        }
        return null;
    }

    /** An item drawn on the screen, 16 by 16 pixels at x, y. */
    public record ShownItem(ItemStack stack, int x, int y) {
    }

    /** An item dropped from a recipe viewer: the server says which steps it stands for ({@link #onStepsForItem}). */
    public void dropItem(ItemStack stack) {
        if (!stack.isEmpty()) {
            PacketDistributor.sendToServer(new StepsForItemPayloads.Request(stack.copyWithCount(1)));
        }
    }

    /**
     * Picks the step for a dropped item, as clicking the packager with it does: the first step it stands for, or the
     * next one when the station already has one of them.
     */
    public void onStepsForItem(ItemStack item, List<String> addresses) {
        if (addresses.isEmpty()) {
            showNotice(Component.translatable("create_modular_assembly.station.no_step", item.getHoverName())
                .withStyle(ChatFormatting.RED));
            return;
        }
        int index = (addresses.indexOf(station) + 1) % addresses.size();
        station = addresses.get(index);
        start = null;
        setMode(false);
        int position = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).key().equals(station)) {
                position = i;
            }
        }
        if (position >= 0) {
            scrollRow = Math.max(0, Math.min(maxScroll(), position / COLUMNS));
        }
        String shown = be.resolver().fromAutomatic(station);
        showNotice(addresses.size() > 1
            ? Component.translatable("create_modular_assembly.screen.dropped_choice", shown, index + 1, addresses.size())
            : Component.translatable("create_modular_assembly.screen.dropped", shown));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void showNotice(Component text) {
        notice = text;
        noticeUntil = System.currentTimeMillis() + 3000;
    }

    // Ingredient choices of the start recipe

    /** The steps of the picked start recipe that offer a choice, one group per distinct set of choices. */
    private List<List<StepNameTable.Entry>> choiceGroups() {
        if (!startMode || start == null || minecraft == null || minecraft.level == null) {
            return List.of();
        }
        if (!(minecraft.level.getRecipeManager().byKey(start).map(RecipeHolder::value).orElse(null)
            instanceof SequencedAssemblyRecipe recipe)) {
            return List.of();
        }
        Map<List<String>, List<StepNameTable.Entry>> groups = new LinkedHashMap<>();
        for (int index = 0; index < recipe.getSequence().size(); index++) {
            List<StepNameTable.Entry> choices = StepNameTable.clientChoices(start, index, recipe.getSequence().get(index));
            if (choices.size() > 1) {
                groups.putIfAbsent(choices.stream().map(choice -> choice.key().ingredient()).toList(), choices);
            }
        }
        return groups.values().stream().limit(MAX_CHOICE_GROUPS).toList();
    }

    /** The batch size button: the first place right of the grid, in start mode. */
    private boolean onBatchButton(double mouseX, double mouseY) {
        int left = guiLeft + CHOICE_X;
        int top = guiTop + header.getHeight() + CHOICE_Y;
        return startMode && mouseX >= left && mouseX < left + SLOT && mouseY >= top && mouseY < top + SLOT;
    }

    private int choiceGroupAt(double mouseX, double mouseY) {
        int left = guiLeft + CHOICE_X;
        // The choice buttons start below the batch size button.
        int top = guiTop + header.getHeight() + CHOICE_Y + SLOT + 2;
        if (mouseX < left || mouseX >= left + SLOT || mouseY < top) {
            return -1;
        }
        int index = (int) ((mouseY - top) / (SLOT + 2));
        boolean onButton = (mouseY - top) % (SLOT + 2) < SLOT;
        return onButton && index < choiceGroups().size() ? index : -1;
    }

    private StepNameTable.Entry chosenIn(List<StepNameTable.Entry> group) {
        for (StepNameTable.Entry choice : group) {
            if (choice.pickedIn(chosen)) {
                return choice;
            }
        }
        return group.getFirst();
    }

    private void cycleChoice(List<StepNameTable.Entry> group) {
        int next = (group.indexOf(chosenIn(group)) + 1) % group.size();
        group.forEach(choice -> chosen.remove(choice.key().ingredient()));
        chosen.add(group.get(next).key().ingredient());
    }

    private static ItemStack choiceIcon(StepNameTable.Entry choice) {
        ItemStack icon = choice.iconStack();
        return icon.isEmpty() ? new ItemStack(Items.BARRIER) : icon;
    }

    private void renderWrapped(GuiGraphics graphics, List<Component> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(font.split(line, TOOLTIP_WIDTH));
        }
        graphics.renderTooltip(font, wrapped, mouseX, mouseY);
    }

    @Override
    public void removed() {
        if (!Objects.equals(station, be.getStationAddress()) || !Objects.equals(start, be.getStartRecipe())
            || !chosen.equals(be.getStartChoices()) || batchSize != be.getBatchSize()
            || fullBatches != be.isFullBatches()) {
            PacketDistributor.sendToServer(new ConfigurePackagerPayload(be.getBlockPos(), start != null ? "" : station,
                Optional.ofNullable(start), List.copyOf(chosen), batchSize, fullBatches, false));
        }
        super.removed();
    }
}
