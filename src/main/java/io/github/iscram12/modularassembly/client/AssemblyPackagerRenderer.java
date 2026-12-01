// Create: Modular Assembly - draws the Assembly Packager's moving parts when Flywheel is not drawing them.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Create's Packager parts (hatch, tray, the box on the tray) plus the rose-quartz lens in the closed hatch, lit while
 * the station runs. With Flywheel active, {@link AssemblyPackagerVisual} draws the hatch, tray and lens and this only
 * draws the box.
 */
public class AssemblyPackagerRenderer extends SmartBlockEntityRenderer<AssemblyPackagerBlockEntity> {
    /** How far the hatch sits out of the block's centre, as in Create. */
    static final float HATCH_OFFSET = 0.49999f;

    public AssemblyPackagerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(AssemblyPackagerBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(PackagerBlock.FACING).getOpposite();
        float trayOffset = be.getTrayOffset(partialTicks);

        if (!VisualizationManager.supportsVisualization(be.getLevel())) {
            onHatch(CachedBuffers.partial(PackagerRenderer.getHatchModel(be), state), facing)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
            if (!PackagerRenderer.isHatchOpen(be)) {
                boolean lit = be.isRunning();
                onHatch(CachedBuffers.partial(lit ? MAPartialModels.LENS_LIT : MAPartialModels.LENS, state), facing)
                    .light(lit ? LightTexture.FULL_BRIGHT : light)
                    .renderInto(ms, buffer.getBuffer(RenderType.solid()));
            }
            CachedBuffers.partial(PackagerRenderer.getTrayModel(state), state)
                .translate(Vec3.atLowerCornerOf(facing.getNormal()).scale(trayOffset))
                .rotateYCenteredDegrees(facing.toYRot())
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
        }

        ItemStack box = be.getRenderedBox();
        if (box.isEmpty()) {
            return;
        }
        ms.pushPose();
        TransformStack.of(ms)
            .translate(Vec3.atLowerCornerOf(facing.getNormal()).scale(trayOffset))
            .translate(0.5f, 0.5f, 0.5f)
            .rotateYDegrees(facing.toYRot())
            .translate(0f, 0.125f, 0f)
            .scale(1.49f, 1.49f, 1.49f);
        Minecraft.getInstance().getItemRenderer().renderStatic(null, box, ItemDisplayContext.FIXED, false, ms, buffer,
            be.getLevel(), light, overlay, 0);
        ms.popPose();
    }

    /** Moves a hatch part (the hatch or the lens) to the hatch's place on the block's open side. */
    private static SuperByteBuffer onHatch(SuperByteBuffer part, Direction facing) {
        return part.translate(Vec3.atLowerCornerOf(facing.getNormal()).scale(HATCH_OFFSET))
            .rotateYCenteredDegrees(AngleHelper.horizontalAngle(facing))
            .rotateXCenteredDegrees(AngleHelper.verticalAngle(facing));
    }
}
