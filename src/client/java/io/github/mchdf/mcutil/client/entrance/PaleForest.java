package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Look;
import io.github.mchdf.mcutil.client.fx.Mesh;
import io.github.mchdf.mcutil.client.fx.Scenery;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.fx.Voxels;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * The forest around the room of 창백한 고목: pale oaks as thick as houses that come out of the mist on the ground and are lost
 * in the mist above, roots that arch higher than a man, and rows of trees behind them without an end. Orange eyes open between
 * the trunks. And some of the trees are never where they have been when one looks back.
 *
 * <p>The numbers are for a room of 19 by 19 blocks with the boss in its middle; {@link #x} and {@link #z} move them out of the
 * way of any other.
 */
final class PaleForest {
	/** The light of the moon, which stands low behind the boss. */
	static final Look LOOK = Look.of(new Vec3(.33, .36, -.87), 0xE6EADB, .46, 0x707B7A, 0x3A4140);

	private static final BlockState WOOD = Blocks.PALE_OAK_WOOD.defaultBlockState();
	private static final BlockState LOG = Blocks.PALE_OAK_LOG.defaultBlockState();
	private static final BlockState LYING = LOG.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
	private static final BlockState MOSS = Blocks.PALE_MOSS_BLOCK.defaultBlockState();
	private static final BlockState ASH = Blocks.DEAD_FIRE_CORAL_BLOCK.defaultBlockState();
	private static final BlockState LEAVES = Blocks.PALE_OAK_LEAVES.defaultBlockState();
	private static final BlockState HANGING = Blocks.PALE_HANGING_MOSS.defaultBlockState();
	private static final BlockState FLOWER = Blocks.OPEN_EYEBLOSSOM.defaultBlockState();
	private static final BlockState RESIN = Blocks.RESIN_BLOCK.defaultBlockState();
	private static final int PALE = 0x9DA69E;
	private static final int DARK = 0x968F8E;
	private static final double HALF = 9.5;
	/** How far out the ground is made of blocks of the usual size. */
	private static final int NEAR = 15;

	/** Trunks: where, how thick, how high. */
	private static final double[][] GIANTS = {{-16.8, -12.5, 3.0, 41}, {19.5, -15.5, 3.2, 42}, {-20.5, 6, 2.7, 40}, {20.5, 5, 2.9, 41}, {-10.5, -32, 3.0, 42}, {-15.5, 21.5, 2.8, 40},
			{14.5, 22, 2.7, 41}, {31, -30, 2.6, 42}};
	private static final double[][] CROOKED = {{8.2, -24, 13}, {-17.5, -23, 9}, {25, -20, 11}, {-14, 13, 9}, {14.5, 13.5, 10}, {1.5, 18.5, 9}, {-26, -4, 12}, {27, -5, 11}, {-3, -17.5, 7}, {-25, 16, 10},
			{25, 15, 9}};
	private static final double[][] MIDDLE = {{-24, -40}, {-9, -50}, {40, -34}, {-40, -14}, {-41, 12}, {42, 9}, {32, 34}, {-28, 38}, {4, 46}};

	/** One of those that move, and the places it goes to. */
	private static final class Walker {
		private final double[][] to;
		private int at;
		private boolean seen;
		private double turn = Double.NaN;

		private Walker(double[][] to) {
			this.to = to;
		}

		private void on() {
			at = (at + 1) % to.length;
			turn = Double.NaN;
			seen = false;
		}
	}

	private final Place place;
	private final Walker[] walkers = {
			new Walker(new double[][] {{12, -34}, {7.5, -26}, {9, -20}, {4.5, -15.5}, {-4, -24}, {15.5, -21}}),
			new Walker(new double[][] {{-28, -14}, {-23, -4}, {-15, -4.5}, {-13.5, 3}, {-22, 13}, {-27, 0}}),
			new Walker(new double[][] {{26, 14}, {18, 13}, {14.5, 0}, {15, -7}, {27, -12}, {22, 20}}),
			new Walker(new double[][] {{-5, 33}, {4, 24}, {-6, 17}, {9, 16.5}, {-1, 28}})};
	private @Nullable Mesh figure;
	private @Nullable Mesh eyes;

	PaleForest(Place place) {
		this.place = place;
	}

	private double x(double x) {
		return x + (x < 0 ? place.left + HALF : place.rightWall - HALF) * Math.min(1, Math.abs(x) / HALF);
	}

	private double z(double z) {
		return z + (z < 0 ? place.back + HALF : place.front - HALF) * Math.min(1, Math.abs(z) / HALF);
	}

	/** How far a place is outside the walls. */
	private double out(double x, double z) {
		return Math.max(Math.max(place.left - 1 - x, x - place.rightWall - 1), Math.max(place.back - 1 - z, z - place.front - 1));
	}

	/** Puts what is built with whole numbers onto the blocks of the room. */
	private static Matrix4d grid(double x, double y, double z, double size) {
		return new Matrix4d().translate(x - .5, y, z - .5).scale(size);
	}

	// ---- what stands there ----

	void build(Scenery all) {
		all.seenFrom(new Vec3(place.left, 0, place.back), new Vec3(place.rightWall, place.top, place.front));
		all.add(ground(), grid(0, 0, 0, 1));
		all.add(farGround(), grid(0, -4.2, 0, 4));
		for (int i = 0; i < GIANTS.length; i++) {
			double[] one = GIANTS[i];
			Voxels tree = new Voxels();
			giant(tree, x(one[0]), z(one[1]), one[2], one[3], i * 13 + 5, 5, i == 4 || i == 3);
			if (i == 0) {
				// Over the heads of whoever stands in the room.
				bough(tree, x(-15.5), 12, z(-11), x(5), 15.5, z(3.5), 1.35, 3);
				arch(tree, x(-17), 5, z(-10), x(-13.6), 7.4, z(-1), x(-13.4), -2, z(8.5), .92);
			} else if (i == 1) {
				bough(tree, x(18), 16, z(-14), x(-6), 20, z(4), 1.45, 17);
				arch(tree, x(17.5), 5, z(-15.5), x(11), 7.2, z(-16.5), x(4.6), -2, z(-15), .85);
			} else if (i == 3) {
				bough(tree, x(19), 13, z(5), x(1.5), 12.5, z(-7), 1.2, 29);
				arch(tree, x(20), 4, z(3), x(14.6), 5.6, z(-1.5), x(13.2), -2, z(-8), .80);
			}
			all.add(faded(tree).shine(RESIN, .42), grid(0, 0, 0, 1));
		}
		Voxels fallen = new Voxels();
		fallen(fallen);
		all.add(faded(fallen), grid(0, 0, 0, 1));
		// Finer blocks for the thin ones.
		for (int i = 0; i < CROOKED.length; i++) {
			all.add(faded(crooked(CROOKED[i][2] * 2, i * 7 + 6, i > 0)), new Matrix4d().translate(x(CROOKED[i][0]), 0, z(CROOKED[i][1])).scale(.5));
		}
		// Larger blocks farther away, and only three different trees, turned and turned again.
		Mesh[] far = new Mesh[3];
		for (int i = 0; i < far.length; i++) {
			Voxels tree = new Voxels();
			giant(tree, 0, 0, 1.45 + .2 * i, 20.5, i * 31 + 90, 3, false);
			far[i] = faded(tree).mesh();
		}
		for (int i = 0; i < MIDDLE.length; i++) {
			all.add(far[i % 3], new Matrix4d().translate(x(MIDDLE[i][0]), 0, z(MIDDLE[i][1])).rotateY(hash(i * 3.3) * TAU).scale(2));
		}
		for (int i = 0; i < 12; i++) {
			double a = (i + hash(i * 5.1) * .6) / 12 * TAU;
			double r = 58 + 22 * hash(i * 2.9);
			if (a > 2.5 && a < 3.05) {
				// Nothing large before the moon.
				continue;
			}
			all.add(far[(i + 1) % 3], new Matrix4d().translate(Math.sin(a) * r, 0, Math.cos(a) * r).rotateY(hash(i * 7.3) * TAU).scale(2.6));
		}
	}

	/** Bark nearly black against the mist, and leaves with hardly any colour left. */
	private static Voxels faded(Voxels what) {
		return what.dye(LEAVES, PALE).dye(HANGING, PALE).dye(HANGING.setValue(BlockStateProperties.TIP, false), PALE).dye(WOOD, DARK).dye(LOG, DARK).dye(LYING, DARK);
	}

	/** How high the ground lies there, in blocks: level with the room at first, then in low waves. */
	private double mound(double x, double z) {
		double wave = noise(x * .11 + z * .045 + 40) + noise(z * .13 - x * .05 + 80) - .85 + .5 * noise(x * .31 + 9) * noise(z * .33 + 5);
		return Math.max(-1, wave * 3.2) * ramp(out(x, z), 1.5, 11);
	}

	private Voxels ground() {
		Voxels ground = new Voxels();
		int x0 = (int) Math.round(place.left - 1) - NEAR;
		int x1 = (int) Math.round(place.rightWall + 1) + NEAR;
		int z0 = (int) Math.round(place.back - 1) - NEAR;
		int z1 = (int) Math.round(place.front + 1) + NEAR;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (out(x, z) < 0) {
					continue;
				}
				int high = (int) Math.round(mound(x, z)) - 1;
				double n = hash(x * 3.17 + z * 5.77);
				double vein = Math.abs(noise(x * .27 + z * .06 + 20) + noise(z * .25 - x * .05 + 60) - 1);
				ground.set(x, high, z, vein < .05 ? WOOD : n < .06 ? ASH : MOSS).set(x, high - 1, z, MOSS);
				if (n > .985 && out(x, z) > 1.5) {
					ground.set(x, high + 1, z, FLOWER);
				}
			}
		}
		return ground;
	}

	private Voxels farGround() {
		Voxels ground = new Voxels();
		for (int x = -20; x <= 20; x++) {
			for (int z = -20; z <= 20; z++) {
				if (Math.hypot(x, z) < 20 && out(x * 4 + 1.5, z * 4 + 1.5) > NEAR - 2) {
					ground.set(x, noise(x * .7 + 3) * noise(z * .7 + 30) > .55 ? 1 : 0, z, MOSS);
				}
			}
		}
		return ground;
	}

	/** Bark, with moss creeping up it from the ground. */
	private static Voxels.Fill bark(double seed) {
		return (x, y, z) -> y < 5 * noise(x * .45 + z * .38 + seed) - .5 ? MOSS : WOOD;
	}

	/** Upright and in ridges, which spread at the foot. */
	private static void trunk(Voxels to, double x0, double y0, double z0, double x1, double y1, double z1, double wide, double end, double seed) {
		double most = wide * 2.3;
		Voxels.Fill bark = bark(seed);
		to.box((int) Math.floor(Math.min(x0, x1) - most), (int) Math.floor(y0), (int) Math.floor(Math.min(z0, z1) - most),
				(int) Math.ceil(Math.max(x0, x1) + most), (int) Math.ceil(y1), (int) Math.ceil(Math.max(z0, z1) + most), (x, y, z) -> {
					double u = ramp(y, y0, y1);
					double dx = x - lerp(x0, x1, u);
					double dz = z - lerp(z0, z1, u);
					double a = Math.atan2(dx, dz);
					double foot = Math.exp(-Math.max(0, y) / (wide * .95));
					double ridge = Math.sin(a * 5 + seed + y * .05) * .5 + Math.sin(a * 8 + seed * 2.3 - y * .07) * .5;
					return Math.hypot(dx, dz) < lerp(wide, end, u) * (1 + .13 * ridge + foot * (.42 + .55 * ridge)) ? bark.at(x, y, z) : null;
				});
	}

	/** A part of a trunk or a branch, with moss on its upper side. */
	private static void limb(Voxels to, double x0, double y0, double z0, double x1, double y1, double z1, double wide, double end, double seed) {
		if (wide > .7 && Math.abs(y1 - y0) < Math.hypot(x1 - x0, z1 - z0) * 1.2) {
			to.limb(x0, y0 + .8, z0, x1, y1 + .8, z1, wide * .9, end * .9, (x, y, z) -> to.get(x, y, z) != null ? null : noise(x * .4 + z * .5 + seed) < .62 ? MOSS : null);
		}
		to.limb(x0, y0, z0, x1, y1, z1, wide, end, bark(seed));
	}

	/** A trunk that nobody could put their arms around, bent a little, with roots like walls and boughs like trees. */
	private void giant(Voxels to, double x, double z, double wide, double high, int seed, int boughs, boolean resin) {
		int parts = 4;
		double px = x;
		double py = -3;
		double pz = z;
		double r = wide * 1.12;
		for (int i = 0; i < parts; i++) {
			double nx = px + (hash(seed * 3.1 + i) - .5) * wide * 1.15;
			double ny = py + (high + 3) / parts;
			double nz = pz + (hash(seed * 5.3 + i) - .5) * wide * 1.15;
			double end = r * .86;
			trunk(to, px, py, pz, nx, ny, nz, r, end, seed);
			for (int k = 0; k < boughs; k++) {
				double at = 1.2 + (k + hash(seed + k * 4.4)) / boughs * 2.4 - i;
				if (at < 0 || at >= 1) {
					continue;
				}
				double yaw = hash(seed * 1.7 + k * 2.3) * TAU;
				double far = wide * (2.8 + 2.6 * hash(seed + k * 6.1));
				double y = lerp(py, ny, at);
				double bx = lerp(px, nx, at);
				double bz = lerp(pz, nz, at);
				bough(to, bx, y, bz, bx + Math.sin(yaw) * far, y + far * (.10 + .55 * hash(seed + k * 9.7)), bz + Math.cos(yaw) * far, Math.max(.60, wide * .24), seed * 3 + k);
			}
			px = nx;
			py = ny;
			pz = nz;
			r = end;
		}
		int roots = 5;
		for (int i = 0; i < roots; i++) {
			double yaw = (i + hash(seed * 2.1 + i) * .7) / roots * TAU;
			double far = wide * (2.3 + 1.2 * hash(seed * 1.3 + i * 3.7));
			double ex = x + Math.sin(yaw) * far;
			double ez = z + Math.cos(yaw) * far;
			if (out(ex, ez) < 1.3 && (x != 0 || z != 0)) {
				continue;
			}
			double up = wide * (.7 + .7 * hash(seed + i * 8.3));
			arch(to, x + Math.sin(yaw) * wide * .4, up * 1.3, z + Math.cos(yaw) * wide * .4, x + Math.sin(yaw + .15) * far * .62, up * .72, z + Math.cos(yaw + .15) * far * .62, ex, -1.6, ez, wide * .27);
		}
		if (resin) {
			resin(to, x, z, wide, seed);
		}
	}

	/** A long split in the bark towards the room, with resin standing deep in it. */
	private static void resin(Voxels to, double x, double z, double wide, int seed) {
		double yaw = Math.atan2(-x, -z);
		for (int y = 4; y < 13; y++) {
			double side = (noise(y * .8 + seed) - .5) * 4.4;
			if (hash(y * 3.7 + seed) < .25) {
				continue;
			}
			// From outside to the first bark that is met: that comes off.
			for (double far = wide * 2.4; far > 0; far -= .3) {
				int bx = (int) Math.round(x + Math.sin(yaw) * far + Math.cos(yaw) * side);
				int bz = (int) Math.round(z + Math.cos(yaw) * far - Math.sin(yaw) * side);
				if (to.get(bx, y, bz) != null) {
					to.set(bx, y, bz, null).set((int) Math.round(x + Math.sin(yaw) * (far - 1) + Math.cos(yaw) * side), y, (int) Math.round(z + Math.cos(yaw) * (far - 1) - Math.sin(yaw) * side), RESIN);
					break;
				}
			}
		}
	}

	/** Out of a trunk or the ground, over the top and down again. */
	private static void arch(Voxels to, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double wide) {
		int parts = 7;
		double px = x0;
		double py = y0;
		double pz = z0;
		for (int i = 1; i <= parts; i++) {
			double u = i / (double) parts;
			// Through all three points.
			double a = (1 - u) * (1 - 2 * u);
			double b = 4 * u * (1 - u);
			double c = u * (2 * u - 1);
			double nx = a * x0 + b * x1 + c * x2 + (hash(i * 3.7 + x0) - .5) * .5;
			double ny = a * y0 + b * y1 + c * y2;
			double nz = a * z0 + b * z1 + c * z2 + (hash(i * 5.9 + z0) - .5) * .5;
			limb(to, px, py, pz, nx, ny, nz, wide * lerp(1.15, .7, (i - 1.0) / parts), wide * lerp(1.15, .7, u), x0 * 3 + z0);
			px = nx;
			py = ny;
			pz = nz;
		}
	}

	/** Goes on its way in a few bends, with twigs, a last few leaves and moss hanging from it. */
	private static void bough(Voxels to, double x0, double y0, double z0, double x1, double y1, double z1, double wide, int seed) {
		int parts = 4;
		double long_ = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
		double px = x0;
		double py = y0;
		double pz = z0;
		for (int i = 1; i <= parts; i++) {
			double u = i / (double) parts;
			double off = i < parts ? long_ * .11 : 0;
			double nx = lerp(x0, x1, u) + (hash(seed * 1.9 + i) - .5) * 2 * off;
			double ny = lerp(y0, y1, u) + (hash(seed * 2.9 + i) - .3) * 1.5 * off;
			double nz = lerp(z0, z1, u) + (hash(seed * 3.9 + i) - .5) * 2 * off;
			double r = wide * lerp(1, .42, (i - 1.0) / parts);
			double end = wide * lerp(1, .42, u);
			limb(to, px, py, pz, nx, ny, nz, Math.max(.58, r), Math.max(.58, end), seed);
			if (long_ > 6) {
				double yaw = Math.atan2(nx - px, nz - pz) + (hash(seed + i * 5.1) < .5 ? -1 : 1) * (.7 + .5 * hash(seed + i * 7.7));
				double twig = long_ * (.16 + .16 * hash(seed + i * 2.7));
				double tx = nx + Math.sin(yaw) * twig;
				double ty = ny + twig * (hash(seed + i * 1.1) - .25) * .8;
				double tz = nz + Math.cos(yaw) * twig;
				limb(to, nx, ny, nz, tx, ty, tz, .6, .58, seed);
				if (hash(seed * 4.3 + i) < .30) {
					leaves(to, tx, ty, tz, seed + i);
				}
				hanging(to, tx, ty, tz, 2 + (int) (hash(seed + i * 3.3) * 4));
			}
			for (int k = 0; k < 2; k++) {
				double v = hash(seed * 6.1 + i * 2.2 + k);
				hanging(to, lerp(px, nx, v), lerp(py, ny, v), lerp(pz, nz, v), 1 + (int) (hash(seed + i * 9.1 + k * 4) * 5));
			}
			px = nx;
			py = ny;
			pz = nz;
		}
		leaves(to, px, py, pz, seed);
	}

	private static void leaves(Voxels to, double x, double y, double z, int seed) {
		double r = 1.6 + 1.0 * hash(seed * 8.8);
		int cx = (int) Math.round(x);
		int cy = (int) Math.round(y);
		int cz = (int) Math.round(z);
		to.box(cx - 3, cy - 1, cz - 3, cx + 3, cy + 2, cz + 3, (bx, by, bz) -> {
			double d = Math.hypot(Math.hypot(bx - cx, bz - cz), (by - cy - .3) * 1.7) / r;
			return to.get(bx, by, bz) == null && d < 1 && hash(bx * 2.7 + by * 6.1 + bz * 4.3) < .92 - .55 * d ? LEAVES : null;
		});
	}

	/** Moss from the first free place below, unless it would hang into the room. */
	private static void hanging(Voxels to, double x, double y, double z, int long_) {
		int bx = (int) Math.round(x);
		int by = (int) Math.floor(y);
		int bz = (int) Math.round(z);
		if (to.get(bx, by, bz) == null) {
			return;
		}
		for (int k = 0; k < 4 && to.get(bx, by, bz) != null; k++) {
			by--;
		}
		for (int k = 0; k < long_ && to.get(bx, by - k, bz) == null && by - k > 8; k++) {
			to.set(bx, by - k, bz, HANGING.setValue(BlockStateProperties.TIP, k == long_ - 1 || by - k == 9));
		}
	}

	/** One of those that stand between the large ones and have never had enough light. */
	private static Voxels crooked(double high, int seed, boolean leaves) {
		Voxels to = new Voxels();
		int parts = 5;
		double px = 0;
		double py = -4;
		double pz = 0;
		double wide = high * .062;
		for (int i = 0; i < parts; i++) {
			double nx = px + (hash(seed * 3.3 + i) - .5) * high * .24;
			double ny = py + (high + 4) / parts;
			double nz = pz + (hash(seed * 4.7 + i) - .5) * high * .24;
			to.limb(px, py, pz, nx, ny, nz, Math.max(.62, wide * (1 - .16 * i)), Math.max(.6, wide * (.84 - .16 * i)), bark(seed));
			for (int side = 0; side < 2 && i > 0; side++) {
				// Out, and then up as if it reached for something.
				double yaw = hash(seed + i * 5.9) * TAU + side * 2.6;
				double far = high * (.13 + .12 * hash(seed + i * 2.1 + side));
				double y = ny - side * high * .09;
				double mx = nx + Math.sin(yaw) * far * .6;
				double mz = nz + Math.cos(yaw) * far * .6;
				double ex = nx + Math.sin(yaw + .6) * far * 1.1;
				double ey = y + far * (.5 + .7 * hash(seed + i + side));
				double ez = nz + Math.cos(yaw + .6) * far * 1.1;
				to.limb(nx, y - 1, nz, mx, y + .5, mz, .75, .62, bark(seed)).limb(mx, y + .5, mz, ex, ey, ez, .62, .58, bark(seed));
				if (leaves && hash(seed * 2.7 + i + side * 5) < .4) {
					leaves(to, ex, ey, ez, seed + i);
				}
			}
			px = nx;
			py = ny;
			pz = nz;
		}
		if (leaves) {
			leaves(to, px, py, pz, seed);
		}
		return to;
	}

	/** Two that have come down long ago. */
	private void fallen(Voxels to) {
		Voxels.Fill moss = (x, y, z) -> hash(x * 2.1 + z * 3.3 + y) < .8 ? MOSS : null;
		Voxels.Fill trunk = (x, y, z) -> hash(x * 5.1 + y * 2.3 + z * 7.7) < .1 ? MOSS : LYING;
		to.limb(x(-13.5), 1.5, z(-13), x(-1.5), 2.0, z(-18.5), 1.5, 1.3, moss).limb(x(-13.5), .7, z(-13), x(-1.5), 1.2, z(-18.5), 1.6, 1.4, trunk);
		limb(to, x(-7), 1, z(-16), x(-6), 5, z(-14.6), .62, .58, 3);
		to.limb(x(13.5), 1.4, z(10.5), x(25), 2.4, z(9), 1.4, 1.2, moss).limb(x(13.5), .6, z(10.5), x(25), 1.6, z(9), 1.5, 1.3, trunk);
	}

	// ---- what moves there ----

	/** Built for all of them at once, out of blocks half as large as others. */
	private static Mesh figure() {
		Voxels one = new Voxels();
		Voxels.Fill wood = (x, y, z) -> hash(x * 3.1 + y * 5.3 + z * 7.9) < .12 ? MOSS : WOOD;
		one.limb(-1, 0, 0, -.6, 6, 0, .7, .8, wood).limb(1.4, 0, .5, .8, 6, 0, .7, .8, wood);
		one.limb(0, 6, 0, .4, 11, .8, 1.5, 1.7, wood);
		// Arms down to its knees.
		one.limb(-1.5, 11, .8, -3.4, 7.5, .6, .8, .7, wood).limb(-3.4, 7.5, .6, -3, 2.8, 2, .7, .58, wood);
		one.limb(2, 11, .8, 3.8, 8, 0, .8, .7, wood).limb(3.8, 8, 0, 3.7, 3.4, 1.4, .7, .58, wood);
		one.box(-1, 12, 0, 1, 15, 2, wood);
		one.limb(-1, 15, 1, -3.4, 19, .4, .62, .58, wood).limb(-2.4, 17, .6, -5, 18, 1.6, .58, .55, wood).limb(1, 15, 1, 2.6, 20, .8, .62, .58, wood).limb(1.8, 17.5, .8, 4.4, 19, -.6, .58, .55, wood);
		one.set(-1, 14, 2, RESIN).set(1, 14, 2, RESIN).set(0, 13, 2, null);
		return faded(one).shine(RESIN, 1.15).mesh();
	}

	private static Mesh eyes() {
		return new Voxels().box(-3, 0, 0, -2, 0, 0, RESIN).box(2, 0, 0, 3, 0, 0, RESIN).shine(RESIN, 1.2).mesh();
	}

	/** Everything is somewhere else once the light is back. */
	void moved() {
		for (Walker walker : walkers) {
			walker.on();
		}
	}

	/** What moves out there. {@code open} is how much of the walls has gone. */
	void draw(Stage stage, double t, double there) {
		if (figure == null) {
			figure = figure();
			eyes = eyes();
		}
		double[] dark = new double[2];
		Vec3 eye = stage.eye();
		Vector3fc ahead = Minecraft.getInstance().gameRenderer.mainCamera().forwardVector();
		Vec3 look = place.turned(new Vec3(ahead.x(), ahead.y(), ahead.z()));
		for (Walker walker : walkers) {
			double[] to = walker.to[walker.at];
			Vec3 at = new Vec3(x(to[0]), Math.round(mound(x(to[0]), z(to[1]))) - .1, z(to[1]));
			Vec3 way = at.add(0, 4, 0).subtract(eye).normalize();
			double facing = way.dot(look);
			if (facing > .75) {
				walker.seen = true;
			} else if (facing < .30 && walker.seen) {
				// Nobody is looking.
				walker.on();
				continue;
			}
			if (Double.isNaN(walker.turn)) {
				walker.turn = Math.atan2(eye.x - at.x, eye.z - at.z);
			}
			stage.blocks(figure, new Matrix4d().translate(at.x, at.y, at.z).rotateY(walker.turn).scale(.5).translate(-.5, 0, -.5), LOOK, 0, dark, 1 - there);
		}
		for (int i = 0; i < 16; i++) {
			// Open for a while, with a blink now and then, and closed for longer.
			double u = (t * (.055 + .03 * hash(i * 3.1)) + hash(i * 7.7)) % 1;
			double open = ease(ramp(u, 0, .03)) * (1 - ease(ramp(u, .42, .45)));
			open *= 1 - (1 - Math.abs(ramp(u, .20, .215) * 2 - 1)) - (1 - Math.abs(ramp(u, .225, .24) * 2 - 1));
			if (open <= .05) {
				continue;
			}
			double a = (i + .6 * hash(i * 1.3 + Math.floor(t * (.055 + .03 * hash(i * 3.1)) + hash(i * 7.7)))) / 16 * TAU;
			double far = 16.5 + 17 * hash(i * 4.9);
			double size = .085 + far * .0045;
			Vec3 at = new Vec3(x(Math.sin(a) * far), 1.8 + 5.5 * hash(i * 6.7), z(Math.cos(a) * far));
			stage.blocks(eyes, new Matrix4d().translate(at.x, at.y, at.z).rotateY(Math.atan2(eye.x - at.x, eye.z - at.z)).rotateZ((hash(i * 2.2) - .5) * .5).scale(size, size * 1.1 * open, size)
					.translate(-.5, -.5, -.5), LOOK, 0, dark, 1 - there);
		}
	}
}
