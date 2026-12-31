package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 모래 무덤 왕: sand pours out of the ceiling and the room turns into a tomb. A coffin rises out of the floor at the far wall,
 * its lid falls, and the king uncrosses his arms and strides out of it.
 */
final class SandKing extends Entrance {
	private static final BlockState SAND = Blocks.SAND.defaultBlockState();
	private static final BlockState STONE = Blocks.SANDSTONE.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
	private static final BlockState CUT = Blocks.CUT_SANDSTONE.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
	private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
	private static final BlockState BLACK = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final Light DUST = Light.of(0xE2C68C, .15);
	private static final Light HAZE = Light.of(0xC9A566, .13);
	private static final Light EYES = Light.of(0xFFC24A, 4);

	private static final double RISE = .7;
	private static final double RISEN = 2.4;
	private static final double LID = 2.75;
	private static final double DOWN = 3.25;
	private static final double WALK = 3.75;
	private static final double HALT = 6.15;
	private static final double SLAM = 6.75;
	/** How high the coffin is, and how far its middle is from the wall. */
	private static final double HIGH = 3.5;
	private static final double DEEP = .75;

	private int steps;

	SandKing() {
		super(7.3, 2.5);
	}

	private double coffin() {
		return place.back + DEEP;
	}

	@Override
	void terrain() {
		terrain.turn(cell -> {
			double patch = noise(cell.x() * .45 + 40) * .5 + noise(cell.z() * .45 + 90) * .5 + (cell.n() - .5) * .35;
			if (cell.floor()) {
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				// Sand only at the edge: out in the room it is what the king's storms leave behind, and that hurts.
				return Math.abs(cell.x()) < 1.6 && edge > 1 ? cell.n() < .82 ? CUT : SMOOTH : edge < 1.4 ? SAND : patch > .5 ? STONE : SMOOTH;
			}
			if (cell.ceiling()) {
				return cell.n() < .75 ? STONE : CUT;
			}
			return switch (cell.row()) {
				case 0 -> SMOOTH;
				case 3 -> (int) Math.floor(cell.x() + cell.z() + 100) % 2 == 0 ? CARVED : CUT;
				default -> cell.n() < .7 ? STONE : CUT;
			};
		}, cell -> cell.from(0, coffin()) / 9 + cell.other(1) * .35 + (cell.wall() ? .3 + cell.row() * .12 : cell.ceiling() ? 1.0 : 0));
	}

	@Override
	void play(Scene s, double dt) {
		coffinSounds(s);
		pour(s, dt);
		if (t < LID + .15) {
			// Inside, with its arms crossed, and behind the lid.
			double y = -HIGH * (1 - way(RISE, RISEN));
			stand(s, 0, y + .12, coffin() + .1, 0);
			if (t < RISE) {
				gone(s);
			}
			king(s, 0, 0);
		} else if (t < length) {
			double far = -coffin() - .1;
			double k = glide(WALK, HALT);
			double walked = far * k;
			stand(s, 0, .12 * (1 - ramp(walked, .3, 1.1)), -far + walked, 0);
			king(s, walked, Math.min(ramp(t, WALK, WALK + .4), 1 - ramp(t, HALT - .3, HALT)) * .62);
			int step = (int) Math.floor(walked / (STEP * 1.4) + .5);
			if (step != steps && t < HALT) {
				steps = step;
				Vec3 foot = place.at(step % 2 == 0 ? .25 : -.25, .05, -far + walked + .3);
				s.burst(foot, 9, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(1.6).up(.5).life(.9).size(.34).drag(3).gravity(0).dark(.8));
				crumbs(SAND, foot, 7, .2, 1.4, new Vec3(0, 1.2, 0));
				s.sound(foot, Clip.SAND, .55, rnd(.55, .7));
				s.sound(foot, Clip.GOLEM_STEP, .30, rnd(.6, .7));
				s.shake(.12);
			}
		}
		if (at(DOWN)) {
			lidBreaks(s);
		}
		if (at(HALT + .05)) {
			s.sound(place.at(0, 2, 0), Clip.HOGLIN, .55, .55);
			s.sound(place.at(0, 2, 0), Clip.BREATH, .6, .5);
		}
		if (at(SLAM)) {
			slam(s);
		}
	}

	/** Arms crossed on the chest at first, then hanging while it walks, thrown up and brought down in the end. */
	private void king(Scene s, double walked, double stride) {
		double crossed = 1 - way(DOWN + .05, WALK + .1);
		double up = way(HALT + .05, HALT + .4) * (1 - ramp(t, SLAM - .1, SLAM + .02));
		double down = ramp(t, SLAM - .06, SLAM + .02) * (1 - way(SLAM + .18, length));
		double head = 1 - way(DOWN + .15, WALK);
		double free = 1 - way(SLAM + .2, length);
		double swing = Math.sin(walked / (STEP * 1.4) * Math.PI);
		move(s, walked, stride, limbs -> {
			// Hanging arms instead of a zombie's outstretched ones, until the fight begins.
			limbs.to("right_arm", .12 + swing * stride * .9, 0, .10, free);
			limbs.to("left_arm", .12 - swing * stride * .9, 0, -.10, free);
			limbs.to("right_arm", -.92, -.72, 0, crossed);
			limbs.to("left_arm", -1.05, .72, 0, crossed);
			limbs.to("right_arm", -2.9, 0, -.28, up);
			limbs.to("left_arm", -2.9, 0, .28, up);
			limbs.to("right_arm", -.75, .15, 0, down);
			limbs.to("left_arm", -.75, -.15, 0, down);
			limbs.turn("head", .42 * head - .30 * up + .38 * down, 0, 0);
			limbs.turn("body", .14 * down, swing * stride * .10, 0);
		});
	}

	private void coffinSounds(Scene s) {
		Vec3 at = place.at(0, 1, coffin());
		if (at(.05)) {
			s.sound(at, Clip.LONG_DIG, .8, .6);
			s.sound(place.at(0, 6, -3), Clip.GRAVEL, .5, .5);
			for (double w = .2; w < 2.2; w += .28) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 6), rnd(-8, 8)), Clip.SAND, rnd(.25, .5), rnd(.5, .75)));
			}
		}
		if (at(RISE)) {
			s.sound(at, Clip.EMERGE, .55, .8);
			for (double w = 0; w < RISEN - RISE; w += .3) {
				s.cue(w, () -> s.sound(at, Clip.ROCK_PLACE, .5, rnd(.5, .6)));
			}
		}
		if (at(RISEN)) {
			s.sound(at, Clip.HEAVY_CORE, .8, .5);
			s.shake(.35);
		}
		if (at(LID - .25)) {
			s.sound(at, Clip.DRIPSTONE, .6, .5);
			s.sound(at, Clip.CRACK, .7, .6);
		}
	}

	/** Sand out of the joints of the ceiling, and what the coffin pushes up. */
	private void pour(Scene s, double dt) {
		double k = ramp(t, .1, .6) * (1 - ramp(t, 3.0, 4.6));
		for (int i = Maths.count(60 * k, dt); i > 0; i--) {
			int n = (int) rnd(0, 11);
			Vec3 from = place.at(lerp(place.left + 1, place.rightWall - 1, hash(n * 3.1)), place.top - .1, lerp(place.back + 1, place.front - 1, hash(n * 5.7 + 2)));
			crumbs(SAND, from, 1, .16, .2, new Vec3(0, -3, 0));
			if (Maths.chance(16, 1 / 30.0)) {
				s.burst(from.add(0, -.4, 0), 1, Burst.of(HAZE).kind(Burst.Kind.SMOKE).speed(.2).up(-3.2).life(1.3).size(.34).drag(.6).gravity(2).dark(.35));
			}
		}
		if (during(RISE, RISEN)) {
			for (int i = Maths.count(38, dt); i > 0; i--) {
				Vec3 rim = place.at(rnd(-1.4, 1.4), .1, coffin() + rnd(.3, 1.1));
				s.burst(rim, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(.8).up(1.1).life(1.1).size(.42).drag(2).gravity(0).dark(.8));
				crumbs(SAND, rim, 2, .3, 1.2, new Vec3(0, 2.2, 0));
			}
			if (Maths.chance(9, dt)) {
				s.shake(.14);
			}
		}
	}

	private void lidBreaks(Scene s) {
		Vec3 at = place.at(0, .1, coffin() + 2.4);
		s.sound(at, Clip.SMASH, .7, .7);
		s.sound(at, Clip.ROCK, .9, .5);
		s.cue(.12, () -> s.sound(at, Clip.POT, .6, .5));
		s.shake(.5);
		s.wave(at, 4.5, EYES.times(.10)).life(.7).bend(.03);
		for (double z = -1.3; z <= 1.4; z += .45) {
			Vec3 p = place.at(0, .15, coffin() + 2.4 + z);
			crumbs(CARVED, p, 14, .7, 2.4, new Vec3(0, 2, 0));
			s.burst(p, 9, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(3.2).up(.5).from(.4).life(1.5).size(.6).drag(3).gravity(0).dark(.8));
		}
	}

	private void slam(Scene s) {
		Vec3 at = place.at(0, .06, .5);
		s.sound(at, Clip.SMASH, 1, .55);
		s.sound(at, Clip.EXPLOSION, .35, .6);
		s.cue(.1, () -> s.sound(at, Clip.SAND, .9, .5));
		s.cue(.35, () -> s.sound(at, Clip.GRAVEL, .5, .6));
		s.shake(.9);
		s.wave(at, 11, EYES.times(.16)).life(.9).bend(.05).crack(3.2);
		for (int i = 0; i < 64; i++) {
			double h = i / 64.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .10, Math.sin(h));
			s.burst(at.add(way.x * .8, .2, way.z * .8), 2, Burst.of(DUST, HAZE).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(7, 12)).life(1.5).size(.7).drag(1.8).gravity(0).dark(.8));
		}
		crumbs(SAND, at, 60, .8, 5, new Vec3(0, 3, 0));
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .2, 1.4) * (1 - ramp(t, SLAM + .3, length + after));
		post.tint(1.10, 1.0, .82, k * .7);
		// A light shines out through the joints of the lid before it falls.
		double glow = ramp(t, RISEN, LID) * (1 - ramp(t, DOWN, DOWN + 1));
		if (glow > 0) {
			Vec3 at = place.at(0, 1.7, coffin() + .9);
			d.lamp(at, 6, EYES.times(.5 * glow));
			for (int i = -1; i <= 1; i += 2) {
				d.streak(place.at(i * .82, 1.7, coffin() + .82), Maths.UP, 1.7, .05, EYES.fade(glow * (1 - ramp(t, LID, LID + .2))));
			}
			d.glow(at, 2.6, EYES.times(.12).fade(glow), 0);
		}
		shine(s, d, EYES, .055 * ramp(t, DOWN, WALK) * (1 - ramp(t, length, length + 1.5)), 0);
		eyes(s, d);
		// Haze that creeps along the floor.
		for (int i = 0; i < 16; i++) {
			double life = (t * .22 + hash(i * 1.9)) % 1;
			Vec3 at = place.at(lerp(place.left, place.rightWall, (hash(i * 2.3) + t * .035) % 1), .35 + hash(i) * .5, lerp(place.back, place.front, hash(i * 4.1)));
			d.smoke(at, 1.7, HAZE.fade(.5 * k * Math.sin(life * Math.PI)), .45, .4, i * 3.3);
		}
	}

	private void eyes(Scene s, Draw d) {
		double k = ramp(t, DOWN + .1, DOWN + .5) * (1 - ramp(t, length - .2, length + .6));
		var body = s.body(boss());
		if (k <= 0 || body == null) {
			return;
		}
		double big = body.height() / 1.95;
		double nod = t < WALK ? 1 - way(DOWN + .15, WALK) : 0;
		for (int i = -1; i <= 1; i += 2) {
			Vec3 eye = body.feet().add(place.way(i * .125 * big, (1.755 - nod * .09) * big, .27 * big));
			d.glow(eye, .06 + .03 * ease(k), EYES.fade(k), 1);
			d.glow(eye, .22, EYES.times(.18).fade(k), 0);
		}
	}

	@Override
	void build(Things things, double t, double there) {
		double up = ease(ramp(t, RISE, RISEN)) * there;
		if (up > 0) {
			coffin(things, t, -(HIGH + .3) * (1 - up));
		}
		// Heaps of sand along the walls, and a pillar in every corner.
		double wide = place.rightWall - place.left;
		double deep = place.front - place.back;
		for (int i = 0; i < 44; i++) {
			double k = ease(ramp(t, .5 + hash(i) * 1.4, 1.4 + hash(i) * 1.6)) * there;
			double u = hash(i * 1.37 + 5);
			double off = .1 + hash(i * 2.9) * .5;
			double high = (.10 + hash(i * 7.7) * .42) * k * (1.1 - off);
			if (high < .01) {
				continue;
			}
			double x = i % 4 == 0 ? place.left + off : i % 4 == 1 ? place.rightWall - off : place.left + u * wide;
			double z = i % 4 == 2 ? place.back + off : i % 4 == 3 ? place.front - off : place.back + u * deep;
			if (i % 4 > 1 && Math.abs(x) < 2.6) {
				continue;
			}
			things.block(SAND, place.frame(x, 0, z).rotateY(hash(i * 3.3) * 1.5), .8 + hash(i * 4.4) * .7, high, .8 + hash(i * 5.5) * .7);
		}
		for (int i = 0; i < 4; i++) {
			double k = ease(ramp(t, 1.0 + i * .22, 2.3 + i * .22)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = place.frame(i % 2 == 0 ? place.left + .75 : place.rightWall - .75, -5.6 * (1 - k), i < 2 ? place.back + .75 : place.front - .75);
			things.block(SMOOTH, m, 1.3, .5, 1.3);
			for (int y = 0; y < 4; y++) {
				things.block(y == 2 ? CARVED : CUT, new Matrix4d(m).translate(0, .5 + y, 0), .92 - y * .04, 1, .92 - y * .04);
			}
			things.block(GOLD, new Matrix4d(m).translate(0, 4.5, 0), .95, .22, .95);
			things.block(SMOOTH, new Matrix4d(m).translate(0, 4.72, 0), .7, .5, .7);
		}
	}

	private void coffin(Things things, double t, double y) {
		Matrix4d m = place.frame(0, y, coffin());
		for (int i = 0; i < 3; i++) {
			double high = (HIGH - .35) / 3;
			for (int side = -1; side <= 1; side += 2) {
				things.block(i == 1 ? CARVED : CUT, new Matrix4d(m).translate(side * 1.05, i * high, 0), .42, high, 1.45);
			}
			things.block(BLACK, new Matrix4d(m).translate(0, i * high, -.60), 1.7, high, .2);
		}
		things.block(SMOOTH, new Matrix4d(m).translate(0, HIGH - .35, 0), 2.7, .35, 1.6);
		things.block(GOLD, new Matrix4d(m).translate(0, HIGH - .05, 0), 1.5, .16, 1.62);
		things.block(SMOOTH, m, 2.9, .12, 1.7);
		if (t < DOWN) {
			// The lid hangs on its lower edge and falls faster and faster.
			double u = clamp((t - LID) / (DOWN - LID));
			Matrix4d lid = new Matrix4d(m).translate(0, .12, .73).rotateX(Math.pow(u, 2.2) * Math.PI / 2);
			for (int i = 0; i < 3; i++) {
				things.block(i == 1 ? CARVED : CUT, new Matrix4d(lid).translate(0, i * .98, .12), 1.66, .98, .24);
			}
			things.block(GOLD, new Matrix4d(lid).translate(0, 1.96, .13), 1.70, .12, .28);
			things.block(GOLD, new Matrix4d(lid).translate(0, .92, .13), 1.70, .12, .28);
		}
	}
}
