package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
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
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 창백한 고목: pale moss and roots creep in from the walls, and dead trees grow. The light goes out for a moment, and again:
 * every time one of the trees has come nearer, until it stands there and turns out to be none. Years go by in each of those
 * moments. There are more rings in the stump that the floor has become, and more of the walls and the roof have turned to dust:
 * behind them is a forest without end, which has been there all along.
 */
final class PaleTree extends Entrance {
	private static final BlockState MOSS = Blocks.PALE_MOSS_BLOCK.defaultBlockState();
	private static final BlockState WOOD = Blocks.PALE_OAK_WOOD.defaultBlockState();
	private static final BlockState LOG = Blocks.PALE_OAK_LOG.defaultBlockState();
	private static final BlockState ASH = Blocks.DEAD_FIRE_CORAL_BLOCK.defaultBlockState();
	private static final BlockState DUST = Blocks.DEAD_BRAIN_CORAL_BLOCK.defaultBlockState();
	private static final BlockState STONE = Blocks.ANDESITE.defaultBlockState();
	private static final BlockState LEAVES = Blocks.PALE_OAK_LEAVES.defaultBlockState();
	private static final BlockState HANGING = Blocks.PALE_HANGING_MOSS.defaultBlockState();
	private static final BlockState FLOWER = Blocks.OPEN_EYEBLOSSOM.defaultBlockState();
	private static final Light EYES = Light.of(0xFF8A1F, 4.5);
	private static final Light MIST = Light.of(0xAEB4B0, .12);
	private static final Light NIGHT = Light.rgb(.004, .004, .005);

	/** When it is dark, and where it stands from then on: right, ahead, turned, and how it holds itself. */
	private record Stop(double when, double x, double z, double turn, int pose) {
	}

	private static final double DARK = .16;
	private static final double WAKE = 5.1;
	private static final double BURST = 5.95;

	/** How far the rings have grown while it was dark, and how far they creep on until the next time. */
	private static final double[] RINGS = {1.5, 3.4, 5.1, 6.6, 7.4};
	/** Which part of the slabs has gone after each time; the rest waits until it moves. */
	private static final double[] LOST = {.13, .35, .58, .77};
	private static final int STRANDS = 54;

	private Stop[] stops;
	private PaleForest forest;
	/** When the ceiling goes from which the moss hangs. */
	private final double[] strands = new double[STRANDS];

	PaleTree() {
		super(6.8, 2.5);
	}

	/** One stop after the other from a corner at the back to its place, each time from the other side. */
	private Stop[] stops() {
		return new Stop[] {
				new Stop(1.9, place.left + 2.2, place.back + 1.6, .35, 0),
				new Stop(2.8, lerp(0, place.rightWall, .52), place.back * .72, -.30, 1),
				new Stop(3.6, place.left * .26, place.back * .36, .12, 2),
				new Stop(4.3, 0, 0, 0, 3)};
	}

	@Override
	void terrain() {
		stops = stops();
		terrain.turn(cell -> {
			double vein = Math.abs(noise(cell.x() * .32 + 20) + noise(cell.z() * .32 + 60) - 1 + (cell.n() - .5) * .12);
			if (cell.floor()) {
				// No moss out in the room: there it is what hurts, once a heart has been broken.
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				return vein < .075 ? WOOD : edge + cell.other(4) < 2.2 ? MOSS : cell.n() < .6 ? ASH : cell.n() < .85 ? DUST : STONE;
			}
			if (cell.ceiling()) {
				return cell.n() < .6 ? MOSS : WOOD;
			}
			// Trunk beside trunk, overgrown from below and above.
			boolean moss = cell.row() < 1 + cell.n() * 2 || cell.row() > 6 - cell.n() * 1.6;
			return moss || trunk(cell) < .42 ? MOSS : LOG;
		}, cell -> {
			double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
			return (cell.floor() ? Math.max(0, edge) * .17 : cell.ceiling() ? .5 + Math.max(0, edge) * .12 : cell.row() * .12) + cell.other(1) * .45;
		});
		// Cracks run through the bark from the corner where it is going to stand first.
		inlay = new Inlay("pale_tree", terrain, .5, 13, stops[0].x, stops[0].z);
		forest = new PaleForest(place);
		breach = new Breach("pale_tree", PaleForest.LOOK, terrain, place);
		breach.cut(2.9, this::stays, this::goes);
		breach.pieces.forEach(piece -> piece.quiet = piece.when < WAKE);
		breach.flight(PaleTree::fade);
		breach.scenery(forest::build);
		strands();
	}

	/** Each upright row of blocks in the walls is a trunk; the number says which kind. */
	private double trunk(Cell cell) {
		double along = Math.round(cell.z() < place.back || cell.z() > place.front ? cell.x() + 60 : cell.z() + 20 * Math.signum(cell.x()));
		return hash(along * 1.73);
	}

	/** Of the trunks that were the wall stumps are left, high ones and low ones. */
	private boolean stays(Face face) {
		if (!face.wall()) {
			return false;
		}
		double trunk = trunk(face.cell());
		double n = hash(face.u() * 2.3 + face.side() * 9.7);
		return face.v() < (trunk < .42 ? 1 + 1.2 * n : 1.2 + 3.6 * n * n * n * n);
	}

	/** Most of it goes while nobody can see anything, the last of it when the tree turns out to be none. */
	private double goes(Breach.Piece piece) {
		double lot = piece.other(2);
		for (int i = 0; i < LOST.length; i++) {
			if (lot < LOST[i]) {
				return stops[i].when - .045 + piece.n * .05;
			}
		}
		return BURST + .03 + Math.hypot(piece.middle.x, piece.middle.z) / 26 + piece.n * .35;
	}

	/**
	 * What went in the dark is gone when the light is back, or is just turning to dust. The last slabs are let go like leaves:
	 * they swing down through the mist and fall apart on the way.
	 */
	private static void fade(Breach.Piece piece, double u, Breach.Pose pose) {
		if (piece.quiet) {
			if (piece.other(3) < .45) {
				pose.gone = 1;
				return;
			}
			double v = Math.max(0, u - .1);
			pose.go(piece.out, -(.10 + .55 * v));
			pose.y -= .30 * v * v;
			pose.x += Math.sin(v * 1.6 + piece.n * 9) * .12 * v;
			pose.turnX = (piece.other(6) - .5) * .5 * v;
			pose.turnZ = (piece.other(8) - .5) * .5 * v;
			pose.gone = .22 + .78 * ramp(u, .1, 1.3 + .8 * piece.other(4));
			return;
		}
		double v = Math.max(0, u - .08);
		double far = 1 - Math.exp(-v * 1.1);
		double swing = Math.sin(v * 2.1 + piece.n * 9) - Math.sin(piece.n * 9);
		pose.go(piece.out, -(.2 * ease(ramp(u, 0, .12)) + (3 + 4 * piece.other(4)) * far));
		pose.x += piece.middle.x * .30 * far + swing * .55;
		pose.z += piece.middle.z * .30 * far + (piece.other(5) - .5) * swing;
		pose.y += (piece.ceiling() ? 2.6 : 1.4) * far - .75 * v * v * .5 + Math.abs(swing) * .25;
		pose.turnX = (piece.other(6) - .5) * 1.7 * far + swing * .22;
		pose.turnY = (piece.other(7) - .5) * 1.4 * far;
		pose.turnZ = (piece.other(8) - .5) * 1.7 * far - swing * .26;
		pose.gone = ramp(v, .35 + .5 * piece.other(9), 2.1 + .8 * piece.other(9));
	}

	/** Without a crash: it has rotted away, and no one has heard it. */
	@Override
	void broke(Scene s, Breach.Piece piece) {
		Vec3 at = place.at(piece.middle.x, piece.middle.y, piece.middle.z);
		if (piece.n < (piece.quiet ? .35 : .8)) {
			s.sound(at, piece.other(1) < .5 ? Clip.LEAF_LITTER : Clip.STEM, rnd(.35, .5), rnd(.45, .6));
		}
		double wait = piece.quiet ? .14 : 0;
		s.later(wait, () -> {
			for (Face face : piece.faces) {
				Vec3 spot = place.at(face.cell().x() + face.out().x * .7, face.cell().y() + face.out().y * .7, face.cell().z() + face.out().z * .7);
				if (face.cell().other(12) < .35) {
					crumbs(piece.n < .5 ? LEAVES : MOSS, spot, 2, .5, .5, new Vec3(0, -.3, 0));
				}
				if (face.cell().other(13) < .16) {
					s.burst(spot, 1, Burst.of(MIST).kind(Burst.Kind.SMOKE).speed(.5).life(1.9).size(.8).drag(1.5).gravity(-.1).dark(.75));
				}
			}
		});
	}

	/** When the ceiling goes that holds this moss. */
	private void strands() {
		for (int i = 0; i < STRANDS; i++) {
			Vec3 at = strand(i);
			strands[i] = Double.POSITIVE_INFINITY;
			for (Breach.Piece piece : breach.pieces) {
				if (piece.ceiling() && piece.faces.stream().anyMatch(face -> Math.abs(face.u() - at.x) < .6 && Math.abs(face.v() - at.z) < .6)) {
					strands[i] = piece.when;
				}
			}
		}
	}

	private Vec3 strand(int i) {
		return new Vec3(place.left + .5 + Math.floor(hash(i * 3.9) * (place.rightWall - place.left)), place.top, place.back + .5 + Math.floor(hash(i * 6.1) * (place.front - place.back)));
	}

	/**
	 * For the lines: how far the rings have grown, how fresh the last ones are, the beat of the heart, how far everything has
	 * woken, whether the eyes in the wood stand open, and the blow at the end running outwards.
	 */
	@Override
	void cues(double[] cues, double t) {
		int now = -1;
		for (int i = 0; i < stops.length; i++) {
			if (t >= stops[i].when - .05) {
				now = i;
			}
		}
		if (now < 0) {
			return;
		}
		double since = t - stops[now].when;
		double until = now + 1 < stops.length ? stops[now + 1].when : WAKE;
		double roots = ease(ramp(t, WAKE, BURST + .1));
		cues[0] = lerp(RINGS[now], RINGS[now + 1] - .9, ramp(t, stops[now].when, until)) + roots * 9;
		cues[1] = Math.max(Math.exp(-since * 1.5), roots * (1 - ramp(t, BURST, length)));
		// Twice, and then nothing for a long time; faster while it wakes.
		double pace = t < WAKE ? 1.5 : t < length ? .85 : 2.6;
		double beat = (t - (t < WAKE ? 0 : t < length ? WAKE : length)) % pace;
		cues[2] = Math.exp(-beat * 7) + .7 * Math.exp(-Math.max(0, beat - .28) * 6) * (beat > .28 ? 1 : 0);
		cues[3] = t < WAKE ? .12 * now / 3 : jerks(ramp(t, WAKE, BURST));
		cues[4] = Math.max(now > 0 && t < WAKE ? 1 - ramp(since, .45, .6) : 0, ramp(t, BURST - .1, BURST) * (1 - ramp(t, length + .4, length + .7)));
		cues[5] = Math.max(0, t - BURST) * 15;
	}

	@Override
	void far(Stage stage, double t, double there) {
		forest.draw(stage, t, there);
	}

	@Override
	void play(Scene s, double dt) {
		int now = -1;
		for (int i = 0; i < stops.length; i++) {
			if (t >= stops[i].when) {
				now = i;
			}
			if (at(stops[i].when - .10)) {
				blink(s, i);
			}
		}
		if (at(.05)) {
			s.sound(place.at(0, 2, -5), Clip.OMEN, .35, .6);
			for (double w = .1; w < 2.6; w += .24) {
				s.cue(w, () -> s.sound(place.at(rnd(-9, 9), rnd(0, 7), rnd(-9, 9)), Maths.rnd(0, 1) < .5 ? Clip.STEM : Clip.LEAF_LITTER, rnd(.3, .5), rnd(.5, .7)));
			}
			s.cue(.7, () -> s.sound(place.at(place.left, 4, 3), Clip.CREAK, .6, .55));
		}
		for (int i = Maths.count(5, dt); i > 0; i--) {
			crumbs(LEAVES, place.at(rnd(place.left, place.rightWall), rnd(3, 7), rnd(place.back, place.front)), 1, .1, .3, new Vec3(0, -.4, 0));
		}
		if (now < 0) {
			stand(s, place.left + 2, 0, place.back + 1.5, 0);
			gone(s);
			return;
		}
		Stop stop = stops[now];
		stand(s, stop.x, 0, stop.z, stop.turn);
		tree(s, stop, t - stop.when);
		if (at(WAKE)) {
			Vec3 at = place.at(0, 2, 0);
			s.sound(at, Clip.CREAKING, .9, .6);
			s.sound(at, Clip.CREAK, .7, .5);
			s.cue(.35, () -> s.sound(at, Clip.BRANCH, .7, .5));
			s.cue(.6, () -> s.sound(at, Clip.CREAKING_TWITCH, .8, .6));
		}
		if (at(BURST)) {
			burst(s);
		}
	}

	private void blink(Scene s, int i) {
		forest.moved();
		Vec3 at = place.at(stops[i].x, 2, stops[i].z);
		s.sound(at, Clip.CREAKING_FREEZE, .8, rnd(.6, .75));
		s.cue(.07, () -> s.sound(at, Clip.WOOD_BREAK, .5, .5));
		s.cue(.16, () -> s.sound(at, Clip.CREAKING_TWITCH, .45 + i * .12, rnd(.65, .8)));
		s.later(.12, () -> {
			crumbs(WOOD, at, 14, .5, 1.6, new Vec3(0, -.5, 0));
			s.burst(place.at(stops[i].x, .3, stops[i].z), 8, Burst.of(MIST).kind(Burst.Kind.SMOKE).speed(1.2).life(1.4).size(.7).drag(2).gravity(0).dark(.75));
		});
	}

	/** Stock still each time, but for a twitch, and always bent in another way. In the end it straightens up jerkily. */
	private void tree(Scene s, Stop stop, double since) {
		double twitch = Math.max(0, 1 - since / .22) * .10 + (noise(t * 23) > .93 ? .03 : 0);
		double wake = t < WAKE ? 0 : jerks(ramp(t, WAKE, BURST - .1));
		double spread = ramp(t, BURST - .1, BURST + .03) * (1 - way(BURST + .3, length));
		move(s, 0, 0, state -> {
			if (state instanceof CreakingRenderState creaking) {
				creaking.eyesGlowing = true;
				creaking.canMove = false;
			}
		}, limbs -> {
			double k = 1 - wake;
			switch (stop.pose) {
				case 0 -> {
					limbs.turn("upper_body", 0, 0, .16);
					limbs.to("right_arm", -.3, 0, 2.5, 1).to("left_arm", 0, 0, -1.7, 1);
					limbs.turn("head", .1, .3, .55);
				}
				case 1 -> {
					limbs.turn("upper_body", .10, .2, -.22);
					limbs.to("right_arm", -.2, 0, 1.35, 1).to("left_arm", -.4, 0, -2.6, 1);
					limbs.turn("head", -.1, -.2, -.6);
				}
				case 2 -> {
					limbs.turn("upper_body", .30, -.1, .10);
					limbs.to("right_arm", -1.5, .3, .3, 1).to("left_arm", .5, 0, -.4, 1);
					limbs.turn("head", -.25, .1, .75);
				}
				default -> {
					// Bent over whoever stands in the doorway, both arms hanging.
					limbs.turn("upper_body", .62 * k - .22 * spread, 0, -.10 * k);
					limbs.to("right_arm", -.85, .2, .25, k).to("left_arm", -.55, -.2, -.25, k);
					limbs.to("right_arm", -2.1, 0, 1.0, spread).to("left_arm", -2.1, 0, -1.0, spread);
					limbs.turn("head", -.45 * k - .30 * spread, 0, .62 * k);
				}
			}
			limbs.turn("upper_body", twitch * Math.sin(t * 71), 0, twitch * Math.cos(t * 83));
		});
	}

	/** In a few hard jerks instead of evenly. */
	private static double jerks(double u) {
		double n = 5;
		double i = Math.floor(u * n);
		return clamp((i + ease((u * n - i) * 2.6)) / n);
	}

	private void burst(Scene s) {
		Vec3 at = place.at(0, .06, 0);
		s.sound(at, Clip.WOOD_BREAK, .9, .5);
		s.sound(at, Clip.BRANCH, .9, .5);
		s.sound(at, Clip.SMASH, .55, .6);
		s.sound(place.at(0, 3, 0), Clip.CREAKING, .9, .5);
		s.cue(.12, () -> s.sound(at, Clip.LEAVES, .9, .5));
		s.shake(.8);
		s.wave(at, 11, EYES.times(.15)).life(.9).bend(.045).crack(3.6);
		crumbs(LEAVES, place.at(0, 2.6, 0), 70, .7, 4.5, new Vec3(0, 1.5, 0));
		crumbs(WOOD, place.at(0, 1.5, 0), 30, .6, 4, new Vec3(0, 2, 0));
		for (int i = 0; i < 48; i++) {
			double h = i / 48.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .10, Math.sin(h));
			s.burst(at.add(way.x * .7, .2, way.z * .7), 2, Burst.of(MIST).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 10)).life(1.5).size(.75).drag(2).gravity(0).dark(.75));
		}
		s.burst(place.at(0, 3, .4), 40, Burst.of(EYES).speed(5).life(.9).size(.04).gravity(3));
	}

	/** How dark it is just now. */
	private double night() {
		double k = 0;
		for (Stop stop : stops) {
			k = Math.max(k, ramp(t, stop.when - DARK, stop.when - .05) * (1 - ramp(t, stop.when + .06, stop.when + DARK + .06)));
		}
		return k;
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .2, 1.6) * (1 - ramp(t, BURST + .3, length + after));
		double flicker = noise(t * 13) > .72 && t > 1.2 && t < stops[3].when ? .25 : 0;
		post.grey(k * .30);
		post.tint(1.30, 1.33, 1.42, k * .8 * (1 - flicker * 3));
		post.tint(.62, .64, .70, k * flicker * 3);
		post.vignette(NIGHT, k * .26);
		post.flash(NIGHT, night() * .97);
		for (int i = 0; i < 22; i++) {
			double life = (t * .16 + hash(i * 1.3)) % 1;
			Vec3 at = place.at(lerp(place.left, place.rightWall, hash(i * 2.9)), .4 + hash(i) * .6, lerp(place.back, place.front, (hash(i * 3.7) + t * .02) % 1));
			d.smoke(at, 1.9, MIST.fade(.6 * k * Math.sin(life * Math.PI)), .45, .3, i * 4.1);
		}
		double seen = t < stops[0].when ? 0 : 1 - ramp(t, length, length + 1.6);
		shine(s, d, MIST, 2.4 * seen, 0);
		eyes(s, d);
	}

	/** Its eyes burn on in the dark. */
	private void eyes(Scene s, Draw d) {
		Body body = s.body(boss());
		if (t < stops[0].when - .02 || body == null) {
			return;
		}
		double k = (1 - ramp(t, length - .2, length + .7)) * (.75 + .25 * noise(t * 9)) * (1 + 1.2 * ramp(t, BURST - .05, BURST) * (1 - ramp(t, BURST, BURST + .5)));
		double big = body.height() / 2.7;
		Vec3 at = body.feet().add(0, 2.25 * big, 0).add(body.ahead().scale(.42 * big));
		d.glow(at, .55 * big, EYES.times(.08).fade(k), 0);
		d.lamp(at, 5, EYES.times(.22 * k));
	}

	@Override
	void build(Things things, double t, double there) {
		double wide = place.rightWall - place.left;
		double deep = place.front - place.back;
		// Dead trees along the walls, one in every corner and some between them.
		for (int i = 0; i < 10; i++) {
			double k = ease(ramp(t, .25 + hash(i * 1.1) * .7, 1.7 + hash(i * 1.1) * .9)) * there;
			if (k <= 0) {
				continue;
			}
			double x = i < 4 ? i % 2 == 0 ? place.left + .8 : place.rightWall - .8 : i < 8 ? i % 2 == 0 ? place.left + .55 : place.rightWall - .55 : i == 8 ? -4.6 : 4.9;
			double z = i < 4 ? i < 2 ? place.back + .8 : place.front - .8 : i < 8 ? place.back + deep * (.30 + .22 * (i - 4) * .9 + hash(i) * .06) : place.back + .55;
			trunk(things, place.frame(x, 0, z), k, i);
		}
		// Moss hanging from the ceiling.
		for (int i = 0; i < STRANDS; i++) {
			double k = ease(ramp(t, .9 + hash(i * 2.7) * 1.3, 2.0 + hash(i * 2.7) * 1.6)) * (1 - ramp(t, strands[i], strands[i] + .12)) * there;
			double x = strand(i).x;
			double z = strand(i).z;
			int long_ = 1 + (int) (hash(i * 8.3) * 2.6);
			for (int y = 0; y < long_ && k > 0; y++) {
				things.block(HANGING.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.TIP, y == long_ - 1),
						place.frame(x, place.top - (y + 1) * k, z).rotateZ(Math.sin(t * .8 + i) * .02), 1, k, 1);
			}
		}
		for (int i = 0; i < 26; i++) {
			double k = ease(ramp(t, 1.4 + hash(i * 4.9) * 1.6, 2.0 + hash(i * 4.9) * 1.8)) * there;
			if (k > 0) {
				double u = hash(i * 5.3);
				double off = .4 + hash(i * 7.1) * 1.0;
				things.block(FLOWER, place.frame(i % 2 == 0 ? hash(i) < .5 ? place.left + off : place.rightWall - off : place.left + u * wide, 0,
						i % 2 == 0 ? place.back + u * deep : hash(i) < .5 ? place.back + off : place.front - off), .9 * k, .9 * k, .9 * k);
			}
		}
	}

	/** Grows out of the ground, crooked, with a few bare branches and a last bit of leaves. */
	private void trunk(Things things, Matrix4d m, double k, int seed) {
		double high = 4.5 + hash(seed * 9.1) * 2;
		Matrix4d at = new Matrix4d(m).rotateY(hash(seed * 2.2) * 6);
		int parts = 5;
		double part = high / parts;
		for (int i = 0; i < parts; i++) {
			double grown = clamp(k * parts - i);
			if (grown <= 0) {
				return;
			}
			double thick = lerp(.85, .42, i / (parts - 1.0)) * (.4 + .6 * k);
			things.block(LOG, at, thick, part * grown + .03, thick);
			at.translate(0, part * grown, 0).rotateX((hash(seed * 3.3 + i) - .5) * .22).rotateZ((hash(seed * 4.7 + i) - .5) * .22);
			if (i > 1 && grown >= 1) {
				double out = ease(ramp(k, i / (double) parts, 1));
				Matrix4d branch = new Matrix4d(at).rotateY(hash(seed + i * 5.9) * 6.28).rotateZ(.95 + hash(seed + i) * .4);
				things.block(WOOD, branch, .20, (1.0 + hash(seed * 1.9 + i)) * out, .20);
			}
		}
		double leaves = ramp(k, .8, 1);
		if (leaves > 0) {
			things.block(LEAVES, at.translate(0, -.5 * leaves, 0), 1.9 * leaves, 1.1 * leaves, 1.9 * leaves);
		}
	}
}
