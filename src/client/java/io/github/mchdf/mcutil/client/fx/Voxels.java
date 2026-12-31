package io.github.mchdf.mcutil.client.fx;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Something built out of the game's blocks that is nowhere in the world: a grid of its own, from which {@link #mesh} takes the
 * sides that can be seen. What it is made into may be of any size and turned any way.
 */
public final class Voxels {
	/** Decides which block goes to a place, null for none. */
	public interface Fill {
		@Nullable BlockState at(int x, int y, int z);
	}

	/** Grass and leaves are grey in their pictures. */
	private static final int LEAVES = 0x6FA24C;
	private static final Direction[] SIDES = Direction.values();
	/** How bright a corner is with this many blocks around it. */
	private static final float[] CORNERS = {1, .78f, .62f, .48f};
	private final Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>();
	private final Map<BlockState, Float> shining = new HashMap<>();
	private final Map<BlockState, Integer> dyed = new HashMap<>();

	/** Puts a block there, or takes it away. */
	public Voxels set(int x, int y, int z, @Nullable BlockState block) {
		if (block == null) {
			blocks.remove(BlockPos.asLong(x, y, z));
		} else {
			blocks.put(BlockPos.asLong(x, y, z), block);
		}
		return this;
	}

	public @Nullable BlockState get(int x, int y, int z) {
		return blocks.get(BlockPos.asLong(x, y, z));
	}

	/** Fills a box, both corners included. */
	public Voxels box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState block) {
		return box(x0, y0, z0, x1, y1, z1, (x, y, z) -> block);
	}

	/** The same with a block for each place; where {@code fill} says null, everything stays as it is. */
	public Voxels box(int x0, int y0, int z0, int x1, int y1, int z1, Fill fill) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					BlockState block = fill.at(x, y, z);
					if (block != null) {
						set(x, y, z, block);
					}
				}
			}
		}
		return this;
	}

	/** Takes everything out of a box. */
	public Voxels clear(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, null);
				}
			}
		}
		return this;
	}

	/** Something round, as wide as {@code wide} from its middle to its side at the first end and {@code end} at the other: trunks, branches, ribs. */
	public Voxels limb(double x0, double y0, double z0, double x1, double y1, double z1, double wide, double end, Fill fill) {
		double r = Math.max(wide, end);
		double dx = x1 - x0;
		double dy = y1 - y0;
		double dz = z1 - z0;
		double length = Math.max(1e-6, dx * dx + dy * dy + dz * dz);
		return box((int) Math.floor(Math.min(x0, x1) - r), (int) Math.floor(Math.min(y0, y1) - r), (int) Math.floor(Math.min(z0, z1) - r),
				(int) Math.ceil(Math.max(x0, x1) + r), (int) Math.ceil(Math.max(y0, y1) + r), (int) Math.ceil(Math.max(z0, z1) + r), (x, y, z) -> {
					double u = Maths.clamp(((x - x0) * dx + (y - y0) * dy + (z - z0) * dz) / length);
					double away = Math.sqrt(Math.pow(x - x0 - dx * u, 2) + Math.pow(y - y0 - dy * u, 2) + Math.pow(z - z0 - dz * u, 2));
					return away <= Maths.lerp(wide, end, u) ? fill.at(x, y, z) : null;
				});
	}

	/** Lets every block of this kind shine by itself, 1 being as bright as its picture, even if it does not in the game. */
	public Voxels shine(BlockState block, double k) {
		shining.put(block, (float) k);
		return this;
	}

	/** Lays a colour over every block of this kind, as over leaves. */
	public Voxels dye(BlockState block, int rgb) {
		dyed.put(block, rgb);
		return this;
	}

	public boolean isEmpty() {
		return blocks.isEmpty();
	}

	private boolean solid(int x, int y, int z) {
		BlockState block = get(x, y, z);
		return block != null && block.isSolidRender();
	}

	/** Takes the sides that can be seen, the corner of the block at 0, 0, 0 being the zero. May be called from any thread. */
	public Mesh mesh() {
		BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
		FloatArrayList at = new FloatArrayList();
		FloatArrayList uv = new FloatArrayList();
		FloatArrayList shade = new FloatArrayList();
		FloatArrayList normals = new FloatArrayList();
		FloatArrayList glow = new FloatArrayList();
		IntArrayList tints = new IntArrayList();
		RandomSource random = RandomSource.create();
		List<BlockStateModelPart> parts = new ArrayList<>();
		for (Long2ObjectMap.Entry<BlockState> entry : blocks.long2ObjectEntrySet()) {
			int x = BlockPos.getX(entry.getLongKey());
			int y = BlockPos.getY(entry.getLongKey());
			int z = BlockPos.getZ(entry.getLongKey());
			BlockState block = entry.getValue();
			parts.clear();
			random.setSeed(block.getSeed(new BlockPos(x, y, z)));
			models.get(block).collectParts(random, parts);
			for (BlockStateModelPart part : parts) {
				for (int side = 0; side <= SIDES.length; side++) {
					Direction way = side == SIDES.length ? null : SIDES[side];
					if (way != null && solid(x + way.getStepX(), y + way.getStepY(), z + way.getStepZ())) {
						continue;
					}
					for (BakedQuad quad : part.getQuads(way)) {
						for (int i = 0; i < 4; i++) {
							Vector3fc p = quad.position(i);
							at.add(x + p.x());
							at.add(y + p.y());
							at.add(z + p.z());
							long packed = quad.packedUV(i);
							uv.add(UVPair.unpackU(packed));
							uv.add(UVPair.unpackV(packed));
							shade.add(way == null ? 1 : corner(x, y, z, way, p));
						}
						Vector3fc n = quad.direction().getUnitVec3f();
						normals.add(n.x());
						normals.add(n.y());
						normals.add(n.z());
						glow.add(shining.getOrDefault(block, Math.max(block.getLightEmission(), quad.materialInfo().lightEmission()) / 15f));
						tints.add((int) dyed.getOrDefault(block, quad.materialInfo().isTinted() ? LEAVES : 0xFFFFFF));
					}
				}
			}
		}
		return new Mesh(at.toFloatArray(), uv.toFloatArray(), shade.toFloatArray(), normals.toFloatArray(), glow.toFloatArray(), tints.toIntArray());
	}

	/** Blocks that stand around the corner of a side darken it. */
	private float corner(int x, int y, int z, Direction way, Vector3fc p) {
		int nx = x + way.getStepX();
		int ny = y + way.getStepY();
		int nz = z + way.getStepZ();
		int dx = p.x() < .5 ? -1 : 1;
		int dy = p.y() < .5 ? -1 : 1;
		int dz = p.z() < .5 ? -1 : 1;
		boolean a;
		boolean b;
		boolean c;
		switch (way.getAxis()) {
			case X -> {
				a = solid(nx, ny + dy, nz);
				b = solid(nx, ny, nz + dz);
				c = solid(nx, ny + dy, nz + dz);
			}
			case Y -> {
				a = solid(nx + dx, ny, nz);
				b = solid(nx, ny, nz + dz);
				c = solid(nx + dx, ny, nz + dz);
			}
			default -> {
				a = solid(nx + dx, ny, nz);
				b = solid(nx, ny + dy, nz);
				c = solid(nx + dx, ny + dy, nz);
			}
		}
		return CORNERS[a && b ? 3 : (a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0)];
	}
}
