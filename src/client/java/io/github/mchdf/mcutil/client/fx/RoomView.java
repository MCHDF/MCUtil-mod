package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Has the game's own renderers draw a {@link Room} into a picture of its own, seen by the same eyes as the world. */
final class RoomView {
	private final Minecraft client = Minecraft.getInstance();
	private final SubmitNodeStorage storage = new SubmitNodeStorage();
	private final ProjectionMatrixBuffer projection = new ProjectionMatrixBuffer("effect room");

	/** To be called when the game has none of its own pictures under way. */
	void paint(Room room, Sight sight, GpuBufferSlice fog, Targets.Target color, Targets.Target depth) {
		room.mesh().submit(storage, sight.at);
		submitThings(room, sight);
		submitBeings(room, sight);
		GpuBufferSlice fogBefore = RenderSystem.getShaderFog();
		RenderSystem.backupProjectionMatrix();
		RenderSystem.setProjectionMatrix(projection.getBuffer(sight.projection), ProjectionType.PERSPECTIVE);
		RenderSystem.setShaderFog(fog);
		RenderSystem.getModelViewStack().pushMatrix().mul(sight.camera.viewRotationMatrix);
		client.gameRenderer.lighting().setupFor(Lighting.Entry.LEVEL);
		try (FeatureRenderDispatcher.PreparedFrame frame = client.gameRenderer.featureRenderDispatcher().prepareFrame(storage);
				RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Effect room", color.view(), Optional.empty(),
						depth.view(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			FeatureRenderDispatcher.renderAllFeatures(pass, frame);
		} finally {
			RenderSystem.getModelViewStack().popMatrix();
			RenderSystem.restoreProjectionMatrix();
			RenderSystem.setShaderFog(fogBefore);
		}
	}

	void close() {
		projection.close();
	}

	private void submitThings(Room room, Sight sight) {
		for (BlockEntity thing : room.mesh().things) {
			if (!thing.isRemoved()) {
				submit(thing, sight);
			}
		}
	}

	private <E extends BlockEntity> void submit(E thing, Sight sight) {
		BlockEntityRenderDispatcher dispatcher = client.getBlockEntityRenderDispatcher();
		var renderer = dispatcher.getRenderer(thing);
		if (renderer == null) {
			return;
		}
		BlockEntityRenderState state = dispatcher.tryExtractRenderState(thing, client.getDeltaTracker().getGameTimeDeltaPartialTick(true), null,
				renderer.shouldRenderOffScreen());
		if (state != null) {
			BlockPos pos = state.blockPos;
			PoseStack stack = new PoseStack();
			stack.translate(pos.getX() - sight.at.x, pos.getY() - sight.at.y, pos.getZ() - sight.at.z);
			dispatcher.submit(state, stack, storage, sight.camera);
		}
	}

	private void submitBeings(Room room, Sight sight) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (room.box().isInside(entity.blockPosition())) {
				Models.submit(entity, null, null, sight.camera, storage);
			}
		}
		for (Room.Guest guest : room.guests) {
			Models.submit(guest.who(), guest.feet(), guest.pose(), sight.camera, storage);
		}
	}
}
