package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;

import io.github.mchdf.mcutil.client.fx.Look;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Mesh;
import io.github.mchdf.mcutil.client.fx.Scenery;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.fx.Voxels;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * What the room of the deep warden lies in: a city in the deep dark, far below everything, and in the middle of it the bones
 * of something enormous. The room was a box between its ribs, where its heart has been. A road leads from there to the great
 * frame, and its skull lies on the other side and looks in.
 *
 * <p>Places are counted as in {@link Place}, a block being a metre; most of it is built of blocks two or three metres large.
 */
final class DeepCity {
	private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState WORN = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
	private static final BlockState ROUGH = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
	private static final BlockState ROCK = Blocks.DEEPSLATE.defaultBlockState();
	private static final BlockState PILLAR = Blocks.POLISHED_BASALT.defaultBlockState();
	private static final BlockState FRAME = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
	private static final BlockState SCULK = Blocks.SCULK.defaultBlockState();
	private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
	/** What bone looks like from below, where its block has a pattern of its own, and where it is old. */
	private static final BlockState SMOOTH_BONE = Blocks.CALCITE.defaultBlockState();
	private static final BlockState WORN_BONE = Blocks.DIORITE.defaultBlockState();
	private static final BlockState DARK_BONE = Blocks.TUFF.defaultBlockState();
	private static final BlockState LANTERN = Blocks.SEA_LANTERN.defaultBlockState();
	private static final BlockState EMBER = Blocks.PACKED_ICE.defaultBlockState();
	private static final BlockState SHRIEKER = Blocks.SCULK_SHRIEKER.defaultBlockState();
	private static final BlockState FEELER = Blocks.SCULK_SENSOR.defaultBlockState();
	private static final BlockState FEELING = FEELER.setValue(BlockStateProperties.SCULK_SENSOR_PHASE, SculkSensorPhase.ACTIVE);
	private static final int SOUL = 0x62F2E6;
	/** So little that one cannot see it; the shader knows sculk by it. */
	private static final double ALIVE = .02;

	/** The light comes out of the great frame and up from below. */
	static final Look LOOK = Look.of(new Vec3(0, -.18, -1), 0x5CCFD8, .45, 0x2A4460, 0x459AAC);

	/** How far down there is anything. */
	private static final double DEPTH = -63;
	/** Where the frame stands, and how far it is from the middle to the first rib and from one rib to the next. */
	private static final double GATE = -118;
	private static final double RIB = 40;
	private static final double APART = 13;
	private static final int RIBS = 10;
	private static final double SPINE = 41;

	/** Where giant feelers sit, on stumps of pillars: x, y, z and their size. */
	private static final double[][] FEELERS = {{-15.5, 1.5, -25, 4.6}, {17, 3.5, -33, 5.4}, {-19, .5, 8, 4.6}, {20, 2, 14, 5.2}, {-16, 1, 26, 4.8}};
	private static final int SOULS = 44;

	private final Scenery all;
	private final Place place;
	private final Vec3 low;
	private final Vec3 high;
	private final Mesh light = new Voxels().set(0, 0, 0, LANTERN).shine(LANTERN, 1.7).dye(LANTERN, SOUL).mesh();

	private DeepCity(Scenery all, Place place) {
		this.all = all;
		this.place = place;
		low = new Vec3(place.left, 0, place.back);
		high = new Vec3(place.rightWall, place.top, place.front);
	}

	/** Builds all of it that does not move. */
	static void build(Scenery all, Place place) {
		DeepCity city = new DeepCity(all, place);
		city.ledge();
		city.road();
		city.gate();
		city.ribs();
		city.spine();
		city.skull();
		city.halls();
		city.pillars();
		city.stones();
		city.bridge();
		city.depth();
	}

	/** Only what can be seen from inside the room. */
	private void add(Voxels what, Matrix4d where) {
		Mesh seen = what.shine(SCULK, ALIVE).dye(BONE, 0xCFDCDF).dye(SMOOTH_BONE, 0xD6E0E2).dye(WORN_BONE, 0xB4C8CE).dye(DARK_BONE, 0xA9C0CC).mesh().seen(where, low, high);
		if (seen.quads() > 0) {
			all.add(seen, where);
		}
	}

	private static Matrix4d at(double x, double y, double z, double size) {
		return new Matrix4d().translate(x, y, z).scale(size);
	}

	/** A soul in a lantern, a small thing seen from here. */
	private void lantern(double x, double y, double z, double size, double reach) {
		Matrix4d where = at(x - size / 2, y, z - size / 2, size);
		all.add(light.seen(where, low, high), where);
		if (reach > 0) {
			all.lamp(new Vec3(x, y + size / 2, z), 0x35D8D0, .95, reach);
		}
	}

	/** Whether a vein of sculk runs through here. */
	private static boolean vein(double x, double y, double z, double seed) {
		double a = x * .21 + z * .17 + 2.3 * noise(y * .31 + z * .13 + seed);
		return Math.abs(noise(a + seed * 3.1) - .5) < .075 && noise(x * .11 - y * .17 + z * .09 + seed + 40) > .42;
	}

	private static BlockState stone(int x, int y, int z, double seed) {
		if (vein(x, y, z, seed)) {
			return SCULK;
		}
		double n = hash(x * 3.17 + y * 7.31 + z * 5.77 + seed);
		return n < .16 ? WORN : n < .46 ? BRICKS : n < .52 ? ROUGH : TILES;
	}

	// ---- close by ----

	/** What the room stands on: a broken edge around it, and under that a shaft that goes down into the light. */
	private void ledge() {
		int right = (int) Math.round(place.rightWall + .5);
		int left = (int) Math.round(place.left - .5);
		int back = (int) Math.round(place.back - .5);
		int front = (int) Math.round(place.front + .5);
		Voxels edge = new Voxels();
		edge.box(left - 8, -5, back - 8, right + 8, -1, front + 8, (x, y, z) -> {
			int out = Math.max(Math.max(left - x, x - right), Math.max(back - z, z - front));
			double far = 1.4 + 5.2 * noise(x * .23 + z * .31 + 60) * noise(x * .29 - z * .19 + 11) * 1.6;
			if (out < 0 || out > far + y * .7 + .7) {
				return null;
			}
			return y == -1 && noise(x * .5 + z * .4 + 8) > .62 || y < -1 && hash(x * 1.9 + z * 3.7) < .25 ? SCULK : y == -1 ? hash(x * 1.3 + z * 7.7) < .3 ? SMOOTH : TILES : stone(x, y, z, 2);
		});
		add(edge, at(-.5, 0, -.5, 1));
		double wide = right - left + 1;
		double deep = front - back + 1;
		int across = Math.max(1, (int) Math.round(wide / 3));
		int along = Math.max(1, (int) Math.round(deep / 3));
		Voxels shaft = new Voxels();
		shaft.box(0, 0, 0, across - 1, 18, along - 1, (x, y, z) -> x > 0 && x < across - 1 && z > 0 && z < along - 1 ? null : y % 6 == 5 ? CARVED : stone(x, y, z, 5));
		add(shaft, new Matrix4d().translate(left - .5, DEPTH, back - .5).scale(wide / across, (-DEPTH - 2) / 19, deep / along));
	}

	/** How high the road is so far from the room; it goes up in single steps. */
	private static int level(double far) {
		return -1 + (int) Math.min(6, Math.max(0, Math.floor((far - 6) / 14)));
	}

	/** The way to the great frame, broken in two places, with lanterns on both sides. */
	private void road() {
		int from = (int) Math.round(place.back - .5) - 1;
		int length = (int) (from - GATE) - 4;
		Voxels road = new Voxels();
		for (int i = 0; i < length; i++) {
			int far = i;
			int z = from - i;
			int top = level(i);
			road.box(-6, top - 3, z, 6, top + 1, z, (x, y, pz) -> {
				double ragged = 3 * noise(x * .8 + 4) + 1.5 * hash(x * 3.3 + y);
				boolean gap = far > 20 + ragged && far < 29 - 3 * noise(x * .7 + 9) || far > 58 + ragged && far < 71 - 3 * noise(x * .6 + 30);
				int side = Math.abs(x);
				if (gap || y > top && (side < 6 || hash(far * 1.7 + side + x) < .35) || y < top - 1 && side > 5 + (y - top)) {
					return null;
				}
				if (vein(x, y, pz, 9)) {
					return SCULK;
				}
				return y > top ? SMOOTH : y == top && side < 5 ? Math.floorMod(far, 7) == 0 ? CARVED : side == 0 ? SMOOTH : hash(x * 5.1 + pz * 2.3) < .2 ? WORN : TILES : stone(x, y, pz, 3);
			});
		}
		for (int i = 5; i < length - 2; i += 9) {
			if (i > 18 && i < 31 || i > 56 && i < 73) {
				continue;
			}
			int top = level(i);
			for (int side = -1; side <= 1; side += 2) {
				boolean broken = hash(i * 2.9 + side) < .22;
				int high = broken ? 2 : 4;
				road.box(side * 6, top + 1, from - i, side * 6, top + high, from - i, (x, y, z) -> y == top + 1 ? CARVED : PILLAR);
				if (!broken) {
					road.set(side * 5, top + high, from - i, SMOOTH);
					lantern(side * 5, top + high - .95, from - i, .8, i < 60 ? 9 : 12);
				}
			}
		}
		add(road, at(-.5, 0, -.5, 1));
		for (int i : new int[] {10, 40, 52, 80, 96}) {
			Voxels pier = new Voxels();
			pier.box(-2, 0, 0, 1, 20, 1, (x, y, z) -> y > 17 || x > -2 && x < 1 ? stone(x, y, z, i) : null);
			add(pier, new Matrix4d().translate(0, DEPTH, from - i).scale(3, (level(i) - 2 - DEPTH) / 21, 3));
		}
	}

	// ---- the great frame ----

	private void gate() {
		Voxels frame = new Voxels();
		frame.box(0, 0, 0, 39, 13, 1, (x, y, z) -> {
			boolean post = x < 4 || x > 35;
			if (!post && y < 11 || y == 13 && hash(x * 2.7) < .3 || y == 12 && x > 25 && x < 29 && hash(x * 1.7 + z) < .8) {
				return null;
			}
			boolean rim = x == 3 || x == 36 || y == 11;
			return !rim && vein(x, y, z, 12) ? SCULK : rim || (x + y) % 5 != 0 ? FRAME : SMOOTH;
		});
		add(frame, at(-60, 6, GATE - 3, 3));
		// The skin in it, which the shader paints.
		Voxels skin = new Voxels().box(0, 0, 0, 31, 10, 0, SCULK);
		add(skin, new Matrix4d().translate(-48, 6, GATE).scale(3, 3, .1));
		Voxels steps = new Voxels();
		steps.box(-23, 0, 0, 22, 0, 3, (x, y, z) -> stone(x, y, z, 21)).box(-26, -1, 0, 25, -1, 5, (x, y, z) -> stone(x, y, z, 22));
		add(steps, at(0, 3, GATE - 6, 3));
		Voxels foot = new Voxels();
		foot.box(-14, 0, 0, 13, 10, 3, (x, y, z) -> y == 10 ? CARVED : stone(x, y, z, 23));
		add(foot, new Matrix4d().translate(0, DEPTH, GATE - 12).scale(6, -DEPTH / 11, 6));
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 4; i++) {
				lantern(side * (13 + i * 15), 6, GATE + 7, 1.5, 18);
			}
			// Two shriekers as large as houses before it.
			all.lamp(new Vec3(side * 42, 22, GATE + 20), 0x7CD4DC, 1.35, 60);
			add(new Voxels().set(0, 0, 0, SHRIEKER), at(side * 30 - 6, 6, GATE + 3, 12));
		}
		all.lamp(new Vec3(0, 24, GATE + 14), 0x7CD4DC, .8, 50);
	}

	// ---- bones ----

	/** What bone looks like at a place: {@code age} from 0 to 1 lets it be darker there. */
	private static BlockState bone(double x, double y, double z, double age) {
		double n = noise(x * .33 + z * .21 + 1.7 * noise(y * .27 + z * .11)) * .62 + hash(x * 3.1 + y * 5.7 + z * 1.9) * .38 + age;
		return n > 1.04 ? DARK_BONE : n > .80 ? WORN_BONE : BONE;
	}

	private static BlockState below(BlockState bone, boolean seen) {
		return seen && bone == BONE ? SMOOTH_BONE : bone;
	}

	/** Two ribs for each number, from the spine around the room and down into the depth. */
	private void ribs() {
		for (int i = 0; i < RIBS; i++) {
			double at = RIB - i * APART;
			// The chest gets wider towards the frame.
			double wide = 1 + Math.max(0, -at - 10) * .0052;
			// A light behind each pair, as seen from the room, so that they stand out against the next.
			all.lamp(new Vec3(0, 5, at + Math.signum(at) * APART * .45), 0x6CDCE8, .85, 52);
			for (int side = -1; side <= 1; side += 2) {
				Voxels rib = new Voxels();
				double n = hash(i * 5.3 + side * 2.1);
				// Some are broken off.
				double end = n < .16 ? 1.0 + n * 2 : 2.45 + n * .15;
				for (double a = .10; a < end; a += .022) {
					double thin = Maths.ramp(a, 1.2, 2.5);
					double r = 1 - .04 * Math.sin(a * 2);
					double x = Math.pow(Math.sin(a), .86) * 17.2 * r * wide;
					double y = 4 + Math.cos(a) * 16.4;
					double z = 3.4 * Math.sin(a) - 1.4 * a;
					int deep = thin > .75 ? 0 : 1;
					for (int in = 0; in <= deep; in++) {
						double k = 1 - in / 17.0;
						int px = (int) Math.round(side * x * k);
						int py = (int) Math.round(4 + (y - 4) * k);
						for (int w = 0; w <= (thin > .4 ? 0 : 1); w++) {
							double grown = noise(a * 3.1 + i * 7 + side) + .25 * hash(px * 3.1 + py * 1.7 + w);
							rib.set(px, py, (int) Math.round(z) + w, grown > .82 ? SCULK : below(bone(px, py, i * 5 + w, .16 * in + .34 * Maths.ramp(a, 1.7, 2.6) + .18 * (1 - Maths.ramp(a, .2, .7))), a < 1.25));
						}
					}
				}
				add(rib, at(-1, 0, at - 1, 2));
			}
		}
	}

	private void spine() {
		Voxels spine = new Voxels();
		int from = (int) (-(RIB + 14) / 2);
		int to = (int) (-GATE / 2) - 6;
		for (int i = from; i < to; i++) {
			int z = -i;
			int part = Math.floorMod(i, 4);
			if (part == 3) {
				spine.box(-1, 0, z, 1, 1, z, SMOOTH);
				continue;
			}
			spine.box(-2, -1, z, 2, 1, z, (x, y, pz) -> Math.abs(x) == 2 && y != 0 ? null : noise(pz * .3 + x) > .76 ? SCULK : below(bone(x, y, pz, y < 0 ? 0 : .25), true));
			if (part == 1) {
				spine.box(-4, 0, z, 4, 0, z, (x, y, pz) -> Math.abs(x) > 2 ? below(bone(x, y, pz, .1), true) : null).box(0, 2, z, 0, 4, z, WORN_BONE);
			}
		}
		add(spine, at(-1, SPINE - 1, 0, 2));
		// Lanterns on long chains hang from it over the road, and roots of sculk.
		for (int i = 0; i < 13; i++) {
			double z = 9 - i * 9.3;
			double x = (hash(i * 3.3) - .5) * 9;
			double long_ = 7 + hash(i * 7.1) * 13;
			boolean lit = i % 3 != 1;
			add(new Voxels().box(0, 0, 0, 0, 5, 0, lit ? PILLAR : SCULK), new Matrix4d().translate(x, SPINE - 1 - long_, z).scale(lit ? .35 : 1.1, long_ / 6, lit ? .35 : 1.1));
			if (lit) {
				lantern(x + .17, SPINE - 2.2 - long_, z + .17, 1.3, 10);
			} else {
				add(new Voxels().box(0, 0, 0, 0, 2, 0, SCULK), at(x + .25, SPINE - 1 - long_ * 1.35, z + .25, .6));
			}
		}
	}

	/** It has fallen off, and looks at the room from the side the party comes from. */
	private void skull() {
		Voxels skull = new Voxels();
		skull.box(-7, 0, 0, 7, 15, 8, (x, y, z) -> {
			int side = Math.abs(x);
			if (y < 2) {
				// Teeth, all round the front.
				return side <= 5 && (z == 0 || side == 5 && z < 5) && Math.floorMod(side + z, 2) == 0 ? y == 0 ? WORN_BONE : BONE : null;
			}
			if (side > (y < 5 ? 5 : y == 15 ? 5 : y == 14 || y == 5 ? 6 : 7) || z == 8 && (side == 7 || y > 13)) {
				return null;
			}
			if (side >= 2 && side <= 5 && y >= 7 && y <= 10 && !(side == 5 && y == 10) && !(side == 2 && y == 7)) {
				if (z < 3) {
					return null;
				}
				if (z == 3) {
					return side == 3 && (y == 8 || y == 9) ? EMBER : SCULK;
				}
			}
			if (side <= 1 && y >= 4 && y <= 6 && !(side == 1 && y == 6) && z < 2) {
				return null;
			}
			boolean crack = Math.abs(x - 2 - noise(y * .9) * 3) < .5 && y > 10;
			boolean brow = y == 11 && side >= 1 && side <= 6 && z == 0;
			double age = brow ? -.3 : .16 * z + (side > 5 || y > 13 ? .22 : 0) + (y < 7 && side > 3 ? .15 : 0);
			return crack && z == 0 ? null : noise(x * .31 + z * .4 + 3) * noise(y * .37 + 8) > .66 ? SCULK : bone(x, y, z, age - .06);
		});
		skull.box(-6, -7, 0, 6, -3, 7, (x, y, z) -> {
			int side = Math.abs(x);
			boolean bow = side >= 5 && side <= 6 - (z == 0 ? 1 : 0) || z <= 1 && side <= 5;
			return !bow || y == -3 && !(z == 0 && side % 2 == 1) || y == -7 && side == 6 ? null : bone(x, y, z, y < -5 ? .3 : .1);
		});
		for (int side = -1; side <= 1; side += 2) {
			// The feelers on a warden's head, as bones.
			skull.limb(side * 7, 12, 4, side * 12, 15, 4, 1.3, 1, (x, y, z) -> bone(x, y, z, .15)).limb(side * 12, 15, 4, side * 14, 23, 4, 1, .6, (x, y, z) -> bone(x, y, z, .15))
					.limb(side * 11, 14, 4, side * 17, 14, 4, .9, .5, (x, y, z) -> bone(x, y, z, .15)).limb(side * 13, 18, 4, side * 17, 20, 4, .8, .5, (x, y, z) -> bone(x, y, z, .15));
		}
		add(skull.shine(EMBER, 1.1).dye(EMBER, 0x3CFFD2), new Matrix4d().translate(0, 7, 63).rotateZ(-.10).rotateX(.07).scale(2.85).translate(-.5, 0, 0));
		all.lamp(new Vec3(0, 22, 26), 0x74D2DC, .80, 92);
	}

	// ---- the city ----

	/** Halls with rows of pillars all round, on foundations that go down into the mist. Whole metres in x, y, z, width, height, depth. */
	private void halls() {
		int[][] halls = {{-68, -14, -58, 30, 33, 42}, {-82, -20, -8, 30, 30, 36}, {-66, -17, 34, 27, 27, 30}, {-98, -20, -92, 36, 54, 36},
				{72, -16, -40, 30, 42, 45}, {80, -23, 10, 27, 30, 33}, {74, -18, 52, 36, 36, 30}, {94, -19, -88, 33, 48, 36}};
		for (int i = 0; i < halls.length; i++) {
			int[] one = halls[i];
			int w = one[3] / 3;
			int h = one[4] / 3;
			int d = one[5] / 3;
			double seed = i * 13.7 + 3;
			Voxels hall = new Voxels();
			hall.box(-1, 0, -1, w, h, d, (x, y, z) -> {
				boolean outside = x < 0 || x >= w || z < 0 || z >= d;
				if (outside) {
					return y == 0 || y == h - 1 ? SMOOTH : null;
				}
				if (y == h && (hash(x * .9 + z * 1.7 + seed) < .5 || x > 0 && x < w - 1 && z > 0 && z < d - 1) || y > h - 6 * noise(x * .37 + z * .29 + seed) + 1) {
					return null;
				}
				// Between the pillars the wall stands back.
				boolean storey = y % 7 != 0 && y < h - 1;
				boolean niche = storey && ((x == 0 || x == w - 1) && z % 3 != 0 && z > 0 && z < d - 1 || (z == 0 || z == d - 1) && x % 3 != 0 && x > 0 && x < w - 1);
				return niche ? null : y % 7 == 0 ? CARVED : vein(x, y, z, seed) ? SCULK : storey && (x == 0 || x == w - 1 || z == 0 || z == d - 1) ? PILLAR : stone(x, y, z, seed);
			});
			double x0 = one[0] - one[3] / 2.0;
			double z0 = one[2] - one[5] / 2.0;
			add(hall, at(x0, one[1], z0, 3));
			Voxels foot = new Voxels();
			foot.box(0, 0, 0, w / 2 + 1, 5, d / 2 + 1, (x, y, z) -> stone(x, y, z, seed + 5));
			add(foot, new Matrix4d().translate(x0 - 3, DEPTH, z0 - 3).scale((one[3] + 6) / (w / 2 + 2.0), (one[1] - DEPTH) / 6, (one[5] + 6) / (d / 2 + 2.0)));
			// Lanterns in some of the niches, on the side that looks here and on the two next to it.
			double face = one[0] < 0 ? x0 + one[3] - 2.2 : x0 + 2.2;
			for (int storey = 0; storey * 7 < h - 3; storey++) {
				for (int z = 1; z < d - 1; z += 3) {
					if (hash(storey * 5.3 + z * 1.9 + seed) < .6) {
						lantern(face, one[1] + storey * 21 + 3.2, z0 + z * 3 + 3, 1.1, 11);
					}
				}
				for (int x = 1; x < w - 1; x += 3) {
					if (hash(storey * 3.7 + x * 2.3 + seed) < .6) {
						lantern(x0 + x * 3 + 3, one[1] + storey * 21 + 3.2, one[2] < 0 ? z0 + one[5] - 2.2 : z0 + 2.2, 1.1, 11);
					}
				}
			}
		}
	}

	/** They carry the roof, which is too high to be seen. */
	private void pillars() {
		double[][] pillars = {{-66, -96, 4}, {62, -82, 4}, {-56, 14, 4}, {92, -14, 5}, {-96, -40, 5}, {44, 27, 3}, {-42, 58, 3}, {34, 92, 4}};
		for (int i = 0; i < pillars.length; i++) {
			double[] one = pillars[i];
			int wide = (int) one[2];
			double seed = i * 7.9;
			Voxels pillar = new Voxels();
			pillar.box(-3, 0, -3, wide + 2, 40, wide + 2, (x, y, z) -> {
				int out = Math.max(Math.max(-x, x - wide + 1), Math.max(-z, z - wide + 1));
				boolean corner = (x < 0 || x >= wide) && (z < 0 || z >= wide);
				int flare = y > 38 ? 3 : y > 35 ? 2 : y > 31 || y < 9 ? 1 : 0;
				boolean ring = y % 9 == 4;
				if (out > Math.max(flare, ring ? 1 : 0) || corner && !ring && flare < 2) {
					return null;
				}
				return ring ? CARVED : vein(x, y, z, seed) ? SCULK : out <= 0 && flare == 0 ? PILLAR : stone(x, y, z, seed);
			});
			add(pillar, at(one[0] - wide * 2, DEPTH, one[1] - wide * 2, 4));
			for (int k = 0; k < 4; k++) {
				double side = one[0] < 0 ? one[0] + wide * 2 + 4.6 : one[0] - wide * 2 - 4.6;
				lantern(side, DEPTH + (13 + 9 * (k / 2)) * 4 + 1.5, one[1] + (k % 2 == 0 ? -2.5 : 2.5), 1.2, 10);
			}
		}
	}

	/** Stones as large as towers, hanging from the roof. */
	private void stones() {
		double[][] stones = {{-25, -70, 53, 4}, {24, -96, 56, 4}, {-58, -30, 48, 5}, {58, -16, 44, 5}, {36, 52, 46, 4}, {-30, 76, 50, 5}, {-84, -84, 42, 6}, {76, 24, 48, 5}, {14, -46, 60, 3}, {-12, 22, 62, 3}};
		for (int i = 0; i < stones.length; i++) {
			double[] one = stones[i];
			int r = (int) one[3];
			int high = (int) ((104 - one[2]) / 3);
			double seed = i * 3.7;
			Voxels stone = new Voxels();
			stone.box(-r, 0, -r, r, high, r, (x, y, z) -> {
				double wide = r * Math.pow((y + .6) / high, .8) + .6 * hash(x * 2.1 + z * 3.3 + y / 3 + seed);
				return Math.hypot(x, z) > wide ? null : y < 3 || vein(x, y, z, seed) ? SCULK : hash(x * 1.7 + y * .6 + z * 2.9) < .3 ? ROUGH : ROCK;
			});
			add(stone, at(one[0] - 1.5, one[2], one[1] - 1.5, 3));
		}
	}

	/** A bridge from one side of the city to the other, high over the road, that nobody will cross any more. */
	private void bridge() {
		Voxels bridge = new Voxels();
		bridge.box(-25, 0, 0, 24, 1, 2, (x, y, z) -> {
			boolean gone = x > -9 + 2 * hash(y * 3.1 + z) && x < 5 + 2 * hash(y * 1.9 + z + 4);
			boolean rail = y == 1 && z != 1 && Math.floorMod(x, 3) != 1;
			return gone || !(y == 0 || rail) ? null : stone(x, y, z, 31);
		});
		add(bridge, at(0, 14, -66, 2));
		for (int x : new int[] {-46, -38, -30, -22, 14, 22, 30, 38, 46}) {
			lantern(x, 17.8, -63, 1, 9);
		}
		for (int side = -1; side <= 1; side += 2) {
			Voxels pier = new Voxels().box(0, 0, 0, 1, 17, 1, (x, y, z) -> stone(x, y, z, 33));
			add(pier, new Matrix4d().translate(side * 36 - 3, DEPTH, -66).scale(3, (14 - DEPTH) / 18, 3));
		}
	}

	/** Roofs far below, and stumps of pillars for the feelers. */
	private void depth() {
		for (int i = 0; i < 30; i++) {
			double a = i * 2.39996;
			double far = 22 + Math.sqrt(i / 30.0) * 60;
			double x = Math.cos(a) * far;
			double z = Math.sin(a) * far - 8;
			if (Math.abs(x) < 13 && z < 0) {
				continue;
			}
			double seed = i * 5.1;
			int w = 2 + (int) (hash(seed) * 4);
			int d = 2 + (int) (hash(seed + 1) * 4);
			int h = 4 + (int) (hash(seed + 2) * 6);
			Voxels house = new Voxels();
			house.box(0, 0, 0, w, h, d, (px, y, pz) -> y == h ? px == 0 || pz == 0 || px == w || pz == d ? SMOOTH : null : y == h - 1 && noise(px + pz * .7 + seed) > .5 ? SCULK : stone(px, y, pz, seed));
			add(house, at(x - w * 2, DEPTH, z - d * 2, 4));
			lantern(x - w * 2 + 2, DEPTH + (h + 1) * 4, z - d * 2 + 2, 1.2, 9);
			if (hash(seed + 3) < .5) {
				lantern(x + w * 2 + 2, DEPTH + (h + 1) * 4, z + d * 2 + 2, 1.2, 9);
			}
		}
		for (double[] one : FEELERS) {
			double wide = one[3] * 1.3;
			Voxels stump = new Voxels().box(0, 0, 0, 2, 16, 2, (x, y, z) -> y > 14 && hash(x * 3.1 + z * 1.7 + one[0]) < .6 || vein(x, y, z, one[0]) ? SCULK : stone(x, y, z, one[0]));
			add(stump, new Matrix4d().translate(one[0] - wide / 2, DEPTH, one[2] - wide / 2).scale(wide / 3, (one[1] - DEPTH) / 17, wide / 3));
		}
	}

	// ---- what moves ----

	/** Feelers that wake with every beat, and souls that rise out of the depth. */
	static final class Life {
		private final Mesh quiet = new Voxels().set(0, 0, 0, FEELER).mesh();
		private final Mesh awake = new Voxels().set(0, 0, 0, FEELING).shine(FEELING, .35).mesh();
		private final Mesh soul = new Voxels().set(0, 0, 0, LANTERN).shine(LANTERN, 1.5).dye(LANTERN, SOUL).mesh();
		private final double[] dark = {0, 0};

		void draw(Stage stage, double t, double there, double heart) {
			for (int i = 0; i < FEELERS.length; i++) {
				double[] one = FEELERS[i];
				double size = one[3] * there;
				if (size > .01) {
					stage.blocks(heart > .30 ? awake : quiet, new Matrix4d().translate(one[0], one[1], one[2]).rotateY(hash(i * 3.7) * 6.28).rotateX(Math.sin(t * .8 + i) * .02)
							.scale(size, size * (1 + .10 * heart), size).translate(-.5, 0, -.5), LOOK, 0, dark, 0);
				}
			}
			for (int i = 0; i < SOULS; i++) {
				double n = hash(i * 1.37);
				double u = t * (.018 + .02 * hash(i * 2.9)) + n;
				double life = u - Math.floor(u);
				double a = i * 2.39996 + Math.floor(u) * 1.7;
				double far = 15 + 42 * hash(i * 4.3);
				double size = (.20 + .34 * hash(i * 6.1)) * Math.min(1, Math.sin(life * Math.PI) * 2.2) * there;
				if (size > .01) {
					stage.blocks(soul, new Matrix4d().translate(Math.cos(a) * far + Math.sin(t * .5 + i) * 1.2, lerp(-26, 38, life), Math.sin(a) * far - 6 + Math.cos(t * .4 + i * 2) * 1.2)
							.rotateY(t * .3 + i).scale(size).translate(-.5, -.5, -.5), LOOK, 0, dark, 0);
				}
			}
		}
	}
}
