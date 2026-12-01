// Create: Modular Assembly - Flywheel visual of the Assembly Packager's moving parts.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerRenderer;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.function.Consumer;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Create's Packager hatch and tray, plus the rose-quartz lens in the closed hatch. The lens is drawn at full
 * brightness while the station runs ({@link AssemblyPackagerBlockEntity#isRunning()}) and hidden while the iris is
 * open.
 */
public class AssemblyPackagerVisual extends AbstractBlockEntityVisual<AssemblyPackagerBlockEntity>
    implements SimpleDynamicVisual {
    private final TransformedInstance hatch;
    private final TransformedInstance tray;
    private final TransformedInstance lens;
    private PartialModel hatchModel;
    private PartialModel lensModel;
    private boolean lensShown;
    private float trayOffset = Float.NaN;

    public AssemblyPackagerVisual(VisualizationContext context, AssemblyPackagerBlockEntity be, float partialTick) {
        super(context, be, partialTick);
        hatchModel = PackagerRenderer.getHatchModel(be);
        hatch = instance(hatchModel);
        tray = instance(PackagerRenderer.getTrayModel(blockState));
        lensModel = lensModel();
        lens = instance(lensModel);
        placeOnHatch(hatch);
        lensShown = !PackagerRenderer.isHatchOpen(be);
        showLens(lensShown);
        lightLens();
        animate(partialTick);
    }

    private TransformedInstance instance(PartialModel model) {
        return instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(model)).createInstance();
    }

    private PartialModel lensModel() {
        return blockEntity.isRunning() ? MAPartialModels.LENS_LIT : MAPartialModels.LENS;
    }

    private Direction facing() {
        return blockState.getValue(PackagerBlock.FACING).getOpposite();
    }

    private void placeOnHatch(TransformedInstance part) {
        Direction facing = facing();
        part.setIdentityTransform()
            .translate(getVisualPosition())
            .translate(Vec3.atLowerCornerOf(facing.getNormal()).scale(AssemblyPackagerRenderer.HATCH_OFFSET))
            .rotateYCenteredDegrees(AngleHelper.horizontalAngle(facing))
            .rotateXCenteredDegrees(AngleHelper.verticalAngle(facing))
            .setChanged();
    }

    private void showLens(boolean shown) {
        if (shown) {
            placeOnHatch(lens);
        } else {
            lens.setZeroTransform().setChanged();
        }
    }

    private void lightLens() {
        if (lensModel == MAPartialModels.LENS_LIT) {
            lens.light(LightTexture.FULL_BRIGHT).setChanged();
        } else {
            relight(lens);
        }
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        animate(context.partialTick());
    }

    private void animate(float partialTick) {
        PartialModel newHatch = PackagerRenderer.getHatchModel(blockEntity);
        if (newHatch != hatchModel) {
            instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(newHatch)).stealInstance(hatch);
            hatchModel = newHatch;
        }
        boolean shown = !PackagerRenderer.isHatchOpen(blockEntity);
        if (shown != lensShown) {
            showLens(shown);
            lensShown = shown;
        }
        PartialModel newLens = lensModel();
        if (newLens != lensModel) {
            instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(newLens)).stealInstance(lens);
            lensModel = newLens;
            lightLens();
        }
        float offset = blockEntity.getTrayOffset(partialTick);
        if (offset != trayOffset) {
            Direction facing = facing();
            tray.setIdentityTransform()
                .translate(getVisualPosition())
                .translate(Vec3.atLowerCornerOf(facing.getNormal()).scale(offset))
                .rotateYCenteredDegrees(facing.toYRot())
                .setChanged();
            trayOffset = offset;
        }
    }

    @Override
    public void updateLight(float partialTick) {
        relight(hatch, tray);
        lightLens();
    }

    @Override
    protected void _delete() {
        hatch.delete();
        tray.delete();
        lens.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
    }
}
