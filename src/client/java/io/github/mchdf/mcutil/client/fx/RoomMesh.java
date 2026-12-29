package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** The blocks of a room, built as the game builds a section of its world and kept, so that they can be drawn from anywhere. */
final class RoomMesh {
	/** Blocks that are more than their model, such as chests. They move and are asked for every picture. */
	final List<BlockEntity> things = new ArrayList<>();
	private final Map<ChunkSectionLayer, Layer> layers = new EnumMap<>(ChunkSectionLayer.class);
	private final BlockPos origin;

	RoomMesh(RoomBlocks blocks) {
		Minecraft client = Minecraft.getInstance();
		BoundingBox all = blocks.all;
		origin = new BlockPos(all.minX(), all.minY(), all.minZ());
		boolean cutoutLeaves = client.options.cutoutLeaves().get();
		BlockStateModelSet models = client.getModelManager().getBlockStateModelSet();
		ModelBlockRenderer solids = new ModelBlockRenderer(client.options.ambientOcclusion().get(), true, client.getBlockColors());
		FluidRenderer fluids = new FluidRenderer(client.getModelManager().getFluidStateModelSet());
		BlockQuadOutput quads = (x, y, z, quad, light) -> layer(quad.materialInfo().layer()).at(0, 0, 0).putBlockBakedQuad(x, y, z, quad, light);
		BlockQuadOutput opaque = (x, y, z, quad, light) -> layer(ChunkSectionLayer.SOLID).at(0, 0, 0).putBlockBakedQuad(x, y, z, quad, light);
		BlockModelLighter.enableCaching();
		for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
			BlockState state = blocks.getBlockState(pos);
			BlockEntity thing = state.hasBlockEntity() ? blocks.getBlockEntity(pos) : null;
			if (thing != null) {
				things.add(thing);
			}
			int x = pos.getX() - origin.getX();
			int y = pos.getY() - origin.getY();
			int z = pos.getZ() - origin.getZ();
			if (!state.getFluidState().isEmpty()) {
				// It counts from the corner of the section the block is in.
				fluids.tesselate(blocks, pos, kind -> layer(kind).at(x - SectionPos.sectionRelative(pos.getX()), y - SectionPos.sectionRelative(pos.getY()),
						z - SectionPos.sectionRelative(pos.getZ())), state, state.getFluidState());
			}
			if (state.getRenderShape() == RenderShape.MODEL) {
				solids.tesselateBlock(ModelBlockRenderer.forceOpaque(cutoutLeaves, state) ? opaque : quads, x, y, z, blocks, pos, state, models.get(state),
						state.getSeed(pos));
			}
		}
		BlockModelLighter.clearCache();
	}

	private Layer layer(ChunkSectionLayer kind) {
		return layers.computeIfAbsent(kind, key -> new Layer());
	}

	void submit(SubmitNodeCollector out, Vec3 camera) {
		float x = (float) (origin.getX() - camera.x);
		float y = (float) (origin.getY() - camera.y);
		float z = (float) (origin.getZ() - camera.z);
		layers.forEach((kind, layer) -> out.submitCustomGeometry(new PoseStack(), type(kind), (pose, to) -> layer.draw(to, x, y, z)));
	}

	private static RenderType type(ChunkSectionLayer kind) {
		return switch (kind) {
			case SOLID -> RenderTypes.solidMovingBlock();
			case CUTOUT -> RenderTypes.cutoutMovingBlock();
			case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
		};
	}

	/** Every corner of one kind of block. */
	private static final class Layer extends VertexListener {
		/** place 3, uv 2, normal 3 */
		private static final int FLOATS = 8;
		/** colour, overlay, light */
		private static final int INTS = 3;
		private final FloatArrayList floats = new FloatArrayList();
		private final IntArrayList ints = new IntArrayList();
		private float left;
		private float below;
		private float behind;

		/** Moves what comes next by this much. */
		private Layer at(float x, float y, float z) {
			left = x;
			below = y;
			behind = z;
			return this;
		}

		@Override
		public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
			for (float f : new float[] {x + left, y + below, z + behind, u, v, nx, ny, nz}) {
				floats.add(f);
			}
			ints.add(color);
			ints.add(overlay);
			ints.add(light);
		}

		private void draw(VertexConsumer to, float x, float y, float z) {
			float[] f = floats.elements();
			int[] n = ints.elements();
			for (int i = 0, j = 0; i < floats.size(); i += FLOATS, j += INTS) {
				to.addVertex(x + f[i], y + f[i + 1], z + f[i + 2], n[j], f[i + 3], f[i + 4], n[j + 1], n[j + 2], f[i + 5], f[i + 6], f[i + 7]);
			}
		}
	}
}
