package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Look;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Scenery;
import io.github.mchdf.mcutil.client.fx.Voxels;
import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 검은 성의 기사: the room turns into the hall of a black castle. Soul fires light up one after another towards the party, a
 * portcullis goes up in the far wall, and out of the darkness behind it the knight walks, dragging its sword. The blow it
 * strikes at the end brings down walls and roof: the hall stands high up in the ruins of its castle, under a black sun.
 */
final class BlackKnight extends Entrance {
	private static final BlockState BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	private static final BlockState CRACKED = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	/** Light enough that the black trail of its charge can be seen on them. */
	private static final BlockState FLAG = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState WORN = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
	private static final BlockState PILLAR = Blocks.POLISHED_BASALT.defaultBlockState();
	private static final BlockState PATH = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState DARK = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
	private static final BlockState BEAM = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState FIRE = Blocks.SOUL_FIRE.defaultBlockState();
	private static final BlockState COALS = Blocks.SOUL_SOIL.defaultBlockState();
	private static final BlockState CLOTH = Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
	private static final BlockState SHADE = Blocks.WOOL.pick(DyeColor.BLACK).defaultBlockState();
	private static final Light SOUL = Light.of(0x4FE6EA, 2.6);
	private static final Light PALE = Light.of(0xB8FBFF, 4);
	private static final Light SPARKS = Light.of(0xFFB45A, 4);
	private static final Light SMOKE = Light.of(0x15171C, .5);

	private static final double GATE = 1.9;
	private static final double OPEN = 3.2;
	private static final double WALK = 2.9;
	private static final double HALT = 6.0;
	private static final double STRIKE = 6.85;
	/** Half as wide and as high as the gate is. */
	private static final double WIDE = 2.5;
	private static final int HIGH = 5;
	private static final int FIRES = 4;

	/** The light of the black sun, which stands behind the gate. */
	private static final Look LOOK = Look.of(new Vec3(0, .40, -.92), 0x9FE4EC, .55, 0x8496A2, 0x323E48);
	private static final BlockState PANES = Blocks.PRISMARINE.defaultBlockState();
	private static final int GLASS = 0x8CD8FF;

	private int steps;

	BlackKnight() {
		super(7.4, 2.5);
	}

	@Override
	void terrain() {
		terrain.turn(cell -> {
			if (cell.floor()) {
				return Math.abs(cell.x()) < 1.1 ? PATH : Math.abs(cell.x()) < 2.1 ? SMOOTH : noise(cell.x() * .6 + 30) + noise(cell.z() * .6 + 70) + cell.n() * .5 > 1.6 ? WORN : FLAG;
			}
			if (cell.ceiling()) {
				return TILES;
			}
			// A pillar every fourth block.
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z();
			int k = Math.floorMod((int) Math.round(along), 4);
			return k == 2 ? PILLAR : cell.row() == 0 ? SMOOTH : cell.n() < .22 ? CRACKED : BRICKS;
		}, cell -> (cell.z() - place.back) / 8.5 + Math.abs(cell.x()) * .03 + cell.other(1) * .3 + (cell.wall() ? cell.row() * .05 : cell.ceiling() ? .3 : 0));
		// The lines come out of the gate towards the party, as the fires do.
		inlay = new Inlay("black_knight", terrain, .7, 8.5, 0, place.back + 1);
		breach = new Breach("black_knight", LOOK, terrain, place);
		breach.cut(3.3, this::stays, piece -> STRIKE + .05 + piece.middle.distanceTo(new Vec3(0, 0, 1.5)) / 21 + piece.n * .3);
		breach.flight(BlackKnight::fall);
		breach.scenery(this::castle);
	}

	/** What the blow leaves standing: the gate and the stumps of the pillars, with a jagged rest of the wall between them. */
	private boolean stays(Face face) {
		if (!face.wall()) {
			return false;
		}
		if (face.side() == Face.BACK && Math.abs(face.u()) < WIDE + 1.6) {
			return face.v() < HIGH + 1.3 - Math.max(0, Math.abs(face.u()) - WIDE) * .4;
		}
		double seed = face.side() * 17.3;
		boolean pillar = Math.floorMod((int) Math.round(face.u()), 4) == 2;
		return face.v() < (pillar ? 1.4 + hash(face.u() * 3.1 + seed) * 4.4 : 1 + 1.5 * noise(face.u() * .8 + seed));
	}

	/** Walls lean over outwards and go down, the roof is thrown up; a few slabs stay in the air under the sun. */
	private static void fall(Breach.Piece piece, double u, Breach.Pose pose) {
		double v = Math.max(0, u - .12);
		double jolt = ease(ramp(u, 0, .16)) * .22;
		if (piece.other(3) < (piece.ceiling() ? .3 : .12)) {
			double far = 1 - Math.exp(-v * .9);
			Vec3 way = piece.ceiling() ? new Vec3(piece.middle.x * .9, 9 + piece.other(4) * 9, piece.middle.z * .9 - 4) : piece.out.scale(-(5 + piece.other(4) * 8)).add(0, 2 + piece.other(5) * 4, 0);
			pose.go(way, far);
			pose.go(piece.out, -jolt);
			pose.y += Math.sin(u * .45 + piece.n * 9) * .3 * Math.min(1, v);
			double spin = far * 1.1 + u * .025;
			pose.turnX = (piece.other(6) - .5) * 2.6 * spin;
			pose.turnY = (piece.other(7) - .5) * 1.8 * spin;
			pose.turnZ = (piece.other(8) - .5) * 2.6 * spin;
			return;
		}
		pose.go(piece.out, -jolt);
		if (piece.ceiling()) {
			pose.y += (7 + piece.other(4) * 5) * v - 1.2 * v * v;
			pose.x += piece.middle.x * .35 * v;
			pose.z += piece.middle.z * .35 * v;
		} else {
			pose.go(piece.out, -(1.2 + piece.other(4) * 2.2) * v);
			pose.y += (.4 + piece.other(5)) * v - 6.5 * v * v;
		}
		double lean = piece.ceiling() ? v * (1 + piece.other(9)) : v * (.7 + piece.other(9) * .9);
		pose.turnX = piece.ceiling() ? (piece.other(6) - .5) * 3 * lean : -piece.out.z * lean;
		pose.turnZ = piece.ceiling() ? (piece.other(8) - .5) * 3 * lean : piece.out.x * lean;
		pose.turnY = (piece.other(7) - .5) * lean * .6;
		pose.gone = ramp(v, piece.ceiling() ? 1.5 : 1.7, 2.9);
	}

	// ---- the castle ----

	private static BlockState stone(int x, int y, int z) {
		double n = hash(x * 3.17 + y * 7.31 + z * 5.77);
		return n < .14 ? CRACKED : n < .2 ? WORN : BRICKS;
	}

	private static BlockState slate(int x, int y, int z) {
		return hash(x * 3.17 + y * 7.31 + z * 5.77) < .2 ? WORN : TILES;
	}

	/** Puts what is built with whole numbers onto the blocks of the room. */
	private static Matrix4d onGrid(double x, double y, double z, double size) {
		return new Matrix4d().translate(x - .5, y, z - .5).scale(size);
	}

	private void castle(Scenery all) {
		int right = (int) Math.round(place.rightWall + 1);
		int left = (int) Math.round(place.left - 1);
		int back = (int) Math.round(place.back - 1);
		int front = (int) Math.round(place.front + 1);
		// The floor of a hall far wider than the room has been, broken off all round; this is only where the pillars stand.
		Voxels floor = new Voxels();
		floor.box(left - 17, -4, back - 26, right + 17, -1, front + 22, (x, y, z) -> {
			if (x > left && x < right && z > back && z < front) {
				return null;
			}
			double out = Math.max(Math.max(left - x, x - right), Math.max((back - z) * .62, (z - front) * .75));
			double edge = 11 + 5 * noise(x * .31 + z * .17 + 40) - 4.5 * noise(x * .11 - z * .27 + 9);
			boolean hole = noise(x * .35 + 7) * noise(z * .35 + 90) > .42;
			return out > edge + y * 1.6 || hole ? null : y < -1 ? slate(x, y, z) : (Math.floorMod(x, 4) == 2 || Math.floorMod(z, 4) == 2) ? SMOOTH : hash(x * 1.3 + z * 7.7) < .2 ? WORN : FLAG;
		});
		all.add(floor, onGrid(0, 0, 0, 1));
		// Two rows of pillars on either side, the arches between them mostly fallen.
		Voxels nave = new Voxels();
		for (int side = -1; side <= 1; side += 2) {
			for (int row = 0; row < 2; row++) {
				int x = side < 0 ? left - 5 - row * 9 : right + 5 + row * 9;
				double before = 0;
				for (int i = -4; i <= 4; i++) {
					int z = i * 7;
					double n = hash(i * 4.7 + side * 9.1 + row * 3.3);
					int high = n < .25 ? 4 + (int) (n * 20) : 14 + row * 5 + (int) (hash(n * 77) * 5);
					pillar(nave, x, z, high, n);
					if (before > 12 && high > 12) {
						arch(nave, x, z - 7, z, 11 + row * 5, n > .55);
					}
					before = high;
					if (row == 0 && high > 12) {
						// A bowl of fire, as inside.
						nave.box(x - side * 2, 6, z, x - side * 2, 6, z, CARVED).set(x - side * 2, 7, z, COALS).set(x - side * 2, 8, z, FIRE);
						all.lamp(new Vec3(x - side * 2.5, 8.6, z), 0x46DDE4, .9, 9);
					}
				}
			}
		}
		all.add(nave, onGrid(0, 0, 0, 1));
		// The way from the gate to the keep, a bridge with a piece missing.
		Voxels bridge = new Voxels();
		bridge.box(-3, -3, back - 58, 3, 0, back - 1, (x, y, z) -> {
			int far = back - z;
			boolean gap = far > 27 + 2 * noise(x * .9) && far < 35 - 2 * noise(x * .7 + 5);
			if (gap || y == 0 && Math.abs(x) < 3 || y < -1 && Math.abs(x) > 2 - (y + 1)) {
				return null;
			}
			return y == 0 ? Math.floorMod(z, 3) == 0 ? CARVED : null : y == -1 && Math.abs(x) < 2 ? PATH : stone(x, y, z);
		});
		all.add(bridge, onGrid(0, 0, 0, 1));
		// The keep itself, right under the sun, which stands between its two towers.
		all.add(keep(), onGrid(-34, -52, back - 100, 2));
		// Towers all round, some of them broken off.
		double[][] towers = {{-52, -58, 5, 40}, {57, -50, 5, 46}, {-66, -12, 6, 37}, {62, 10, 5, 41}, {-44, 42, 5, 34}, {40, 52, 6, 45}, {-10, 68, 5, 36}, {92, -36, 7, 55}, {-98, 24, 7, 50}, {-86, -86, 7, 58}};
		for (int i = 0; i < towers.length; i++) {
			double[] one = towers[i];
			all.add(tower(one[2], (int) one[3], i), onGrid(one[0], -52, one[1], 2));
		}
	}

	/** Eight-sided, on a foot; broken ones end in a jagged top. */
	private static void pillar(Voxels to, int x, int z, int high, double n) {
		to.box(x - 2, 0, z - 2, x + 2, 0, z + 2, SMOOTH).box(x - 2, 1, z - 2, x + 2, 1, z + 2, (px, y, pz) -> Math.abs(px - x) + Math.abs(pz - z) < 4 ? CARVED : null);
		to.box(x - 1, 2, z - 1, x + 1, high, z + 1, (px, y, pz) -> y > high - 3 * hash(px * 2.3 + pz * 5.1 + n * 31) ? null : Math.abs(px - x) + Math.abs(pz - z) == 2 ? y % 6 == 0 ? CARVED : BRICKS : PILLAR);
		if (high > 12) {
			to.box(x - 2, high - 3, z - 2, x + 2, high - 3, z + 2, SMOOTH);
		}
	}

	/** A pointed arch along z, whole or with its keystone gone. */
	private static void arch(Voxels to, int x, int z0, int z1, int y, boolean whole) {
		double middle = (z0 + z1) / 2.0;
		double wide = (z1 - z0) / 2.0;
		to.box(x - 1, y - 6, z0 + 1, x + 1, y + 3, z1 - 1, (px, py, pz) -> {
			double u = Math.abs(pz - middle) / wide;
			double under = y - 6 + 6.5 * Math.sqrt(Math.max(0, 1 - Math.pow(u, 1.5)));
			return py < under || !whole && u < .45 + .2 * hash(px * 3 + py * 7) || Math.abs(px - x) == 1 && py > y + 1 ? null : stone(px, py, pz);
		});
	}

	/** The front of a cathedral of blocks two metres large, 34 of them wide, low in the middle and with a tower on either side. */
	private static Voxels keep() {
		Voxels keep = new Voxels();
		keep.box(6, 0, 0, 28, 35, 12, (x, y, z) -> {
			double gable = 35 - Math.abs(x - 17) * .8;
			if (y > gable || z < 12 && x > 6 && x < 28 && y < gable - 1) {
				return null;
			}
			double r = Math.hypot(x - 17, y - 27.5);
			boolean window = z == 12 && (r < 4.6 && r > 1.4 && Math.abs(Math.sin(Math.atan2(y - 27.5, x - 17) * 4)) > .35 || x % 3 != 1 && y > 12 && y < 20 && Math.abs(x - 17) > 1);
			return window ? PANES : z == 12 && (x + 1) % 6 == 0 ? PILLAR : y % 11 == 0 || r < 5.6 ? SMOOTH : stone(x, y, z);
		});
		for (int side : new int[] {0, 1}) {
			int x0 = side == 0 ? -3 : 28;
			int top = side == 0 ? 52 : 45;
			keep.box(x0, 0, 3, x0 + 9, top, 13, (x, y, z) -> {
				boolean inside = x > x0 && x < x0 + 9 && z > 3 && z < 13;
				if (inside || y > top - 7 * hash(x * 3.3 + z * 1.9 + side) * side) {
					return null;
				}
				boolean slit = z == 13 && (x - x0 == 3 || x - x0 == 6) && y % 12 > 3 && y % 12 < 10 && y > 20;
				return slit ? hash(y / 12 + side * 3 + x) < .75 ? PANES : DARK : (x == x0 || x == x0 + 9) && z == 13 ? PILLAR : y % 12 == 0 ? SMOOTH : stone(x, y, z);
			});
			if (side == 0) {
				for (int y = 0; y <= 20; y++) {
					double r = 6.5 * (1 - y / 20.5);
					keep.box(x0 - 2, top + y, 1, x0 + 11, top + y, 15, (x, py, z) -> Math.max(Math.abs(x - x0 - 4.5), Math.abs(z - 8)) <= r ? TILES : null);
				}
			}
		}
		return keep.shine(PANES, 1.6).dye(PANES, GLASS);
	}

	private static Voxels tower(double wide, int high, int n) {
		Voxels tower = new Voxels();
		boolean broken = hash(n * 7.7) < .45;
		int r = (int) Math.ceil(wide) + 2;
		tower.box(-r, 0, -r, r, high + 4, r, (x, y, z) -> {
			double d = Math.hypot(x, z);
			double flare = y > high - 5 ? 1.1 : 0;
			if (d > wide + flare || d < wide + flare - 1.3) {
				return null;
			}
			if (broken && y > high - 9 * noise(Math.atan2(z, x) * 1.6 + n * 5 + 20)) {
				return null;
			}
			if (y > high) {
				return y < high + 3 && Math.sin(Math.atan2(z, x) * 8) > 0 ? SMOOTH : null;
			}
			int floor = y / 9;
			boolean window = y % 9 > 3 && y % 9 < 7 && Math.abs(Math.sin(Math.atan2(z, x) * 2 + floor)) < .22 && hash(floor * 3.1 + n + Math.signum(x) + 2 * Math.signum(z)) < .6 && y > 16;
			return window ? PANES : y % 9 == 0 || y == high - 5 ? SMOOTH : stone(x, y, z);
		});
		return tower.shine(PANES, 1.6).dye(PANES, GLASS);
	}

	/** The blow runs through the lines before the walls go. */
	@Override
	void cues(double[] cues, double t) {
		cues[6] = Math.max(0, t - STRIKE) * 20;
		cues[7] = ramp(t, STRIKE, STRIKE + .04) * (1 - ramp(t, STRIKE + .3, STRIKE + 1.6)) * 1.3;
	}

	/** When the pair of fires number {@code i} lights up, the first being the one next to the gate. */
	private static double lit(int i) {
		return .75 + i * .34;
	}

	private double fireZ(int i) {
		return lerp(place.back + 1.6, place.front - 2.2, i / (FIRES - 1.0));
	}

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		double from = place.back - .9;
		double k = glide(WALK, HALT);
		double walked = -from * k;
		stand(s, 0, 0, from + walked, 0);
		if (t < WALK - .2) {
			gone(s);
		}
		double stride = Math.min(ramp(t, WALK, WALK + .4), 1 - ramp(t, HALT - .3, HALT)) * .58;
		knight(s, walked, stride);
		int step = (int) Math.floor(walked / (STEP * 1.4) + .5);
		if (step != steps && t < HALT + .1) {
			steps = step;
			footfall(s, place.at(step % 2 == 0 ? .22 : -.22, .05, from + walked + .3));
		}
		drag(s, dt, from + walked);
		if (at(STRIKE)) {
			strike(s);
		}
	}

	/** The sword trails behind on the ground, is swung up and comes down before the feet. */
	private void knight(Scene s, double walked, double stride) {
		double drag = 1 - way(HALT - .05, HALT + .3);
		double up = way(HALT, HALT + .5) * (1 - ramp(t, STRIKE - .14, STRIKE));
		double down = ramp(t, STRIKE - .10, STRIKE) * (1 - way(STRIKE + .25, length));
		double swing = Math.sin(walked / (STEP * 1.4) * Math.PI);
		double heave = Math.abs(Math.cos(walked / (STEP * 1.4) * Math.PI));
		move(s, walked, stride, limbs -> {
			limbs.to("right_arm", .72 + swing * .06, .10, .22, drag);
			limbs.to("left_arm", -.05 - swing * stride * .8, 0, -.12, drag);
			limbs.to("right_arm", -2.85, -.25, .10, up);
			limbs.to("left_arm", -2.75, .45, 0, up);
			limbs.to("right_arm", -.62, -.20, 0, down);
			limbs.to("left_arm", -.70, .50, 0, down);
			limbs.turn("head", .16 * drag - .22 * up + .25 * down, swing * stride * .12, 0);
			limbs.turn("body", .10 * drag * stride + .20 * down, swing * stride * .14, 0);
			limbs.move("root", 0, heave * stride * .8, 0);
		});
	}

	private void sounds(Scene s) {
		Vec3 gate = place.at(0, 3, place.back);
		if (at(.05)) {
			s.sound(place.at(0, 3, -4), Clip.OMEN, .45, .55);
			for (double w = .1; w < 2; w += .22) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 6), rnd(-8, 8)), Clip.BASALT, rnd(.25, .4), rnd(.5, .65)));
			}
		}
		for (int i = 0; i < FIRES; i++) {
			if (at(lit(i))) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 fire = place.at(side < 0 ? place.left + .8 : place.rightWall - .8, 1.7, fireZ(i));
					s.sound(fire, Clip.FLAME, .30, rnd(.65, .75));
					s.sound(fire, Clip.IGNITE, .35, rnd(.55, .7));
					s.burst(fire, 16, Burst.of(SOUL).speed(1.4).up(2.4).life(.7).size(.05).gravity(-1));
				}
			}
		}
		if (at(GATE)) {
			s.sound(gate, Clip.GATE, .8, .6);
			for (double w = 0; w < OPEN - GATE; w += .17) {
				s.cue(w, () -> s.sound(gate, Clip.CHAIN, .55, rnd(.5, .65)));
				s.cue(w + .06, () -> s.sound(gate, Clip.RATCHET, .4, rnd(.5, .6)));
			}
		}
		if (at(OPEN)) {
			s.sound(gate, Clip.HEAVY_CORE, .8, .55);
			s.sound(gate, Clip.IRON_HIT, .5, .5);
			s.shake(.25);
		}
	}

	private void footfall(Scene s, Vec3 foot) {
		s.sound(foot, Clip.RAVAGER_STEP, .55, rnd(.6, .7));
		s.sound(foot, Clip.CHAINMAIL, .6, rnd(.6, .75));
		s.sound(foot, Clip.BONE_STEP, .4, rnd(.55, .65));
		s.wave(foot, 1.9, SOUL.times(.35)).life(.5);
		s.burst(foot, 8, Burst.of(SMOKE).kind(Burst.Kind.SMOKE).speed(1.5).up(.4).life(1.1).size(.4).drag(3).gravity(0).dark(.7));
		s.burst(foot, 6, Burst.of(SOUL).speed(1.2).up(1).life(.8).size(.035).gravity(-.8));
		s.shake(.16);
	}

	/** Where its point scratches along the ground there are sparks, and a sound of iron on stone. */
	private void drag(Scene s, double dt, double z) {
		if (z < place.back + 1.2 || t > HALT) {
			return;
		}
		Vec3 tip = place.at(-.85, .06, z - 1.05);
		s.burst(tip, Maths.count(46, dt), Burst.of(SPARKS).towards(place.way(-.2, .5, -1), .5).speed(3.2).life(.42).size(.028).gravity(9));
		if (Maths.chance(5, dt)) {
			s.sound(tip, Clip.GRIND, rnd(.10, .18), rnd(.8, 1.1));
		}
	}

	private void strike(Scene s) {
		Vec3 at = place.at(-.3, .06, 1.5);
		s.sound(at, Clip.SMASH, .9, .5);
		s.sound(at, Clip.TRIDENT_GROUND, .8, .5);
		s.sound(at, Clip.EXPLOSION, .3, .5);
		s.cue(.08, () -> s.sound(at, Clip.FLAME, .6, .5));
		s.shake(.9);
		s.wave(at, 11, SOUL.times(.32)).life(.9).bend(.05).crack(3.4);
		s.burst(at, 70, Burst.of(SOUL, PALE).speed(7).up(2).life(.9).size(.05).gravity(7));
		for (int i = 0; i < 52; i++) {
			double h = i / 52.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .12, Math.sin(h));
			s.burst(at.add(way.x * .7, .15, way.z * .7), 2, Burst.of(SMOKE).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 10)).life(1.4).size(.7).drag(2).gravity(0).dark(.75));
		}
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double dusk = ramp(t, .1, 1.1) * (1 - ramp(t, STRIKE, length + after));
		post.tint(.74, .84, 1.0, dusk * .8);
		post.vignette(Light.rgb(.004, .010, .018), dusk * .35);
		double flare = 1 + 1.6 * ramp(t, STRIKE, STRIKE + .05) * (1 - ramp(t, STRIKE + .1, STRIKE + .9));
		double end = 1 - ramp(t, length, length + after);
		for (int i = 0; i < FIRES; i++) {
			double k = ease(ramp(t, lit(i), lit(i) + .25)) * end;
			if (k <= 0) {
				continue;
			}
			double burst = 1 + 1.4 * (1 - ramp(t, lit(i), lit(i) + .5));
			for (int side = -1; side <= 1; side += 2) {
				Vec3 fire = place.at(side < 0 ? place.left + .8 : place.rightWall - .8, 1.9, fireZ(i));
				double waver = .85 + .3 * noise(t * 7 + i * 5 + side);
				d.lamp(fire, 8, SOUL.times(.50 * k * waver * flare * burst));
				d.glow(fire, 1.3 * burst, SOUL.times(.22).fade(k * waver), 0);
			}
		}
		gateLight(d);
		double seen = ramp(t, WALK - .1, WALK + .8) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, SOUL, .55 * seen, .022 * seen);
		eyes(s, d);
	}

	/** Mist wells out of the open gate. */
	private void gateLight(Draw d) {
		double k = ramp(t, GATE + .2, OPEN) * (1 - ramp(t, HALT - .5, STRIKE));
		if (k <= 0) {
			return;
		}
		d.lamp(place.at(0, 1.2, place.back + .6), 5, SOUL.times(.5 * k));
		for (int i = 0; i < 14; i++) {
			double life = (t * .5 + hash(i * 1.7)) % 1;
			Vec3 at = place.at((hash(i * 2.1) - .5) * 4 * (.7 + life * .6), .3 + hash(i) * .5, place.back + life * 4.5);
			d.smoke(at, .8 + life * .9, Light.of(0x2C5A66, .5).fade(.40 * k * Math.sin(life * Math.PI)), .4, .35, i * 2.7);
		}
	}

	/** Two points of light in the dark before anything else is to be seen of it. */
	private void eyes(Scene s, Draw d) {
		double k = ramp(t, GATE + .1, GATE + .5) * (1 - ramp(t, length - .1, length + .8));
		Body body = s.body(boss());
		if (k <= 0 || body == null) {
			return;
		}
		double big = body.height() / 2.4;
		double z = Math.max(place.here(body.feet()).z + .30 * big, place.back + .04);
		for (int i = -1; i <= 1; i += 2) {
			Vec3 eye = place.at(i * .125 * 1.2 * big, 2.06 * big, z);
			d.glow(eye, .11, PALE.fade(k), 1);
			d.glow(eye, .38, SOUL.times(.4).fade(k), 0);
		}
	}

	@Override
	void build(Things things, double t, double there) {
		gate(things, t, there);
		banners(things, t, there);
		for (int i = 0; i < FIRES; i++) {
			double k = ease(ramp(t, lit(i) - .65, lit(i) - .05)) * there;
			if (k <= 0) {
				continue;
			}
			for (int side = -1; side <= 1; side += 2) {
				Matrix4d m = place.frame(side < 0 ? place.left + .8 : place.rightWall - .8, -1.7 * (1 - k), fireZ(i));
				things.block(SMOOTH, m, .9, .25, .9);
				things.block(PILLAR, new Matrix4d(m).translate(0, .25, 0), .45, .85, .45);
				things.block(CARVED, new Matrix4d(m).translate(0, 1.1, 0), .85, .35, .85);
				things.block(COALS, new Matrix4d(m).translate(0, 1.3, 0), .7, .2, .7);
				if (t > lit(i)) {
					double high = ease(ramp(t, lit(i), lit(i) + .2)) * (1.05 + .10 * Math.sin(t * 9 + i * 3 + side));
					things.bright(FIRE, new Matrix4d(m).translate(0, 1.45, 0), .85, high, .85);
				}
			}
		}
	}

	/** Torn red cloths with a black stripe, falling open between the pillars of both side walls one after another. */
	private void banners(Things things, double t, double there) {
		for (int i = 0; i < FIRES - 1; i++) {
			// They burn away with the wall they hang on.
			double k = ease(ramp(t, lit(i) + .2, lit(i) + .75)) * (1 - ramp(t, STRIKE + .1, STRIKE + .5)) * there;
			if (k <= 0) {
				continue;
			}
			double z = (fireZ(i) + fireZ(i + 1)) / 2;
			for (int side = -1; side <= 1; side += 2) {
				Matrix4d m = place.frame(side < 0 ? place.left + .09 : place.rightWall - .09, 6.3, z).rotateY(-side * Math.PI / 2)
						.rotateX(.03 + .02 * Math.sin(t * 1.3 + i * 2 + side));
				things.block(BEAM, new Matrix4d(m).translate(0, 0, .03), 1.9, .14, .16);
				for (int strip = -2; strip <= 2; strip++) {
					double long_ = (3.5 - Math.abs(strip) * .28 - hash(i * 5 + strip * 2.3 + side) * .5) * k;
					things.block(strip == 0 ? SHADE : CLOTH, new Matrix4d(m).translate(strip * .32, -long_, 0), .32, long_, .05);
				}
			}
		}
	}

	private void gate(Things things, double t, double there) {
		double up = ease(ramp(t, .7, 1.7)) * there;
		if (up <= 0) {
			return;
		}
		double z = place.back;
		double sunk = -(HIGH + 1.4) * (1 - up);
		for (int side = -1; side <= 1; side += 2) {
			Matrix4d m = place.frame(side * (WIDE + .35), sunk, z + .35);
			things.block(SMOOTH, m, 1.1, .4, 1.0);
			for (int y = 0; y < HIGH; y++) {
				things.block(y == HIGH - 1 ? CARVED : PILLAR, new Matrix4d(m).translate(0, .4 + y, 0), .8, 1, .7);
			}
		}
		// What lies behind it is only black, whatever the wall is made of there.
		things.block(DARK, place.frame(0, sunk, z), WIDE * 2, HIGH + .3, .06);
		// The arch, in steps.
		for (int i = -3; i <= 3; i++) {
			things.block(i == 0 ? CARVED : BRICKS, place.frame(i * .9, sunk + HIGH + .15 - Math.abs(i) * .14, z + .3).rotateZ(-i * .07), .92, .95, .75);
		}
		double raised = ease(ramp(t, GATE, OPEN)) * (HIGH - .55);
		for (int x = -2; x <= 2; x++) {
			for (int y = 0; y < HIGH; y++) {
				double at = y + raised;
				// What has gone up behind the arch is not to be seen any more.
				double high = Math.min(1, HIGH + .1 - at);
				if (high > .02) {
					things.block(BARS, place.frame(x, sunk + at, z + .16), 1, high, 1);
				}
			}
		}
	}
}
