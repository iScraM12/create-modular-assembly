// Create: Modular Assembly - the Assembly Packager's screen.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.StepTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.iscram12.modularassembly.network.ConfigurePackagerPayload;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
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
    private final ItemStack blockIcon;

    private final List<Entry> recipes = new ArrayList<>();
    private final List<Entry> steps = new ArrayList<>();
    private String station;
    @Nullable
    private ResourceLocation start;
    private boolean startMode;
    private int scrollRow;

    private IconButton stationButton;
    private IconButton startButton;

    public AssemblyPackagerScreen(AssemblyPackagerBlockEntity be) {
        super(Component.translatable("create_modular_assembly.screen.title"));
        this.be = be;
        this.blockIcon = new ItemStack(be.getBlockState().getBlock().asItem());
        this.station = be.getStationAddress();
        this.start = be.getStartRecipe();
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
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipeManager)) {
            SequencedAssemblyRecipe recipe = holder.value();
            ItemStack result = recipe.getResultItem(registries);
            List<String> addresses = new ArrayList<>();
            for (SequencedRecipe<?> step : recipe.getSequence()) {
                String automatic = Addresses.AUTOMATIC.stepAddress(StepNamers.name(step));
                addresses.add(resolver.fromAutomatic(automatic));
                stepIcons.computeIfAbsent(automatic, a -> stepIcon(step));
                stepUsers.computeIfAbsent(automatic, a -> new LinkedHashSet<>()).add(result.getHoverName().getString());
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
    }

    /** An item that stands for a step: what it uses, a bucket of the fluid it fills, or the machine that does it. */
    private static ItemStack stepIcon(SequencedRecipe<?> step) {
        IAssemblyRecipe assembly = step.getAsAssemblyRecipe();
        StepTypes.Definition definition = StepTypes.get(
            BuiltInRegistries.RECIPE_TYPE.getKey(step.getRecipe().getType()));
        if (definition != null && definition.machine().isPresent()
            && (!definition.ingredient() || StepNamers.name(step).ingredient() == null)) {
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
            graphics.drawString(font, page, x + GRID_X + COLUMNS * SLOT + 4, y + GRID_Y + 13, 0xFFFFFF, false);
        }

        // The status line: what the packager is doing now, as the server last reported it.
        int textLeft = x + 48;
        int textWidth = background.getWidth() - 33 - 4 - 48;
        String status = be.getStatus().getString();
        FormattedText trimmed = font.substrByWidth(FormattedText.of(status), textWidth);
        graphics.drawString(font, Language.getInstance().getVisualOrder(trimmed), textLeft,
            y + background.getHeight() - 18, TEXT_COLOR, false);

        GuiGameElement.of(blockIcon).<GuiGameElement.GuiRenderBuilder>at(x + background.getWidth() + 6,
            y + background.getHeight() - 56, -200).scale(4).render(graphics);

        if (hovered != null) {
            List<Component> tooltip = new ArrayList<>(hovered.tooltip());
            tooltip.add(hint(isSelected(hovered) ? "create_modular_assembly.screen.click_clear"
                : startMode ? "create_modular_assembly.screen.click_start"
                : "create_modular_assembly.screen.click_station"));
            renderWrapped(graphics, tooltip, mouseX, mouseY);
        } else if (mouseX >= textLeft && mouseX < textLeft + textWidth && mouseY >= y + background.getHeight() - 22
            && mouseY < y + background.getHeight() - 6 && font.width(status) > textWidth) {
            renderWrapped(graphics, List.of(be.getStatus()), mouseX, mouseY);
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

    private void renderWrapped(GuiGraphics graphics, List<Component> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(font.split(line, TOOLTIP_WIDTH));
        }
        graphics.renderTooltip(font, wrapped, mouseX, mouseY);
    }

    @Override
    public void removed() {
        if (!Objects.equals(station, be.getStationAddress()) || !Objects.equals(start, be.getStartRecipe())) {
            PacketDistributor.sendToServer(new ConfigurePackagerPayload(be.getBlockPos(), start != null ? "" : station,
                Optional.ofNullable(start)));
        }
        super.removed();
    }
}
