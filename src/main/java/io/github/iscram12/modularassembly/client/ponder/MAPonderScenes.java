// Create: Modular Assembly - the Ponder scenes.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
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
        scene.overlay().showText(160)
            .text("When fewer base items are there than a batch, it sends them after a moment. The button left of the recipes makes it wait for full batches only, and Send now below it sends the rest once")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(170);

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

        scene.overlay().showText(130)
            .text("The book's Recipes tab gives one step of one recipe an address of its own, like the Precision Mechanism's Cogwheel step. Other recipes with that step keep their station")
            .attachKeyFrame()
            .independent(40);
        scene.idle(140);
    }

    /** An Incomplete Track after this many of its steps (two deploy steps, then pressing). */
    private static ItemStack track(int step) {
        ItemStack stack = item("create:incomplete_track");
        stack.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssemblyRecipe.SequencedAssembly(
            ResourceLocation.parse("create:sequenced_assembly/track"), step, step / 3f));
        return stack;
    }

    private static void sawHolds(CreateSceneBuilder scene, BlockPos saw, ItemStack stack) {
        scene.world().modifyBlockEntity(saw, SawBlockEntity.class, be -> {
            be.inventory.clear();
            if (!stack.isEmpty()) {
                be.inventory.setStackInSlot(0, stack);
            }
        });
    }

    public static void cutting(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cutting", "Cutting stations");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        BlockPos saw = util.grid().at(3, 1, 2);
        BlockPos packager = util.grid().at(4, 1, 2);
        BlockPos frogport = util.grid().at(4, 2, 2);
        BlockPos feeder = util.grid().at(2, 1, 4);
        BlockPos saw2 = util.grid().at(3, 1, 4);
        BlockPos catcher = util.grid().at(4, 1, 4);
        clear(scene, packager);
        clear(scene, feeder);
        clear(scene, catcher);
        scene.idle(5);

        scene.world().showSection(util.select().fromTo(3, 1, 1, 3, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(130)
            .text("Create's Mechanical Saw does not cut items on a Depot. A cutting station puts each item into the Saw instead")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(saw));
        scene.idle(140);

        scene.world().showSection(util.select().position(packager), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(140)
            .text("Place an Assembly Packager against the Saw, and turn the Saw so it pushes its items back into the packager")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(150);
        scene.overlay().showControls(util.vector().topOf(packager), Pointing.DOWN, 50)
            .rightClick()
            .withItem(AllBlocks.MECHANICAL_SAW.asStack());
        scene.idle(10);
        scene.world().showSection(util.select().position(frogport), Direction.DOWN);
        scene.overlay().showText(110)
            .text("Click it with a Mechanical Saw and put a Frogport on top: it is the cut station")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(120);

        ItemStack log = item("minecraft:oak_log");
        unpack(scene, packager, box("cut", log));
        scene.idle(20);
        sawHolds(scene, saw, log);
        scene.overlay().showText(110)
            .text("It puts each item of a package into the Saw...")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(saw));
        scene.idle(60);
        ItemStack cut = item("minecraft:stripped_oak_log");
        sawHolds(scene, saw, cut);
        scene.idle(50);
        sawHolds(scene, saw, ItemStack.EMPTY);
        packOut(scene, packager, box("output/stripped_oak_log", cut));
        scene.overlay().showText(110)
            .text("...catches what the Saw pushes out, and sends it on to its next step")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(packager, Direction.NORTH));
        scene.idle(120);
        clear(scene, packager);

        scene.world().showSection(util.select().fromTo(2, 1, 3, 4, 2, 4), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(150)
            .text("If the Saw pushes the other way, a second Assembly Packager there catches the items. It needs no setting, only a Frogport to send from")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(catcher, Direction.NORTH));
        scene.idle(30);
        unpack(scene, feeder, box("cut", log));
        scene.idle(20);
        sawHolds(scene, saw2, log);
        scene.idle(50);
        sawHolds(scene, saw2, cut);
        scene.idle(40);
        sawHolds(scene, saw2, ItemStack.EMPTY);
        packOut(scene, catcher, box("output/stripped_oak_log", cut));
        scene.idle(30);
        clear(scene, catcher);
        scene.overlay().showText(130)
            .text("Stations with a Depot between the Saw and the second packager, from older versions, keep working too")
            .placeNearTarget()
            .pointAt(util.vector().topOf(saw2));
        scene.idle(140);
    }

    public static void line(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("line", "Lines: several steps on one belt");
        scene.configureBasePlate(0, 0, 10);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        BlockPos entry = util.grid().at(1, 1, 4);
        BlockPos exit = util.grid().at(8, 1, 4);
        BlockPos entryPort = util.grid().at(1, 2, 4);
        BlockPos exitPort = util.grid().at(8, 2, 4);
        BlockPos deployer1 = util.grid().at(3, 3, 4);
        BlockPos deployer2 = util.grid().at(4, 3, 4);
        BlockPos press = util.grid().at(6, 3, 4);
        BlockPos beltStart = util.grid().at(2, 1, 4);
        BlockPos beltEnd = util.grid().at(7, 1, 4);
        clear(scene, entry);
        clear(scene, exit);
        for (BlockPos deployer : List.of(deployer1, deployer2)) {
            scene.world().modifyBlockEntityNBT(util.select().position(deployer), DeployerBlockEntity.class,
                nbt -> nbt.put("HeldItem", new ItemStack(Items.IRON_NUGGET).saveOptional(scene.world().getHolderLookupProvider())));
        }
        scene.idle(5);

        scene.world().showSection(util.select().fromTo(2, 1, 4, 7, 1, 5), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 3, 4, 6, 3, 5), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(150)
            .text("On a line, machines over a belt do several steps one after another. Each machine only works on items whose next step is its own")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(util.grid().at(4, 1, 4)));
        scene.idle(160);

        scene.world().showSection(util.select().fromTo(1, 1, 4, 1, 2, 4), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(110)
            .text("An Assembly Packager facing the start of the belt is the line's entry...")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(entry, Direction.NORTH));
        scene.idle(120);
        scene.world().showSection(util.select().fromTo(8, 1, 4, 8, 2, 4), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(100)
            .text("...and one where the belt ends is its exit")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(exit, Direction.NORTH));
        scene.idle(110);

        ItemStack book = MAItems.ADDRESS_BOOK.asStack();
        scene.overlay().showText(130)
            .text("In an Address Book, open the Lines tab, add a line and press its Pair button")
            .attachKeyFrame()
            .independent(20);
        scene.idle(140);
        scene.overlay().showControls(util.vector().topOf(entry), Pointing.DOWN, 40).rightClick().withItem(book);
        scene.overlay().showText(80)
            .text("Then click the entry...")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(entry, Direction.NORTH));
        scene.idle(90);
        scene.overlay().showControls(util.vector().topOf(exit), Pointing.DOWN, 40).rightClick().withItem(book);
        scene.overlay().showText(80)
            .text("...and then the exit")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(exit, Direction.NORTH));
        scene.idle(90);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, deployer1,
            new net.minecraft.world.phys.AABB(util.grid().at(2, 1, 4)).minmax(new net.minecraft.world.phys.AABB(util.grid().at(7, 3, 4))), 150);
        scene.overlay().showText(170)
            .text("The book follows the belt and ticks the steps of the machines it finds. Every station with this book now sends these steps to the line, and the entry's Frogport takes the line's name")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(entryPort, Direction.NORTH));
        scene.idle(180);
        scene.overlay().showText(150)
            .text("That counts for recipes that use two or more of the line's steps. A recipe that needs only one of them still goes to a separate station for that step")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(entryPort, Direction.NORTH));
        scene.idle(160);

        // One item round the line: deploy, deploy, press.
        unpack(scene, entry, box("tracks", track(0)));
        scene.idle(20);
        var item = scene.world().createItemOnBelt(beltStart, Direction.WEST, track(0));
        scene.overlay().showText(130)
            .text("The entry puts the items of each package on the belt and tells the exit how many to expect")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().topOf(beltStart));
        scene.idle(25);
        scene.world().stallBeltItem(item, true);
        scene.world().moveDeployer(deployer1, 1, 15);
        scene.idle(15);
        scene.world().changeBeltItemTo(item, track(1));
        scene.world().moveDeployer(deployer1, -1, 15);
        scene.idle(15);
        scene.world().stallBeltItem(item, false);
        scene.idle(30);
        scene.world().stallBeltItem(item, true);
        scene.world().moveDeployer(deployer2, 1, 15);
        scene.idle(15);
        scene.world().changeBeltItemTo(item, track(2));
        scene.world().moveDeployer(deployer2, -1, 15);
        scene.idle(15);
        scene.world().stallBeltItem(item, false);
        scene.idle(60);
        scene.world().stallBeltItem(item, true);
        scene.world().modifyBlockEntity(press, MechanicalPressBlockEntity.class,
            be -> be.getPressingBehaviour().start(Mode.BELT));
        scene.idle(30);
        ItemStack done = item("create:track");
        Vec3 pressTop = util.vector().topOf(util.grid().at(6, 1, 4));
        scene.world().modifyBlockEntity(press, MechanicalPressBlockEntity.class,
            be -> be.getPressingBehaviour().makePressingParticleEffect(pressTop, track(2)));
        scene.world().changeBeltItemTo(item, done);
        scene.idle(10);
        scene.world().stallBeltItem(item, false);
        scene.idle(30);
        scene.world().removeItemsFromBelt(beltEnd);
        packOut(scene, exit, box("output/track", done));
        scene.overlay().showText(150)
            .text("The exit catches what comes off the belt and sends each batch on by its progress: back to the line, to the station of its next step, or to output")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(exit, Direction.NORTH));
        scene.idle(160);
        clear(scene, exit);

        // The stop.
        scene.overlay().showText(170)
            .text("If an item comes off unchanged, because a Deployer holds the wrong item, a Spout the wrong fluid or a machine stands still, the exit leaves it on the belt and stops")
            .attachKeyFrame()
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(exit, Direction.NORTH));
        scene.world().createItemOnBeltLike(beltEnd, Direction.UP, track(0));
        for (int flash = 0; flash < 8; flash++) {
            boolean on = flash % 2 == 0;
            scene.world().modifyBlock(exit, state -> state.setValue(AssemblyPackagerBlock.RUNNING, on), false);
            scene.idle(10);
        }
        scene.idle(100);
        scene.overlay().showText(150)
            .text("Its status names the step that was not done, and its side lamps flash. Once a machine on the line does that step again, the line carries on by itself")
            .placeNearTarget()
            .pointAt(util.vector().blockSurface(exit, Direction.NORTH));
        for (int flash = 0; flash < 8; flash++) {
            boolean on = flash % 2 == 0;
            scene.world().modifyBlock(exit, state -> state.setValue(AssemblyPackagerBlock.RUNNING, on), false);
            scene.idle(10);
        }
        scene.world().modifyBlock(exit, state -> state.setValue(AssemblyPackagerBlock.RUNNING, true), false);
        scene.world().removeItemsFromBelt(beltEnd);
        scene.idle(90);
        scene.overlay().showText(130)
            .text("An empty Deployer or Spout does not stop the line: Create holds the item under it until it gets something")
            .placeNearTarget()
            .pointAt(util.vector().topOf(util.grid().at(3, 2, 4)));
        scene.idle(140);
    }
}
