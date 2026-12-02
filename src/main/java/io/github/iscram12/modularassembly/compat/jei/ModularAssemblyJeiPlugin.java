// Create: Modular Assembly - JEI support for the Assembly Packager's screen.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.compat.jei;

import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.client.AssemblyPackagerScreen;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.gui.handlers.IScreenHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Only JEI loads this class, so the mod runs without JEI. It gives the station screen JEI's item list beside it, lets
 * an item dragged from that list onto a station's screen pick the step it is used in, and makes JEI's recipe (R) and
 * uses (U) keys work on the items the screen shows.
 */
@JeiPlugin
public class ModularAssemblyJeiPlugin implements IModPlugin {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(AssemblyPackagerScreen.class, new ScreenHandler());
        registration.addGhostIngredientHandler(AssemblyPackagerScreen.class, new DropHandler());
    }

    private record Properties(int guiLeft, int guiTop, int guiXSize, int guiYSize, int screenWidth, int screenHeight)
        implements IGuiProperties {
        @Override
        public Class<? extends Screen> screenClass() {
            return AssemblyPackagerScreen.class;
        }
    }

    private static final class ScreenHandler implements IScreenHandler<AssemblyPackagerScreen> {
        @Override
        public IGuiProperties apply(AssemblyPackagerScreen screen) {
            return new Properties(screen.left(), screen.top(), screen.windowWidth(), screen.windowHeight(),
                screen.width, screen.height);
        }

        @Override
        public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
            IClickableIngredientFactory factory, AssemblyPackagerScreen screen, double mouseX, double mouseY) {
            AssemblyPackagerScreen.ShownItem shown = screen.itemAt(mouseX, mouseY);
            if (shown == null || shown.stack().isEmpty()) {
                return Optional.empty();
            }
            return factory.createBuilder(shown.stack()).buildWithArea(shown.x(), shown.y(), 16, 16);
        }
    }

    /** Items, and fluids as their bucket, dropped anywhere on a station's screen. */
    private static final class DropHandler implements IGhostIngredientHandler<AssemblyPackagerScreen> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(AssemblyPackagerScreen screen, ITypedIngredient<I> ingredient,
                                                   boolean doStart) {
            if (!screen.picksStep() || standIn(ingredient).isEmpty()) {
                return List.of();
            }
            Rect2i area = new Rect2i(screen.left(), screen.top(), screen.windowWidth(), screen.windowHeight());
            return List.of(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I dropped) {
                    screen.dropItem(standIn(ingredient));
                }
            });
        }

        @Override
        public void onComplete() {
        }

        /** The item a dropped ingredient stands for: the item itself, or a filled bucket for a fluid. */
        private static ItemStack standIn(ITypedIngredient<?> ingredient) {
            Optional<ItemStack> item = ingredient.getItemStack();
            if (item.isPresent()) {
                return item.get();
            }
            if (ingredient.getIngredient() instanceof FluidStack fluid && !fluid.isEmpty()
                && fluid.getFluid().getBucket() != Items.AIR) {
                return new ItemStack(fluid.getFluid().getBucket());
            }
            return ItemStack.EMPTY;
        }
    }
}
