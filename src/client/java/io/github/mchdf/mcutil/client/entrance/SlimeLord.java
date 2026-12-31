package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 끈적 군주: slime runs down the walls of a green cave. A drop falls and has a face; then small blobs come hopping out of
 * every corner and melt into it, and with each of them it swells and wobbles, until it fills the room. It squashes flat,
 * jumps up to the ceiling and comes down with a splat that reaches all the walls. The awakened one does the same with embers
 * in black rock.
 */
final class SlimeLord extends Entrance {
	/** What it is made of, green or glowing. */
	private record Stuff(BlockState jelly, BlockState eye, BlockState crumb, Light glow, Light shine, Light mist, Clip hop, Clip drip, Clip ooze) {
	}

	private static final Stuff SLIME = new Stuff(Blocks.SLIME_BLOCK.defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.GREEN).defaultBlockState(),
			Blocks.SLIME_BLOCK.defaultBlockState(), Light.of(0x8CF26A, 1.6), Light.of(0xDDF7CC, 1.5), Light.of(0x9DB9A0, .10), Clip.SMALL_SQUISH, Clip.DRIP, Clip.OOZE);
	private static final Stuff EMBER = new Stuff(Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState(),
			Blocks.MAGMA_BLOCK.defaultBlockState(), Light.of(0xFF7A22, 2.4), Light.of(0xFFB070, 1.7), Light.of(0x6A3A26, .16), Clip.SMALL_SQUISH, Clip.LAVA_POP, Clip.OOZE);
	private static final BlockState COLUMN = Blocks.POLISHED_BASALT.defaultBlockState();
	private static final BlockState CRUST = Blocks.BLACKSTONE.defaultBlockState();

	private static final double DROP = .85;
	private static final double SPLAT = 1.22;
	private static final double FIRST = 1.75;
	private static final double LAST = 4.05;
	private static final double SQUAT = 4.45;
	private static final double JUMP = 4.86;
	private static final double SLAM = 5.74;
	private static final int BLOBS = 40;
	/** How large it is made by the drop alone, 1 being all of it. */
	private static final double SMALL = .17;
	/** How wide it is when it is as big as it gets, in blocks. */
	private static final double BIG = 3.12;
	/** How long it takes a blob to push itself out of a joint. */
	private static final double OUT = .30;

	/**
	 * A small one: where it comes out and which way that is, where it meets the big one, how many hops of how many seconds it
	 * needs, when it gets there, how large it is and how much of the big one it makes up.
	 */
	private record Blob(Vec3 from, Vec3 out, Vec3 to, int hops, double hop, double arrives, double size, double part) {
		double starts() {
			return arrives - hops * hop - OUT;
		}
	}

	private Stuff stuff = SLIME;
	private final List<Blob> blobs = new ArrayList<>();

	SlimeLord() {
		super(6.5, 2.4);
	}

	private boolean hot() {
		return stuff == EMBER;
	}

	/** The awakened one is a magma cube; who it is may be told before it is there. */
	private boolean awakened() {
		Wire.Boss said = Session.get(Wire.Boss.class);
		return Minecraft.getInstance().level.getEntity(boss()) instanceof MagmaCube || said != null && "slime_lord".equals(said.id()) && said.awakened();
	}

	@Override
	void terrain() {
		stuff = awakened() ? EMBER : SLIME;
		gather();
		BlockState[] floor = hot() ? blocks(Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BLACKSTONE, Blocks.BASALT)
				: blocks(Blocks.MOSSY_COBBLESTONE, Blocks.TUFF, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE);
		BlockState[] wall = hot() ? blocks(Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE)
				: blocks(Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.DARK_PRISMARINE);
		terrain.turn(cell -> {
			double patch = noise(cell.x() * .38 + 23) * .4 + noise(cell.z() * .38 + 71) * .4 + noise(cell.y() * .5 + 9) * .2 + (cell.n() - .5) * .26;
			BlockState[] of = cell.floor() ? floor : wall;
			return patch > .60 ? of[0] : patch > .47 ? of[1] : patch > .36 ? of[2] : of[3];
		}, cell -> {
			// It runs down: over the ceiling first, then down the walls in tongues and along the floor to the middle.
			double tongue = noise((cell.x() + cell.z()) * .7 + 40) * .5;
			double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
			return (cell.ceiling() ? cell.from(0, 0) * .045 : cell.wall() ? .4 + tongue + (place.top - cell.y()) * .10 : 1.0 + Math.max(0, edge) * .085) + cell.other(1) * .22;
		});
	}

	private static BlockState[] blocks(net.minecraft.world.level.block.Block... blocks) {
		BlockState[] states = new BlockState[blocks.length];
		for (int i = 0; i < blocks.length; i++) {
			states[i] = blocks[i].defaultBlockState();
		}
		return states;
	}

	/** Thinks up where all the small ones come from. */
	private void gather() {
		blobs.clear();
		double sum = 0;
		for (int i = 0; i < BLOBS; i++) {
			sum += part(i);
		}
		double grown = SMALL;
		for (int i = 0; i < BLOBS; i++) {
			double u = i / (BLOBS - 1.0);
			double along = hash(i * 3.7 + 1) * .84 + .08;
			double x = lerp(place.left, place.rightWall, along);
			double z = lerp(place.back, place.front, along);
			double y = hash(i * 7.9) < .55 ? 0 : 1.2 + hash(i * 5.1) * 3.4;
			Vec3 from;
			Vec3 out;
			if (i < 7) {
				// The first ones have dropped from the ceiling not far away.
				double h = i * 2.4 + 1;
				from = new Vec3(Math.cos(h) * (1.8 + hash(i) * 1.6), place.top, Math.sin(h) * (1.8 + hash(i) * 1.6));
				out = new Vec3(0, -1, 0);
			} else {
				int side = i % 5;
				from = side < 2 ? new Vec3(x, y, place.back) : side == 2 ? new Vec3(place.left, y, z) : side == 3 ? new Vec3(place.rightWall, y, z)
						: new Vec3(i % 2 == 0 ? place.left + .2 : place.rightWall - .2, y, i % 4 < 2 ? place.back + .2 : place.front - .2);
				out = side < 2 ? new Vec3(0, 0, 1) : side == 2 ? new Vec3(1, 0, 0) : side == 3 ? new Vec3(-1, 0, 0)
						: new Vec3(-Math.signum(from.x), 0, -Math.signum(from.z)).scale(.7);
			}
			double share = (1 - SMALL) * part(i) / sum;
			double reach = grown * BIG * .5;
			double away = Math.hypot(from.x, from.z);
			Vec3 to = new Vec3(from.x / away * reach * .8, reach * .7, from.z / away * reach * .8);
			int hops = (int) Math.max(1, Math.round((away - reach) / 1.7));
			double arrives = lerp(FIRST, LAST, Math.pow(u, .85)) + (hash(i * 2.9) - .5) * .05;
			blobs.add(new Blob(from, out, to, hops, lerp(.36, .29, u), arrives, lerp(.34, .74, u) * (.8 + .4 * hash(i * 6.3)), share));
			grown += share;
		}
	}

	private static double part(int i) {
		return .5 + 1.2 * i / BLOBS + hash(i * 9.1) * .5;
	}

	// ---- the big one ----

	/** Swells with a jerk and wobbles until it has settled, from 0 to 1. */
	private static double spring(double u) {
		return u <= 0 ? 0 : 1 - Math.exp(-7 * u) * Math.cos(16 * u);
	}

	/** How large it is by now, 1 being all of it. */
	private double size() {
		double size = SMALL * spring(t - SPLAT);
		for (Blob blob : blobs) {
			size += blob.part * spring(t - blob.arrives);
		}
		return Math.max(.03, size);
	}

	/** How tall it is for its size: flat below 1, stretched above. */
	private double tall() {
		double tall = 1;
		if (t < SQUAT) {
			tall -= .75 * Math.exp(-6 * (t - SPLAT)) * Math.cos(14 * (t - SPLAT));
			for (Blob blob : blobs) {
				double u = t - blob.arrives;
				if (u > 0 && u < 1.2) {
					tall += .17 * Math.exp(-5 * u) * Math.sin(17 * u);
				}
			}
			// It hops a little on the spot while it is still small, for joy.
			return Maths.clamp(tall, .35, 1.7);
		}
		if (t < JUMP) {
			return lerp(1, .44, Maths.out3(ramp(t, SQUAT, JUMP - .10))) + .05 * Math.sin(t * 55) * ramp(t, SQUAT + .2, JUMP - .1);
		}
		if (t < SLAM) {
			// Long as it shoots up, round while it hangs there, long again as it falls.
			double up = 1 - ramp(t, JUMP + .10, JUMP + .42);
			return lerp(.44, 1, ramp(t, JUMP, JUMP + .05)) + .42 * up * ramp(t, JUMP, JUMP + .07) - .10 * Math.sin(ramp(t, JUMP + .3, SLAM - .2) * Math.PI) + .30 * ramp(t, SLAM - .22, SLAM);
		}
		double u = t - SLAM;
		return 1 - .68 * Math.exp(-4.6 * u) * Math.cos(12.5 * u) * (1 - ramp(t, length - .15, length));
	}

	/** How high it is above the floor. */
	private double high() {
		if (t < JUMP || t > SLAM) {
			return 0;
		}
		double most = place.top - BIG - .12;
		return most * (t < JUMP + .46 ? Maths.out3(ramp(t, JUMP, JUMP + .46)) : 1 - Math.pow(ramp(t, JUMP + .56, SLAM), 2.4));
	}

	@Override
	void play(Scene s, double dt) {
		drops(s, dt);
		small(s);
		// The drop looks round for the others before it looks at the party.
		double look = t < FIRST + .8 ? 1.1 * Math.sin((t - SPLAT - .15) * 5.2) * ramp(t, SPLAT + .15, SPLAT + .3) * (1 - ramp(t, FIRST + .2, FIRST + .7)) : 0;
		stand(s, 0, 0, 0, look);
		if (t < SPLAT) {
			gone(s);
		}
		slime(s);
		if (at(SPLAT)) {
			Vec3 at = place.at(0, .1, 0);
			s.sound(at, Clip.SPLAT, .8, .8);
			s.sound(at, stuff.ooze, .7, .7);
			crumbs(stuff.crumb, at, 16, .2, 2.2, new Vec3(0, 1.4, 0));
			s.wave(at, 2.2, stuff.glow.times(.12)).life(.5);
			s.cue(.28, () -> s.sound(at, Clip.SMALL_SQUISH, .7, .8));
		}
		if (at(SQUAT)) {
			Vec3 at = place.at(0, .5, 0);
			s.sound(at, stuff.ooze, .9, .5);
			s.cue(.12, () -> s.sound(at, Clip.SQUISH, .7, .5));
		}
		if (at(JUMP)) {
			Vec3 at = place.at(0, .3, 0);
			s.sound(at, hot() ? Clip.MAGMA_JUMP : Clip.SQUISH, 1, .55);
			s.sound(at, Clip.GUST, .35, .6);
			s.shake(.3);
			s.wave(at, 4.5, stuff.glow.times(.10)).life(.5).bend(.03);
			crumbs(stuff.crumb, at, 26, 1.2, 2.4, new Vec3(0, 1.6, 0));
		}
		if (at(JUMP + .44)) {
			s.sound(place.at(0, place.top - 1, 0), Clip.SMALL_SQUISH, .7, .55);
		}
		if (at(SLAM - .24)) {
			s.sound(place.at(0, 3, 0), Clip.SMASH_AIR, .5, .55);
		}
		if (at(SLAM)) {
			slam(s);
		}
	}

	private void slime(Scene s) {
		double size = size();
		double tall = tall();
		// As much of it as before, however flat it is.
		double wide = Math.pow(tall, -.5);
		Body body = s.body(boss());
		if (body != null) {
			// Every blob gives it a push. It leans about its own middle and not about that of the grown one.
			Vector3f lean = new Vector3f();
			for (Blob blob : blobs) {
				double u = t - blob.arrives;
				if (u > 0 && u < 1.2) {
					double k = .26 * Math.exp(-4.5 * u) * Math.sin(11 * u);
					Vec3 way = place.way(-blob.from.x, 0, -blob.from.z).normalize();
					lean.add((float) (way.z * k), 0, (float) (-way.x * k));
				}
			}
			double most = Math.min(.24, lean.length());
			Quaternionf turn = lean.length() < 1e-4 ? new Quaternionf() : new Quaternionf().rotationAxis((float) most, lean.normalize());
			Vector3f off = new Vector3f(0, (float) (size * BIG * tall * .5 - body.height() / 2), 0);
			Vector3f by = new Vector3f(off).sub(turn.transform(new Vector3f(off)));
			s.tumble(body, new Vec3(by.x, by.y + high(), by.z), turn, 1);
		}
		move(s, 0, 0, state -> {
			if (state instanceof SlimeRenderState slime) {
				double grown = t < length ? size * Math.sqrt(wide * tall) : 1;
				slime.scale *= (float) grown;
				slime.squish = (float) ((slime.size * .5 + 1) * (Math.sqrt(tall / wide) - 1));
				// As bright as the small ones, until the light of the room has it in the end.
				slime.lightCoords = LightCoordsUtil.lightCoordsWithEmission(slime.lightCoords, (int) Math.round(15 * (1 - ramp(t, SLAM + .3, length + after - .2))));
			}
		}, limbs -> {
			if (hot()) {
				// The game pulls the slices of a magma cube apart as far as it is stretched, which would be much too far here.
				double squish = Math.max(0, 4 * (Math.sqrt(tall / wide) - 1));
				double gap = Math.min(.45, squish * .3);
				for (int i = 0; i < 8; i++) {
					limbs.move("cube" + i, 0, (4 - i) * 1.7 * (squish - gap), 0);
				}
			}
		});
	}

	private void slam(Scene s) {
		Vec3 at = place.at(0, .06, 0);
		s.sound(at, Clip.SPLAT, 1, .5);
		s.sound(at, Clip.SMASH, .75, .5);
		s.sound(at, Clip.HEAVY_SPLASH, .5, .5);
		s.sound(at, Clip.SQUISH, 1, .5);
		s.cue(.16, () -> s.sound(at, Clip.SPLAT, .7, .6));
		s.cue(.30, () -> s.sound(at, stuff.ooze, .8, .55));
		s.shake(.9);
		s.wave(at, 11, stuff.glow.times(.13)).life(.9).bend(.06);
		crumbs(stuff.crumb, at, 70, 1.6, 5, new Vec3(0, 2.6, 0));
		for (int i = 0; i < 60; i++) {
			double h = i / 60.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .16, Math.sin(h));
			s.burst(at.add(way.x * 1.6, .25, way.z * 1.6), i % 3 == 0 ? 1 : 0, Burst.of(stuff.mist).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 11)).life(1.2).size(.6).drag(2).gravity(0).dark(.6));
			s.burst(at.add(way.x * 1.5, .3, way.z * 1.5), 3, Burst.of(stuff.glow.times(.7), stuff.glow.times(.3)).towards(new Vec3(way.x, .8, way.z), .35).speed(rnd(4, 10)).life(1).size(.055).gravity(13).drag(.3));
		}
		for (int i = 0; i < GLOBS; i++) {
			int n = i;
			s.cue(flight(i), () -> {
				Vec3 hit = place.at(glob(n).x, glob(n).y, glob(n).z);
				s.sound(hit, Clip.SPLAT, rnd(.25, .5), rnd(.55, .9));
				crumbs(stuff.crumb, hit, 5, .2, 1.6, new Vec3(0, .2, 0));
			});
		}
	}

	// ---- the small ones ----

	private void small(Scene s) {
		for (Blob blob : blobs) {
			double starts = blob.starts();
			if (at(starts + .05)) {
				Vec3 at = place.at(blob.from.x, blob.from.y, blob.from.z);
				s.sound(at, stuff.ooze, .35, rnd(.8, 1.1));
				crumbs(stuff.crumb, at.add(place.way(blob.out.x * .3, blob.out.y * .3, blob.out.z * .3)), 3, .2, 1, Vec3.ZERO);
			}
			for (int hop = 1; hop < blob.hops; hop++) {
				if (at(starts + OUT + hop * blob.hop)) {
					Vec3 at = blobAt(blob, starts + OUT + hop * blob.hop);
					s.sound(place.at(at.x, at.y, at.z), stuff.hop, rnd(.2, .35), rnd(.8, 1.1));
					crumbs(stuff.crumb, place.at(at.x, .05, at.z), 2, .1, .8, Vec3.ZERO);
				}
			}
			if (at(blob.arrives)) {
				Vec3 at = place.at(blob.to.x, blob.to.y, blob.to.z);
				double heavy = ramp(blob.arrives, FIRST, LAST);
				s.sound(at, heavy < .5 ? Clip.SMALL_SQUISH : Clip.SQUISH, .45 + .3 * heavy, rnd(.55, .9));
				crumbs(stuff.crumb, at, 6, .2, 1.8, new Vec3(0, .8, 0));
				s.shake(.05 + .10 * heavy);
			}
		}
	}

	private Vec3 blobAt(Blob blob, double when) {
		double u = (when - blob.starts() - OUT) / blob.hop;
		if (u <= 0) {
			return blob.from;
		}
		double hop = Math.min(blob.hops - 1, Math.floor(u));
		// It sits still for a moment before every hop.
		double air = ramp(u - hop, hop == 0 ? 0 : .26, 1);
		double k = (hop + air) / blob.hops;
		double from = hop == 0 ? blob.from.y : 0;
		double to = hop == blob.hops - 1 ? blob.to.y : 0;
		double arc = (hop == 0 && from > 0 ? .1 : .55 + blob.size * .5) * 4 * air * (1 - air);
		return new Vec3(lerp(blob.from.x, blob.to.x, k), lerp(from, to, from > to ? air * air : air) + arc, lerp(blob.from.z, blob.to.z, k));
	}

	/** A cube with two eyes that looks where it hops, squashed on the ground and stretched in the air. */
	private void draw(Things things, Blob blob) {
		double u = t - blob.starts();
		double in = (t - blob.arrives) / .12;
		if (u <= 0 || in >= 1) {
			return;
		}
		Vec3 at = blobAt(blob, t);
		double hop = (u - OUT) / blob.hop;
		double q = hop - Math.floor(hop);
		double tall = hop <= 0 ? 1 : hop > 1 && q < .26 ? 1 - .42 * Math.sin(q / .26 * Math.PI) : 1 + .32 * Math.cos(ramp(q, .26, 1) * Math.PI) * Math.signum(.8 - q);
		double size = blob.size * ease(u / OUT) * (1 - .6 * Math.max(0, in));
		double bulge = hop <= 0 ? .5 * size : 0;
		cube(things, place.frame(at.x + blob.out.x * bulge, at.y + blob.out.y * (blob.out.y < 0 ? size : 0), at.z + blob.out.z * bulge)
				.rotateY(Math.atan2(blob.to.x - blob.from.x, blob.to.z - blob.from.z)), size, tall);
	}

	private void cube(Things things, Matrix4d m, double size, double tall) {
		double wide = size / Math.sqrt(tall);
		double high = size * tall;
		if (hot()) {
			// Slices of crust with the embers showing between them.
			things.bright(stuff.jelly, m, wide * .9, high * .98, wide * .9);
			for (int i = 0; i < 3; i++) {
				things.block(CRUST, new Matrix4d(m).translate(0, high * (.03 + i * .345), 0), wide, high * .25, wide);
			}
		} else {
			things.bright(stuff.jelly, m, wide, high, wide);
		}
		for (int side = -1; side <= 1; side += 2) {
			things.bright(stuff.eye, new Matrix4d(m).translate(side * wide * .24, high * .52, wide * .46), wide * .20, high * .20, wide * .14);
		}
	}

	// ---- what drips ----

	private static final int STRANDS = 26;
	private static final int GLOBS = 26;

	/** From where a strand of it hangs, and how long it is. */
	private Vec3 strand(int i) {
		double edge = i % 3 == 0 ? 1 : .55 + .4 * hash(i * 2.3);
		double h = i * 2.399 + hash(i) * .5;
		double k = edge / Math.max(Math.abs(Math.cos(h)), Math.abs(Math.sin(h)));
		double x = Math.cos(h) * k;
		double z = Math.sin(h) * k;
		return new Vec3(x < 0 ? -x * (place.left + .5) : x * (place.rightWall - .5), .7 + hash(i * 4.7) * 1.7, z < 0 ? -z * (place.back + .5) : z * (place.front - .5));
	}

	/** When a strand lets go of its next drop, counted in drops. */
	private static double dripping(int i, double t) {
		return (t + hash(i * 5.9) * 3) / (1.7 + hash(i * 3.1) * 1.4);
	}

	private void drops(Scene s, double dt) {
		if (at(.05)) {
			s.sound(place.at(0, place.top - 1, 0), stuff.ooze, .8, .5);
			for (double w = .1; w < 2; w += .19) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(1, 7), rnd(-8, 8)), rnd(0, 1) < .6 ? stuff.drip : hot() ? Clip.BASALT : Clip.MUD, rnd(.35, .6), rnd(.6, .9)));
			}
			if (hot()) {
				s.cue(.4, () -> s.sound(place.at(0, 3, -6), Clip.FIZZ, .25, .5));
			}
		}
		if (at(DROP)) {
			s.sound(place.at(0, place.top - 1, 0), stuff.ooze, .8, .8);
		}
		for (int i = 0; i < STRANDS && t < length; i++) {
			double now = dripping(i, t) % 1;
			double before = dripping(i, t - dt) % 1;
			if (t > 1 && before < .82 && now >= .82 && i % 2 == 0) {
				Vec3 at = strand(i);
				s.sound(place.at(at.x, 0, at.z), stuff.drip, rnd(.2, .4), rnd(.6, .9));
				crumbs(stuff.crumb, place.at(at.x, .05, at.z), 2, .05, .8, Vec3.ZERO);
			}
		}
	}

	/** Where a piece thrown off by the splat sticks: on the walls, all round. */
	private Vec3 glob(int i) {
		double along = (hash(i * 3.3 + 2) * .9 + .05);
		double y = .9 + hash(i * 6.1) * (place.top - 2.2);
		return switch (i % 4) {
			case 0 -> new Vec3(place.left, y, lerp(place.back, place.front, along));
			case 1 -> new Vec3(place.rightWall, y, lerp(place.back, place.front, along));
			case 2 -> new Vec3(lerp(place.left, place.rightWall, along), y, place.back);
			default -> new Vec3(lerp(place.left, place.rightWall, along), y, i % 8 == 3 ? place.front : place.back);
		};
	}

	private static double flight(int i) {
		return .26 + hash(i * 8.7) * .22;
	}

	/** It shines by itself, or one would hardly see it on dark walls. */
	private void block(Things things, Matrix4d m, double wide, double high, double deep) {
		things.bright(stuff.jelly, m, wide, high, deep);
	}

	/** What takes the corners from the room: boulders overgrown with moss, or columns of basalt. */
	private void rocks(Things things, double t, double there) {
		for (int corner = 0; corner < 4; corner++) {
			double left = corner % 2 == 0 ? 1 : -1;
			double back = corner < 2 ? 1 : -1;
			for (int i = 0; i < 6; i++) {
				int n = corner * 6 + i;
				double k = ease(ramp(t, .4 + hash(n * 1.3) * .8, 1.2 + hash(n * 1.3) * 1.1)) * there;
				if (k <= 0) {
					continue;
				}
				double u = i < 3 ? .5 + i * .85 : .5;
				double v = i < 3 ? .5 : .5 + (i - 2) * .85;
				double high = (hot() ? 2.9 : 1.9) * Math.exp(-Math.max(u, v) * .55) * (.8 + hash(n * 2.7) * .6);
				Matrix4d m = place.frame((left > 0 ? place.left : place.rightWall) + left * u, -high * (1 - k), (back > 0 ? place.back : place.front) + back * v);
				if (hot()) {
					for (double y = 0; y < high; y++) {
						things.block(COLUMN, new Matrix4d(m).translate(0, y, 0), .84, Math.min(1, high - y), .84);
					}
				} else {
					double size = .9 + hash(n * 4.9) * .5;
					things.block(i % 3 == 1 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
							m.translate(0, -.15, 0).rotateY(hash(n * 3.1) * 3).rotateX((hash(n * 5.3) - .5) * .5).rotateZ((hash(n * 6.7) - .5) * .5), size, high, size);
				}
			}
		}
	}

	@Override
	void build(Things things, double t, double there) {
		rocks(things, t, there);
		if (t < SPLAT) {
			// The first drop swells at the ceiling, hangs by a thread and falls.
			double k = ease(ramp(t, .15, DROP));
			double fall = Math.pow(ramp(t, DROP, SPLAT), 1.8);
			double size = .56 * k;
			double y = lerp(place.top - size * (.6 + .9 * ramp(t, .5, DROP)), 0, fall);
			block(things, place.frame(0, y, 0), size * (1 - .2 * ramp(fall, 0, .2)), size * (1.15 + .5 * ramp(fall, 0, .2)), size * (1 - .2 * ramp(fall, 0, .2)));
			block(things, place.frame(0, lerp(y + size, place.top - .15, fall), 0), size * .4 * (1 - fall), Math.max(.02, place.top - lerp(y + size, place.top - .15, fall)), size * .4 * (1 - fall));
		}
		if (t < LAST + .5) {
			for (Blob blob : blobs) {
				draw(things, blob);
			}
		}
		for (int i = 0; i < STRANDS; i++) {
			double k = ease(ramp(t, .3 + hash(i * 1.7) * .8, 1.3 + hash(i * 1.7) * 1.6)) * there;
			if (k <= 0) {
				continue;
			}
			Vec3 at = strand(i);
			double drop = dripping(i, t) % 1;
			double pull = Math.sin(ramp(drop, 0, .66) * Math.PI / 2) * (1 - ramp(drop, .66, .74));
			double long_ = at.y * k * (1 + .12 * pull);
			double fat = .34 + hash(i * 2.9) * .26;
			Matrix4d m = place.frame(at.x, place.top, at.z).rotateY(hash(i * 1.3) * 1.5);
			block(things, new Matrix4d(m).translate(0, -long_ * .4, 0), fat, long_ * .4, fat);
			block(things, new Matrix4d(m).translate(0, -long_ * .75, 0), fat * .62, long_ * .35, fat * .62);
			block(things, new Matrix4d(m).translate(0, -long_, 0), fat * .34, long_ * .25, fat * .34);
			// The drop at its end grows, and falls.
			double bead = fat * .55 * ease(ramp(drop, 0, .62)) * k;
			double fall = Math.pow(ramp(drop, .66, .82), 2);
			if (drop < .82 && bead > .02) {
				block(things, new Matrix4d(m).translate(0, -lerp(long_ + bead * .7, place.top, fall), 0), bead, bead * (1.1 + .6 * ramp(fall, 0, .1)), bead);
			}
		}
		ooze(things, t, there);
	}

	/** What runs down the walls from the beginning, and what the splat has thrown onto them. */
	private void ooze(Things things, double t, double there) {
		for (int i = 0; i < 24; i++) {
			double k = ease(ramp(t, .5 + hash(i * 2.1) * .7, 2.2 + hash(i * 2.1) * 2.4)) * there;
			if (k > 0) {
				double along = (Math.floor(i / 4.0) + .2 + .6 * hash(i * 4.3)) / 6;
				double long_ = (1.2 + hash(i * 7.3) * 3.4) * k;
				double wide = .35 + hash(i * 3.9) * .55;
				Matrix4d m = place.wall(i % 4, along, place.top).translate(0, 0, .05);
				block(things, new Matrix4d(m).translate(0, -long_, 0), wide, long_, .10);
				block(things, new Matrix4d(m).translate(0, -long_ - .12, 0), wide * .8, .3, .22);
			}
		}
		if (t < SLAM) {
			return;
		}
		for (int i = 0; i < GLOBS; i++) {
			Vec3 to = glob(i);
			double u = (t - SLAM) / flight(i);
			double size = (.35 + hash(i * 5.7) * .45) * there;
			if (u < 1) {
				double away = Math.hypot(to.x, to.z);
				double from = 1.7 / away;
				double y = lerp(.8, to.y, u) + (1.0 + hash(i) * 1.2) * 4 * u * (1 - u);
				block(things, place.frame(lerp(to.x * from, to.x, u), y, lerp(to.z * from, to.z, u)).rotateY(Math.atan2(to.x, to.z)).rotateX(-u * 3), size * .7, size * .7, size * 1.2);
				continue;
			}
			double since = (t - SLAM) - flight(i);
			double spread = 1 - Math.exp(-14 * since) * Math.cos(20 * since) * .6;
			int side = i % 4 == 3 ? i % 8 == 3 ? 3 : 2 : i % 4;
			Matrix4d m = place.wall(side, side < 2 ? (to.z - place.back) / (place.front - place.back) : (to.x - place.left) / (place.rightWall - place.left), to.y).translate(0, 0, .05);
			// It stays stuck and slowly runs down.
			double run = (.5 + hash(i * 2.7) * 1.1) * (1 - Math.exp(-since * .8));
			block(things, new Matrix4d(m).rotateZ(hash(i * 9.9) * 1.5).translate(0, -size * spread * .7, 0), size * 1.7 * spread, size * 1.4 * spread, .12);
			block(things, new Matrix4d(m).translate(size * .3, -Math.min(to.y - .02, size * .5 + run * there), 0), size * .42, Math.min(to.y - .02, run + size * .5) * there, .09);
			block(things, new Matrix4d(m).translate(-size * .35, -Math.min(to.y - .02, size * .4 + run * .6 * there), 0), size * .3, Math.min(to.y - .02, run * .6 + size * .4) * there, .08);
		}
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .2, 1.5) * (1 - ramp(t, SLAM + .3, length + after));
		if (hot()) {
			post.tint(1.16, .96, .84, k * .8);
			post.vignette(Light.rgb(.020, .006, .002), k * .15);
		} else {
			post.tint(.84, 1.10, 1.0, k * .8);
		}
		double size = t < SPLAT ? 0 : size();
		double burn = 1 - ramp(t, length, length + after - .3);
		double flash = ramp(t, SLAM, SLAM + .04) * (1 - ramp(t, SLAM + .06, SLAM + .8));
		// It glows from within, more with everything it swallows.
		if (size > 0) {
			d.lamp(place.at(0, high() + BIG * size * .6, BIG * size * .5 + .9), 3 + 5 * size, stuff.shine.times(.30 * (.6 + .4 * size) * burn * (1 + 1.4 * flash)));
		} else {
			d.lamp(place.at(0, lerp(place.top - 1, .4, Math.pow(ramp(t, DROP, SPLAT), 1.8)), .8), 5, stuff.glow.times(.35 * ramp(t, .2, DROP)));
		}
		for (int i = 0; i < 4 && k > 0; i++) {
			// What runs down the walls glows on them.
			d.lamp(place.at(i % 2 == 0 ? place.left + 1.2 : place.rightWall - 1.2, place.top - 2, i < 2 ? place.back + 2 : place.front - 2), 7, stuff.glow.times((hot() ? .11 : .10) * k));
		}
		for (Blob blob : blobs) {
			double u = t - blob.arrives;
			if (u > 0 && u < .3) {
				d.glow(place.at(blob.to.x, blob.to.y, blob.to.z), .5 + blob.size, stuff.glow.times(.10).fade(1 - u / .3), 0);
			}
		}
		for (int i = 0; i < 14; i++) {
			double life = (t * .2 + hash(i * 1.9)) % 1;
			Vec3 at = place.at(lerp(place.left, place.rightWall, hash(i * 2.7)), .35 + hash(i) * .5, lerp(place.back, place.front, (hash(i * 4.3) + t * .02) % 1));
			d.smoke(at, 1.7, stuff.mist.fade(.40 * k * Math.sin(life * Math.PI)), .45, .3, i * 3.7);
		}
	}
}
