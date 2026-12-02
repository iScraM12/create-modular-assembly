// Create: Modular Assembly - the Ponder scenes.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingBehaviour.Mode;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.box.PackageStyles;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlock;
import io.github.iscram12.modularassembly.registry.MAItems;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The texts given here are what Ponder shows in its editing mode; in the game they come from the lang file
 * ({@code tools/ponder/lang.py} copies them there in order: header, text_1, text_2, ...).
 */
public final class MAPonderScenes {
    private MAPonderScenes() {
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static ItemStack box(String address, ItemStack... contents) {
        ItemStack box = PackageItem.containing(List.of(contents));
        PackageItem.addAddress(box, address);
        return box;
    }

    private static void packOut(CreateSceneBuilder scene, BlockPos pos, ItemStack box) {
        scene.world().modifyBlockEntity(pos, PackagerBlockEntity.class, be -> {
            be.animationTicks = PackagerBlockEntity.CYCLE;
            be.animationInward = false;
            be.heldBox = box;
        });
    }

    private static void unpack(CreateSceneBuilder scene, BlockPos pos, ItemStack box) {
        scene.world().modifyBlockEntity(pos, PackagerBlockEntity.class, be -> {
            be.animationTicks = PackagerBlockEntity.CYCLE;
            be.animationInward = true;
            be.previouslyUnwrapped = box;
        });
    }

    private static void clear(CreateSceneBuilder scene, BlockPos pos) {
        scene.world().modifyBlockEntity(pos, PackagerBlockEntity.class, be -> be.heldBox = ItemStack.EMPTY);
    }

    /** An incomplete Sturdy Sheet, as it looks before a press step. */
    private static ItemStack sheet(int step, float progress) {
        ItemStack stack = item("create:unprocessed_obsidian_sheet");
        stack.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssemblyRecipe.SequencedAssembly(
            ResourceLocation.parse("create:sequenced_assembly/sturdy_sheet"), step, progress));
        return stack;
    }

    public static void station(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("station", "Setting up a station");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        BlockPos depot = util.grid().at(3, 1, 3);
        BlockPos press = util.grid().at(3, 3, 3);
        BlockPos packager = util.grid().at(4, 1, 3);
        BlockPos frogport = util.grid().at(4, 2, 3);
        clear(scene, packager);
        scene.idle(5);

        scene.world().showSection(util.select().position(depot), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 3, 3, 3, 3, 4), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(130)
            .text("A station does one step of a sequenced assembly: a Depot with Create's machine for that step above it")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(depot, Direction.WEST));
        scene.idle(140);

        scene.world().showSection(util.select().position(packager), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(100)
            .text("Place an Assembly Packager against the Depot, facing away from it")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 50)
            .rightClick()
            .withItem(AllBlocks.MECHANICAL_PRESS.asStack());
        scene.idle(10);
        scene.overlay().showText(170)
            .text("Click it with what the step uses: the item a Deployer deploys, a filled bucket for a Spout, or the machine itself for a step without an ingredient, like pressing")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(180);
        scene.overlay().showText(130)
            .text("The station takes that step's address, here press. Its screen, opened with an empty hand, lists every step too")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(140);

        scene.world().showSection(util.select().position(frogport), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(110)
            .text("A Frogport on top takes the address by itself and catches every package sent there")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(frogport, Direction.NORTH));
        scene.idle(120);

        ItemStack before = sheet(1, 1 / 3f);
        unpack(scene, packager, box("press", before));
        scene.idle(10);
        scene.world().createItemOnBeltLike(depot, Direction.EAST, before);
        scene.overlay().showText(130)
            .text("When the Depot is free, the packager unpacks a package and leaves the item there while the machine works on it")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(depot));
        scene.idle(30);
        Vec3 depotTop = util.vector().topOf(depot);
        scene.world().modifyBlockEntity(press, MechanicalPressBlockEntity.class,
            be -> be.getPressingBehaviour().start(Mode.BELT));
        scene.idle(30);
        scene.world().modifyBlockEntity(press, MechanicalPressBlockEntity.class,
            be -> be.getPressingBehaviour().makePressingParticleEffect(depotTop, before));
        scene.world().removeItemsFromBelt(depot);
        ItemStack done = item("create:sturdy_sheet");
        scene.world().createItemOnBeltLike(depot, Direction.UP, done);
        scene.idle(80);

        scene.world().removeItemsFromBelt(depot);
        packOut(scene, packager, box("output/sturdy_sheet", done));
        scene.overlay().showText(120)
            .text("Then it packs the item, addressed to the station of its next step, and the Frogport sends it off")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(130);
        clear(scene, packager);
        scene.overlay().showText(130)
            .text("Finished items go to output/<item> and failed ones to scrap/<item>. A Frogport set to output/* collects them all")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(frogport, Direction.NORTH));
        scene.idle(140);
        scene.overlay().showText(150)
            .text("A batch from a start station arrives in one package: the station puts its items on the Depot one at a time and sends them on together")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(depot));
        scene.idle(160);
    }

    public static void startStation(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("start_station", "Starting an assembly line");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        BlockPos chest = util.grid().at(2, 1, 3);
        BlockPos packager = util.grid().at(3, 1, 3);
        BlockPos frogport = util.grid().at(3, 2, 3);
        BlockPos lever = util.grid().at(3, 1, 2);
        clear(scene, packager);
        scene.idle(5);

        scene.world().showSection(util.select().position(chest), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(packager), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(110)
            .text("In front of a chest or vault with base items, an Assembly Packager can start a recipe")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(120);

        scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
            .text("Click it with an empty hand and pick the recipe in its screen, under the play button")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(120);

        scene.world().showSection(util.select().position(frogport), Direction.DOWN);
        scene.idle(10);
        ItemStack sheets = item("create:golden_sheet").copyWithCount(4);
        packOut(scene, packager, box("deploy/cogwheel", sheets));
        scene.overlay().showText(130)
            .text("It sends base items to the recipe's first step, about one package a second. Its Frogport needs no address")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(frogport, Direction.NORTH));
        scene.idle(140);
        clear(scene, packager);
        scene.overlay().showText(170)
            .text("The package button beside the recipes sets the batch size: up to 9 base items per package. Every station works through the whole batch before sending it on")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(180);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever).add(util.select().position(packager)));
        scene.world().modifyBlock(packager, state -> state.setValue(AssemblyPackagerBlock.RUNNING, false), false);
        scene.effects().indicateRedstone(lever);
        scene.overlay().showText(110)
            .text("A redstone signal pauses it, for example from a Threshold Switch at your output storage")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(lever));
        scene.idle(120);
        scene.world().toggleRedstonePower(util.select().position(lever).add(util.select().position(packager)));
        scene.world().modifyBlock(packager, state -> state.setValue(AssemblyPackagerBlock.RUNNING, true), false);
        scene.idle(10);

        scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 60)
            .withItem(new ItemStack(Items.IRON_NUGGET));
        scene.overlay().showText(160)
            .text("Some steps take one of several items, like the Train Track's iron or zinc nuggets. The button under the batch size picks which one the recipe uses")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(170);
    }

    public static void addressBook(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("address_book", "Naming a factory with the Address Book");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        int[] columns = {2, 4, 6};
        ItemStack[] tools = {AllBlocks.COGWHEEL.asStack(), AllBlocks.LARGE_COGWHEEL.asStack(),
            new ItemStack(Items.IRON_NUGGET)};
        for (int i = 0; i < columns.length; i++) {
            ItemStack tool = tools[i];
            Selection deployer = util.select().position(columns[i], 3, 2);
            scene.world().modifyBlockEntityNBT(deployer, DeployerBlockEntity.class,
                nbt -> nbt.put("HeldItem", tool.saveOptional(scene.world().getHolderLookupProvider())));
            clear(scene, util.grid().at(columns[i], 1, 3));
        }
        scene.idle(5);
        for (int x : columns) {
            scene.world().showSection(util.select().fromTo(x, 1, 2, x, 3, 3), Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(10);
        BlockPos first = util.grid().at(2, 1, 3);
        scene.overlay().showText(80)
            .text("Every station gets its address automatically. An Address Book names them for a whole factory instead")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(first, Direction.SOUTH));
        scene.idle(90);

        ItemStack book = MAItems.ADDRESS_BOOK.asStack();
        for (int x : columns) {
            BlockPos packager = util.grid().at(x, 1, 3);
            scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 20).rightClick().withItem(book);
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, packager,
                new net.minecraft.world.phys.AABB(packager), 20);
            scene.idle(25);
        }
        scene.overlay().showText(80)
            .text("Click packagers with the book to link them; it is not used up. Sneak-click to unlink one")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(util.grid().at(4, 1, 3), Direction.SOUTH));
        scene.idle(90);

        scene.overlay().showText(100)
            .text("Use the book in your hand to set a prefix and suffix, rename whole step types or single steps, and name where finished items, scrap and everything else go")
            .attachKeyFrame()
            .independent(40);
        scene.idle(110);

        BlockPos firstPort = util.grid().at(2, 2, 3);
        scene.overlay().showText(100)
            .text("With the prefix north/ and deploy renamed to dep, this station becomes north/dep/cogwheel. Its Frogport follows, and so do the packages sent to it")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(firstPort, Direction.SOUTH));
        scene.idle(110);
    }
}
