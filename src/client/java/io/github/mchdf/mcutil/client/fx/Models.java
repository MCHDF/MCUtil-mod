package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The shapes of mobs and players as the game draws them in this picture, with their armour and what they hold. The
 * game's own renderers are asked to submit them a second time, into a storage nobody draws.
 */
final class Models {
	/** Takes in the corners of a shape, four for each side, relative to the camera. */
	interface Corners {
		void add(double x, double y, double z, double nx, double ny, double nz);
	}

	private final Minecraft client = Minecraft.getInstance();
	private final SubmitNodeStorage storage = new SubmitNodeStorage();
	private final QuadInstance quad = new QuadInstance();
	private final Map<Integer, List<SubmitNode>> seen = new HashMap<>();

	void clear() {
		seen.clear();
	}

	/**
	 * Gives the corners of an entity's shape, if it is there: its body with what it holds, and what it wears over the
	 * body. With {@code feet} it is drawn somewhere else, after {@code pose} has changed how it stands.
	 */
	void trace(int id, @Nullable Vec3 feet, @Nullable Consumer<LivingEntityRenderState> pose, CameraRenderState camera, Corners body, Corners worn,
			BooleanSupplier room) {
		Entity entity = client.level.getEntity(id);
		if (entity == null) {
			return;
		}
		List<SubmitNode> parts = feet == null ? seen.computeIfAbsent(id, key -> submit(entity, null, null, camera)) : submit(entity, feet, pose, camera);
		VertexConsumer corners = new Collector(body, room);
		VertexConsumer wornCorners = new Collector(worn, room);
		Model<?> own = client.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?, ?> living ? living.getModel() : null;
		PoseStack stack = new PoseStack();
		Set<Model<?>> drawn = new HashSet<>();
		for (SubmitNode part : parts) {
			if (part instanceof ModelFeatureRenderer.Submit<?> model && drawn.add(model.model())) {
				stack.last().set(model.pose());
				draw(model, stack, own == null || own == model.model() ? corners : wornCorners);
			} else if (part instanceof ItemFeatureRenderer.Submit item) {
				for (BakedQuad side : item.quads()) {
					corners.putBakedQuad(item.pose(), side, quad);
				}
			}
		}
	}

	private static <S> void draw(ModelFeatureRenderer.Submit<S> part, PoseStack stack, VertexConsumer to) {
		part.model().setupAnim(part.state());
		part.model().renderToBuffer(stack, to, part.lightCoords(), part.overlayCoords(), -1);
	}

	private List<SubmitNode> submit(Entity entity, @Nullable Vec3 feet, @Nullable Consumer<LivingEntityRenderState> pose, CameraRenderState camera) {
		EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
		EntityRenderState state = dispatcher.extractEntity(entity, client.getDeltaTracker().getGameTimeDeltaPartialTick(!client.level.tickRateManager().isEntityFrozen(entity)));
		if (feet != null) {
			state.x = feet.x;
			state.y = feet.y;
			state.z = feet.z;
		}
		if (pose != null && state instanceof LivingEntityRenderState living) {
			pose.accept(living);
		}
		dispatcher.submit(state, camera, state.x - camera.pos.x, state.y - camera.pos.y, state.z - camera.pos.z, new PoseStack(), storage);
		List<SubmitNode> parts = new ArrayList<>();
		storage.drainPhases(phase -> phase.sortInto((part, ordered) -> parts.add(part)));
		return parts;
	}

	/** Passes on the places and normals of corners and leaves out the rest. */
	private static final class Collector implements VertexConsumer {
		private final Corners out;
		private final BooleanSupplier room;
		private float x;
		private float y;
		private float z;
		private int corner;
		private boolean open;

		private Collector(Corners out, BooleanSupplier room) {
			this.out = out;
			this.room = room;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			this.x = x;
			this.y = y;
			this.z = z;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float nx, float ny, float nz) {
			if (corner++ % 4 == 0) {
				open = room.getAsBoolean();
			}
			if (open) {
				out.add(x, y, z, nx, ny, nz);
			}
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}
	}
}
