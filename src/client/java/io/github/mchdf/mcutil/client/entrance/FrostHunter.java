package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Limbs;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 서리 사냥꾼: frost creeps over the floor and a blizzard takes the sight away. When it thins out a block of ice stands there
 * with somebody in it, the bow half drawn. It cracks in three jerks and bursts; the hunter shakes the frost off, walks out of
 * the mist and looses one arrow over everybody's heads.
 */
final class FrostHunter extends Entrance {
	private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
	private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_DIORITE.defaultBlockState();
	private static final BlockState WHITE = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
	private static final BlockState ICE = Blocks.ICE.defaultBlockState();
	private static final BlockState PACKED = Blocks.PACKED_ICE.defaultBlockState();
	private static final BlockState BLUE = Blocks.BLUE_ICE.defaultBlockState();
	private static final Light FROST = Light.of(0x9FDCFF, 2.2);
	private static final Light EYES = Light.of(0x7FDCFF, 5);
	private static final Light FLAKE = Light.of(0xEAF6FF, 1.6);
	private static final Light MIST = Light.of(0xBFDDF0, .13);
	private static final Light BLIND = Light.rgb(.36, .48, .60);

	private static final double STORM = .85;
	private static final double WHITEOUT = 2.2;
	private static final double THIN = 2.95;
	private static final double WAKE = 3.0;
	private static final double[] JERKS = {3.42, 3.80, 4.08};
	private static final double BURST = 4.32;
	private static final double WALK = 4.85;
	private static final double HALT = 6.25;
	private static final double DRAW = 6.02;
	private static final double LOOSE = 6.72;
	private static final double FLIGHT = .13;
	/** The block of ice: half as wide, as high and half as deep as it is. */
	private static final double WIDE = 1.15;
	private static final double HIGH = 3.4;
	private static final double DEEP = .95;
	private static final double PACE = STEP * 1.35;

	private int steps;

	FrostHunter() {
		super(7.3, 2.6);
	}

	/** Where it stands frozen. */
	private double frozen() {
		return place.back * .46;
	}

	/** Where the arrow hits the wall, above the door the party came in through. */
	private double mark() {
		return place.top - 1.9;
	}

	/** When the frost has crept to a place: in tongues, from the back. */
	private double creeps(double x, double z) {
		return .10 + (z - place.back) / 9.5 + (noise(x * .55 + 12) - .3) * .55;
	}

	@Override
	void terrain() {
		// The cold that was shut in with it runs out over the floor and freezes into a crystal.
		inlay = new Inlay("frost_hunter", terrain, BURST, 10, 0, frozen());
		terrain.turn(cell -> {
			double drift = noise(cell.x() * .42 + 15) * .5 + noise(cell.z() * .42 + 55) * .5 + (cell.n() - .5) * .22;
			if (cell.floor()) {
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				return edge < 1.4 || drift > .46 ? SNOW : cell.n() < .22 ? CALCITE : SMOOTH;
			}
			if (cell.ceiling()) {
				return drift > .47 ? SNOW : cell.n() < .3 ? CALCITE : WHITE;
			}
			// Snow blown against the foot of the walls and bare stone above it, as far as no ice hangs before it.
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z() + 40;
			double blown = noise(along * .5 + 7) * 2.4;
			return cell.row() < blown ? SNOW : drift > .50 || cell.n() < .3 ? WHITE : cell.n() < .8 ? CALCITE : SMOOTH;
		}, cell -> creeps(cell.x(), cell.z()) + cell.other(1) * .25 + (cell.wall() ? cell.row() * .07 : cell.ceiling() ? .45 : 0));
	}

	@Override
	void cues(double[] cues, double t) {
		// The shot runs along the arrow in the floor as fast as the one in the air above it, and passes the hunter together with it.
		cues[0] = 1 + (t - LOOSE) * (place.front - 1) / FLIGHT;
		cues[1] = ramp(t, LOOSE - .16, LOOSE - .1) * (1 - ramp(t, LOOSE + .5, LOOSE + 2.2));
		// Then all the lines flare up around its feet, and the wall cracks where it has hit.
		cues[2] = Math.max(0, t - LOOSE) * 14;
		cues[3] = ramp(t, LOOSE, LOOSE + .05) * (1 - ramp(t, LOOSE + .3, LOOSE + 1.8));
		cues[4] = mark();
		cues[5] = out3(ramp(t, LOOSE + FLIGHT, LOOSE + FLIGHT + .3));
	}

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		double from = frozen();
		double k = glide(WALK, HALT);
		double walked = -from * k;
		stand(s, 0, 0, from + walked, 0);
		hunter(s, walked, Math.min(ramp(t, WALK, WALK + .3), 1 - ramp(t, HALT - .3, HALT)) * .55);
		if (t < WHITEOUT - .25) {
			gone(s);
		}
		int step = (int) Math.floor(walked / PACE + .5);
		if (step != steps && t < HALT + .1) {
			steps = step;
			footfall(s, place.at(foot(step), .05, from + walked + .25));
		}
		for (int i = 0; i < JERKS.length; i++) {
			if (at(JERKS[i])) {
				cracks(s, i);
			}
		}
		if (at(BURST)) {
			bursts(s);
		}
		if (during(BURST + .1, BURST + .55)) {
			for (int i = Maths.count(60, dt); i > 0; i--) {
				crumbs(SNOW, place.at(rnd(-.5, .5), rnd(.8, 2.4), from + rnd(-.3, .4)), 1, .1, 1.8, new Vec3(0, .4, 0));
			}
		}
		if (at(LOOSE)) {
			looses(s);
		}
		if (at(LOOSE + FLIGHT)) {
			hits(s);
		}
	}

	/** How far it has raised its head in the ice: with every crack a third. */
	private double lifted() {
		double up = 0;
		for (double jerk : JERKS) {
			up += ramp(t, jerk, jerk + .06) / JERKS.length;
		}
		return up;
	}

	private static double foot(int step) {
		return step % 2 == 0 ? .2 : -.2;
	}

	/** Stiff in the ice with its head down; then it shakes itself, walks, and draws its bow. */
	private void hunter(Scene s, double walked, double stride) {
		double stiff = 1 - way(BURST + .02, BURST + .4);
		double up = lifted();
		double shaken = ramp(t, BURST + .08, BURST + .2) * (1 - ramp(t, BURST + .4, BURST + .68));
		double aim = way(DRAW, DRAW + .38) * (1 - way(LOOSE + .2, length));
		double pull = way(DRAW + .22, LOOSE - .08) * (1 - ramp(t, LOOSE, LOOSE + .04));
		double kick = ramp(t, LOOSE, LOOSE + .03) * (1 - way(LOOSE + .05, LOOSE + .3));
		double free = 1 - way(LOOSE + .2, length);
		double swing = Math.sin(walked / PACE * Math.PI);
		boolean left = lefty();
		move(s, walked, stride, state -> {
			if (t < BURST) {
				// Only a shape in the ice, a little clearer with every crack.
				state.lightCoords = LightCoordsUtil.pack((int) (1 + up * 5), 0);
			}
			bow(state, stiff > .5 ? 1 : pull > .72 ? 2 : pull > .35 ? 1 : pull > .04 ? 0 : -1);
		}, limbs -> {
			arm(limbs, true, left, .16 - swing * stride * .7, 0, .08, free);
			arm(limbs, false, left, .10 + swing * stride * .9, 0, -.08, free);
			// Half drawn, and lowered: it was overtaken by the ice just before the shot.
			arm(limbs, true, left, -1.18, -.18, 0, stiff);
			arm(limbs, false, left, -1.12, .72, 0, stiff);
			double high = -Math.PI / 2 - .30;
			arm(limbs, true, left, high - .12 * kick, -.10, 0, aim);
			arm(limbs, false, left, high + .1 * kick, lerp(.62, .38, pull) + .5 * kick, 0, aim);
			limbs.turn("head", .55 * stiff * (1 - up) - .30 * aim, .35 * stiff * (1 - up) + Math.sin(t * 38) * .34 * shaken, Math.cos(t * 38) * .10 * shaken);
			limbs.turn("body", 0, Math.sin(t * 38 - .6) * .20 * shaken + swing * stride * .10, 0);
			limbs.turn("right_arm", 0, 0, Math.sin(t * 38 - 1) * .22 * shaken + .22 * shaken);
			limbs.turn("left_arm", 0, 0, Math.sin(t * 38 - 1) * .22 * shaken - .22 * shaken);
		});
	}

	private boolean lefty() {
		return Minecraft.getInstance().level.getEntity(boss()) instanceof LivingEntity living && living.getMainArm() == HumanoidArm.LEFT;
	}

	/** Sets the arm that holds the bow, or the other one, whichever side that is. */
	private static void arm(Limbs limbs, boolean bow, boolean lefty, double x, double y, double z, double k) {
		double side = lefty ? -1 : 1;
		limbs.to(bow != lefty ? "right_arm" : "left_arm", x, y * side, z * side, k);
	}

	/** Lets one see how far its bow is drawn, from 0 to 2, or that it is not, less than 0. */
	private void bow(LivingEntityRenderState state, int drawn) {
		if (drawn >= 0 && state instanceof ArmedEntityRenderState armed && Minecraft.getInstance().level.getEntity(boss()) instanceof LivingEntity archer) {
			ItemStack bow = archer.getMainHandItem().copy();
			bow.set(DataComponents.ITEM_MODEL, MCUtil.id("bow_pulling_" + drawn));
			Minecraft.getInstance().getItemModelResolver().updateForLiving(armed.getMainHandItemState(), bow,
					armed.mainArm == HumanoidArm.RIGHT ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, archer);
		}
	}

	private void sounds(Scene s) {
		if (at(.05)) {
			s.sound(place.at(0, 1, place.back + 2), Clip.FREEZE, .7, .55);
			s.sound(place.at(0, 3, 0), Clip.RIPTIDE, .25, .5);
			for (double w = .1; w < 2.3; w += .19) {
				s.cue(w, () -> {
					Vec3 at = place.at(rnd(-7, 7), 0, lerp(place.back, place.front, clamp(t / 2.3)));
					s.sound(at, Maths.rnd(0, 1) < .6 ? Clip.SNOW_BREAK : Clip.FREEZE, rnd(.25, .45), rnd(.5, .8));
				});
			}
		}
		if (at(STORM)) {
			s.sound(place.at(place.left, 4, place.back), Clip.SAIL, .7, .5);
			s.sound(place.at(0, 3, -3), Clip.BREEZE, .45, .5);
			s.cue(.55, () -> s.sound(place.at(0, 3, -1), Clip.RIPTIDE, .45, .5));
			s.cue(.95, () -> s.sound(place.at(0, 3, 2), Clip.SAIL, .9, .55));
			s.cue(1.15, () -> s.sound(place.at(0, 3, 2), Clip.BREEZE, .6, .6));
		}
		if (at(WAKE)) {
			s.sound(place.at(0, 2, frozen()), Clip.STRAY, .6, .6);
			s.sound(place.at(0, 2, frozen()), Clip.FREEZE, .5, .5);
		}
		if (at(DRAW + .1)) {
			s.sound(place.at(0, 2, 0), Clip.LEASH, .5, .6);
			s.sound(place.at(0, 2, 0), Clip.BONE_STEP, .4, .6);
		}
	}

	private void cracks(Scene s, int i) {
		Vec3 at = place.at(rnd(-.6, .6), rnd(1, 2.4), frozen() + DEEP);
		s.sound(at, Clip.CRACK, .8, rnd(.55, .7));
		s.sound(at, Clip.GLASS, .45 + i * .1, rnd(.5, .65));
		s.shake(.12 + i * .05);
		s.burst(at, 18, Burst.of(FLAKE, FROST).speed(3).towards(place.way(0, .2, 1), .7).life(.6).size(.03).gravity(8));
		crumbs(PACKED, at, 12, .5, 1.6, place.way(0, .5, 1.2));
	}

	private void bursts(Scene s) {
		Vec3 at = place.at(0, 1.5, frozen());
		s.sound(at, Clip.GLASS, 1, .5);
		s.sound(at, Clip.SHARDS, .9, .6);
		s.sound(at, Clip.SMASH, .5, .9);
		s.cue(.09, () -> s.sound(at, Clip.GLASS, .8, .7));
		s.cue(.25, () -> s.sound(place.at(-2, 0, frozen() + 2), Clip.SHARDS, .4, .8));
		s.cue(.42, () -> s.sound(place.at(2, 0, frozen() + 2), Clip.SHARDS, .3, .9));
		// It shakes itself, and its bones rattle.
		for (double w = .14; w < .5; w += .09) {
			s.cue(w, () -> s.sound(at, Clip.BONE, .35, rnd(.7, .95)));
		}
		s.cue(.16, () -> s.sound(at, Clip.CLOTH_EQUIP, .5, .7));
		s.shake(.55);
		s.wave(place.at(0, .06, frozen()), 8, FROST.times(.24)).life(.7).bend(.05);
		s.burst(at, 90, Burst.of(FLAKE, FROST).speed(8).up(1.5).from(.6).life(.9).size(.04).gravity(8));
		crumbs(PACKED, at, 60, .8, 5, new Vec3(0, 1.5, 0));
		crumbs(ICE, at, 40, .8, 5, new Vec3(0, 1.5, 0));
		for (int i = 0; i < 40; i++) {
			double h = i / 40.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .06, Math.sin(h));
			s.burst(place.at(0, .35, frozen()).add(way.x * .8, rnd(0, .8), way.z * .8), 2,
					Burst.of(MIST).kind(Burst.Kind.SMOKE).towards(way, .15).speed(rnd(2, 6)).life(2.4).size(.85).drag(2).gravity(0).dark(.6));
		}
	}

	private void footfall(Scene s, Vec3 foot) {
		s.sound(foot, Clip.SNOW, .8, rnd(.55, .7));
		s.sound(foot, Clip.BONE_STEP, .3, rnd(.6, .75));
		s.sound(foot, Clip.FREEZE, .22, rnd(.7, .9));
		s.burst(foot, 6, Burst.of(MIST).kind(Burst.Kind.SMOKE).speed(1.1).up(.3).life(1).size(.4).drag(3).gravity(0).dark(.6));
		s.burst(foot, 7, Burst.of(FROST).speed(1).up(1).life(.7).size(.025).gravity(2));
		s.shake(.07);
		// Its breath.
		Body body = s.body(boss());
		if (body != null) {
			s.burst(body.eye().add(place.way(0, -.1, .45)), 5, Burst.of(MIST).kind(Burst.Kind.SMOKE).towards(place.way(0, .1, 1), .2).speed(1.1).life(.9).size(.24).drag(2).gravity(-.4).dark(.5));
		}
	}

	/** Where the arrow leaves the bow, and where it hits. */
	private Vec3 bowAt() {
		return place.at(lefty() ? .24 : -.24, 2.08, 1.05);
	}

	private Vec3 hitAt() {
		return place.at(0, mark(), place.front - .06);
	}

	private void looses(Scene s) {
		Vec3 at = bowAt();
		s.sound(at, Clip.BOW, .9, .6);
		s.sound(at, Clip.THROW, .5, .7);
		s.wave(at, 1.3, FROST.times(.5)).life(.3).bend(.04).facing(place.way(0, .3, 1));
		s.burst(at, 26, Burst.of(FLAKE, FROST).towards(place.way(0, .3, 1), .35).speed(6).life(.5).size(.03).gravity(3));
	}

	private void hits(Scene s) {
		Vec3 at = hitAt();
		s.sound(at, Clip.ARROW, .9, .6);
		s.sound(at, Clip.GLASS, .9, .6);
		s.sound(at, Clip.FREEZE, .9, .6);
		s.cue(.12, () -> s.sound(at, Clip.SHARDS, .5, .8));
		s.shake(.35);
		s.wave(at, 3.6, FROST.times(.4)).life(.6).bend(.05).plane(place.way(1, 0, 0), Maths.UP);
		s.burst(at, 60, Burst.of(FLAKE, FROST).towards(place.way(0, -.1, -1), .8).speed(5).life(1.1).size(.035).gravity(6));
		s.burst(at, 12, Burst.of(MIST).kind(Burst.Kind.SMOKE).towards(place.way(0, -.2, -1), .9).speed(2.4).life(1.6).size(.7).drag(2).gravity(1).dark(.5));
		crumbs(PACKED, at.add(place.way(0, 0, -.2)), 30, .7, 2.5, place.way(0, 0, -1.6));
		// What fell out of the air along its way.
		Vec3 from = bowAt();
		for (int i = 1; i < 14; i++) {
			s.burst(Maths.mix(from, at, i / 14.0), 3, Burst.of(FLAKE, FROST).speed(.6).life(1.3).size(.022).gravity(1.6).drag(1));
		}
	}

	/** How hard it blows. */
	private double storm() {
		return ease(ramp(t, STORM, WHITEOUT - .3)) * (1 - ease(ramp(t, WHITEOUT + .25, THIN + .5)));
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .1, 1.3) * (1 - ramp(t, LOOSE + .3, length + after));
		post.tint(.86, 1.10, 1.46, k * .9);
		post.vignette(Light.rgb(.10, .16, .22), .22 * k);
		creeping(d);
		blizzard(d, post);
		block(s, d);
		footprints(d);
		arrow(d);
		double seen = ramp(t, BURST, BURST + .3) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, FLAKE, .62 * seen, .008 * seen);
		eyes(s, d);
		// The cold creeps over the floor.
		for (int i = 0; i < 16; i++) {
			double life = (t * .2 + hash(i * 1.9)) % 1;
			Vec3 at = place.at(lerp(place.left, place.rightWall, (hash(i * 2.3) + t * .04) % 1), .3 + hash(i) * .3, lerp(place.back, place.front, hash(i * 4.1)));
			d.smoke(at, 1.6, MIST.times(.7).fade(.5 * k * Math.sin(life * Math.PI)), .45, .3, i * 3.3);
		}
	}

	/** Ferns of frost that shoot out of the floor where it is just freezing over. */
	private void creeping(Draw d) {
		for (int i = 0; i < 34; i++) {
			double x = lerp(place.left + .8, place.rightWall - .8, hash(i * 2.9));
			double z = lerp(place.back + .8, place.front - .8, hash(i * 4.3));
			double since = t - creeps(x, z) + .1;
			if (since > 0 && since < 1.3) {
				d.flat(place.at(x, .035, z), 1.0 + hash(i * 1.3) * .9, FROST.times(.6), Style.CRACK, 1.15 * out3(since / .5), .9 * (1 - ramp(since, .35, 1.3)), i * 3.7);
			}
		}
	}

	/** Snow that is driven across the room towards the party, so thick for a moment that nothing else is to be seen. */
	private void blizzard(Draw d, Post post) {
		double k = storm();
		if (k <= 0) {
			return;
		}
		double thick = ease(ramp(t, WHITEOUT - .5, WHITEOUT)) * (1 - ease(ramp(t, WHITEOUT + .15, THIN)));
		double deep = place.front - place.back;
		double wide = place.rightWall - place.left;
		Vec3 way = place.way(.55, -.10, .83);
		for (int i = 0; i < 190 * k; i++) {
			double u = (hash(i * 1.7) + t * (.9 + hash(i * 3.1) * .7)) % 1;
			double x = place.left - wide * .3 + hash(i * 2.3) * wide * 1.3 + (u - .3) * deep * .66;
			if (x < place.left || x > place.rightWall) {
				continue;
			}
			double y = .2 + hash(i * 5.9) * (place.top - .4) + Math.sin(u * 11 + i) * .25;
			d.streak(place.at(x, Math.max(.05, y - u), lerp(place.back, place.front, u)), way, .22 + hash(i * 7.3) * .35, .016 + hash(i) * .016, FLAKE.fade(.75 * k * Math.sin(u * Math.PI)));
		}
		for (int i = 0; i < 26; i++) {
			double u = (hash(i * 2.1) + t * .55) % 1;
			Vec3 at = place.at(lerp(place.left, place.rightWall, (hash(i * 4.9) + u * .5) % 1), .5 + hash(i * 3.7) * (place.top - 1.5), lerp(place.back, place.front, u));
			d.smoke(at, 2.4 + hash(i) * 1.2, Light.of(0xCFE4F2, .16).times(1 - .45 * thick).fade(.9 * k * Math.sin(u * Math.PI)), .15, .85, i * 1.7);
		}
		post.flash(BLIND, .78 * thick);
	}

	/** The light in the cracks of the ice, which flares up at every jerk. */
	private void block(Scene s, Draw d) {
		if (t < WHITEOUT || t > BURST + .3) {
			return;
		}
		double far = 0;
		double flare = 0;
		for (int i = 0; i < JERKS.length; i++) {
			far += ramp(t, JERKS[i], JERKS[i] + .07) * (i == 0 ? .42 : i == 1 ? .30 : .43);
			flare = Math.max(flare, ramp(t, JERKS[i] - .01, JERKS[i] + .02) * (1 - ramp(t, JERKS[i] + .05, JERKS[i] + .35)));
		}
		double last = ramp(t, BURST - .14, BURST);
		double k = t < BURST ? .35 + .8 * flare + .7 * last : 0;
		double z = frozen();
		if (far > 0 && k > 0) {
			Vec3 x = place.way(1, 0, 0);
			Vec3 front = place.way(0, 0, 1);
			for (int i = -1; i <= 1; i += 2) {
				d.quad(place.at(0, HIGH / 2, z + i * (DEEP + .03)), x.scale(WIDE), Maths.UP.scale(HIGH / 2), FROST.times(1.3), Style.CRACK, far, k, 4.1 + i);
				d.quad(place.at(i * (WIDE + .03), HIGH / 2, z), front.scale(DEEP), Maths.UP.scale(HIGH / 2), FROST.times(1.3), Style.CRACK, far, k, 9.3 + i);
			}
		}
		double glow = ramp(t, WAKE, WAKE + .4) * (1 - ramp(t, BURST, BURST + .3));
		d.lamp(place.at(0, 1.8, z + DEEP + .8), 6, FROST.times(glow * (.20 + .4 * flare + .5 * last)));
		double hit = ramp(t, BURST - .06, BURST) * (1 - ramp(t, BURST, BURST + .3));
		d.glow(place.at(0, 1.7, z + .4), 3.2, FROST.times(.5).fade(hit), 0);
	}

	/** Cold blue, and the first that is to be seen of it. In the ice they shine through it. */
	private void eyes(Scene s, Draw d) {
		double k = ramp(t, WAKE, WAKE + .12) * (1 - ramp(t, length - .1, length + .9)) * (t < WAKE + .4 ? .6 + .4 * noise(t * 40) : 1);
		Body body = s.body(boss());
		if (k <= 0 || body == null) {
			return;
		}
		double big = body.height() / 1.99;
		double bent = 1 - lifted();
		double aim = way(DRAW, DRAW + .38) * (1 - way(LOOSE + .2, length));
		Draw in = t < BURST ? d.through() : d;
		for (int i = -1; i <= 1; i += 2) {
			Vec3 eye = body.feet().add(place.way((i * .125 + .07 * bent) * big, (1.72 - .13 * bent + .07 * aim) * big, (.27 - .02 * bent) * big));
			in.glow(eye, .07, EYES.fade(k), 1);
			in.glow(eye, .28, EYES.times(.14).fade(k), 0);
		}
	}

	/** Every step leaves the floor frozen behind it. */
	private void footprints(Draw d) {
		double from = frozen();
		double walked = -from * glide(WALK, HALT);
		double left = 1 - ramp(t, length - .3, length + 1.6);
		for (int i = 1; (i - .5) * PACE <= walked && left > 0; i++) {
			double at = (i - .5) * PACE;
			double since = walked - at;
			d.flat(place.at(foot(i), .03, from + at + .25), .62, FROST.times(.55), Style.CRACK, 1.15 * out3(since * 2), left * (.6 + .8 * (1 - ramp(since, 0, .8))), i * 5.3);
			d.flat(place.at(foot(i), .028, from + at + .25), .8, FROST.times(.10).fade(left * ramp(since, 0, .3)), Style.GLOW, 0, 0, 0);
		}
	}

	/** One arrow of light over the party's heads, the air that freezes behind it, and the star it makes on the wall. */
	private void arrow(Draw d) {
		Vec3 from = bowAt();
		Vec3 to = hitAt();
		// Cold gathers at its tip before the shot.
		double gather = ramp(t, DRAW + .3, LOOSE) * (t < LOOSE ? 1 : 0);
		if (gather > 0) {
			d.glow(from, .10 + .22 * gather, FROST.times(1.2).fade(gather), 1);
			d.lamp(from, 4, FROST.times(.35 * gather));
			for (int i = 0; i < 9; i++) {
				double u = (t * 2.6 + hash(i * 3.3)) % 1;
				double h = hash(i * 7.7) * Maths.TAU + u * 2;
				d.streak(from.add(place.way(Math.cos(h) * (1 - u) * .8, Math.sin(h) * (1 - u) * .8, .1)), place.way(Math.cos(h), Math.sin(h), 0), .10, .012, FLAKE.fade(gather * u));
			}
		}
		if (t < LOOSE) {
			return;
		}
		double flown = ramp(t, LOOSE, LOOSE + FLIGHT);
		double trail = 1 - ramp(t, LOOSE + FLIGHT, LOOSE + 1.15);
		Vec3 tip = Maths.mix(from, to, flown);
		if (trail > 0) {
			List<Vec3> line = List.of(from, Maths.mix(from, tip, .25), Maths.mix(from, tip, .5), Maths.mix(from, tip, .75), tip);
			d.ribbon(line, u -> .05 + .10 * (1 - trail), u -> FROST.times(.9).fade(trail * trail * (.25 + .75 * u)), Style.ENERGY, 7, 1.5, 3);
			d.ribbon(line, u -> .30 + .5 * (1 - trail), u -> MIST.times(3).fade(trail * .7), Style.MIST, 5, 2, 5);
		}
		if (flown < 1) {
			d.glow(tip, .5, EYES, 1);
			d.lamp(tip, 6, FROST.times(.9));
			return;
		}
		double since = t - LOOSE - FLIGHT;
		double there = 1 - ramp(since, .7, 2.1);
		double big = 1.75 * out3(since / .28);
		Light c = FROST.times(1 + 1.5 * (1 - ramp(since, 0, .35))).fade(there);
		for (int i = 0; i < 6; i++) {
			double h = i * Maths.TAU / 6 + Math.PI / 6;
			Vec3 way = place.way(Math.cos(h), Math.sin(h), 0);
			d.streak(Maths.add(to, way, big * .5), way, big * .62, .055, c);
			for (int j = 1; j <= 2; j++) {
				Vec3 knot = Maths.add(to, way, big * (.28 + j * .24));
				double twig = big * (.34 - j * .08) * ramp(since, .08 * j, .08 * j + .15);
				for (int side = -1; side <= 1; side += 2) {
					Vec3 off = place.way(Math.cos(h + side * 1.05), Math.sin(h + side * 1.05), 0);
					d.streak(Maths.add(knot, off, twig * .5), off, twig * .6, .035, c);
				}
			}
		}
		d.glow(to, 1.7, FROST.times(.35).fade(there), 0);
		d.lamp(to.add(place.way(0, 0, -1)), 8, FROST.times(.8 * there * (1 - .6 * ramp(since, 0, .5))));
	}

	@Override
	void build(Things things, double t, double there) {
		ice(things, t);
		splinters(things, t);
		drifts(things, t, there);
		icicles(things, t, there);
		curtains(things, t, there);
		crystals(things, t, there);
		star(things, t, there);
		flakes(things, t, there);
	}

	/**
	 * The block it is frozen in: only its outside, for one looks into it. The sides behind it shine and those before it do not, so
	 * that whatever is in there is a dark shape from everywhere.
	 */
	private void ice(Things things, double t) {
		if (t < WHITEOUT - .25 || t > BURST) {
			return;
		}
		double jolt = 0;
		for (double jerk : JERKS) {
			double since = t - jerk;
			jolt += since > 0 ? Math.sin(since * 70) * .028 * Math.exp(-since * 9) : 0;
		}
		Matrix4d m = place.frame(0, 0, frozen()).rotateZ(jolt).rotateX(jolt * .6);
		double part = HIGH / 3;
		Vec3 eye = place.here(Minecraft.getInstance().gameRenderer.mainCamera().position());
		for (int y = 0; y < 3; y++) {
			for (int side = -1; side <= 1; side += 2) {
				for (int half = -1; half <= 1; half += 2) {
					pane(things, new Matrix4d(m).translate(half * WIDE / 2, y * part, side * DEEP), WIDE, part, .04, (eye.z - frozen()) * side < DEEP);
				}
				pane(things, new Matrix4d(m).translate(side * WIDE, y * part, 0), .04, part, DEEP * 2, eye.x * side < WIDE);
			}
		}
		things.bright(ICE, new Matrix4d(m).translate(0, HIGH - .04, 0), WIDE * 2, .06, DEEP * 2);
		things.block(SNOW, new Matrix4d(m).translate(-.1, HIGH, 0), WIDE * 1.7, .14, DEEP * 1.6);
		things.block(SNOW, new Matrix4d(m).translate(.35, HIGH + .1, .1), WIDE * .9, .13, DEEP);
		// Broken floes that it has pushed up around itself.
		for (int i = 0; i < 9; i++) {
			double h = i * Maths.TAU / 9 + hash(i) * .4;
			things.block(i % 3 == 0 ? BLUE : PACKED, new Matrix4d(m).translate(Math.cos(h) * (WIDE + .12), -.15, Math.sin(h) * (DEEP + .12)).rotateY(-h + Math.PI / 2).rotateX(.35 + hash(i * 3.1) * .3),
					.45 + hash(i * 1.9) * .35, .55 + hash(i * 2.7) * .75, .24);
		}
	}

	private static void pane(Things things, Matrix4d m, double wide, double high, double deep, boolean bright) {
		if (bright) {
			things.bright(ICE, m, wide, high, deep);
		} else {
			things.block(ICE, m, wide, high, deep);
		}
	}

	/** What is left of it slides over the floor and melts. */
	private void splinters(Things things, double t) {
		double since = t - BURST;
		if (since <= 0 || since > 1.75) {
			return;
		}
		for (int i = 0; i < 46; i++) {
			double h = i * 2.4 + hash(i) * .6;
			double far = (1.4 + hash(i * 1.7) * 4.4) * out3(since / 1.2);
			double x = clamp(Math.cos(h) * (.7 + far), place.left + .3, place.rightWall - .3);
			double z = clamp(frozen() + Math.sin(h) * (.6 + far), place.back + .3, place.front - .3);
			double y = Math.max(0, .3 + hash(i * 2.9) * 2.6 + (1 + hash(i * 3.7) * 2.5) * since - 9 * since * since);
			double size = .22 + hash(i * 5.1) * .36;
			double melt = 1 - ease(ramp(since, .75 + hash(i * 6.3) * .3, 1.35 + hash(i * 6.3) * .4));
			double spin = out3(since / 1.2) * (3 + hash(i * 4.7) * 8);
			Matrix4d m = place.frame(x, y, z).rotateY(spin);
			if (y > 0) {
				m.rotateX(since * 9 + i).rotateZ(since * 5);
			}
			things.block(i % 5 == 0 ? BLUE : i % 2 == 0 ? PACKED : ICE, m, size * (.5 + .5 * melt), size * .55 * melt, size * .7 * (.5 + .5 * melt));
		}
	}

	/** Snow blown up along the walls. */
	private void drifts(Things things, double t, double there) {
		double wide = place.rightWall - place.left;
		double deep = place.front - place.back;
		double midX = (place.left + place.rightWall) / 2;
		double midZ = (place.back + place.front) / 2;
		for (int i = 0; i < 44; i++) {
			double u = hash(i * 1.37 + 5);
			double off = .1 + hash(i * 2.9) * .55;
			double x = i % 4 == 0 ? place.left + off : i % 4 == 1 ? place.rightWall - off : place.left + u * wide;
			double z = i % 4 == 2 ? place.back + off : i % 4 == 3 ? place.front - off : place.back + u * deep;
			double k = ease(ramp(t, creeps(x, z) + .2, creeps(x, z) + 1.2)) * there;
			double high = (.14 + hash(i * 7.7) * .5) * k * (1.15 - off);
			// The doors stay clear.
			if (high < .01 || Math.abs(i % 4 > 1 ? x - midX : z - midZ) < 2.4) {
				continue;
			}
			things.block(SNOW, place.frame(x, 0, z).rotateY(hash(i * 3.3) * 1.5), .8 + hash(i * 4.4) * .8, high, .8 + hash(i * 5.5) * .8);
		}
	}

	/** Icicles under the ceiling, the longest ones near the walls and none where the arrow flies. */
	private void icicles(Things things, double t, double there) {
		for (int i = 0; i < 40; i++) {
			double x = lerp(place.left + .4, place.rightWall - .4, hash(i * 3.9));
			double z = lerp(place.back + .4, place.front - .4, hash(i * 6.1));
			double edge = Math.min(Math.min(x - place.left, place.rightWall - x), Math.min(z - place.back, place.front - z));
			double began = creeps(x, z) + .5 + hash(i) * .4;
			double k = ease(ramp(t, began, began + 1.1)) * there;
			if (k <= 0 || Math.abs(x) < .9) {
				continue;
			}
			double long_ = (.5 + hash(i * 8.3) * .7) * (edge < 2 ? 1.9 : 1) * k;
			double thick = .24 + hash(i * 2.2) * .16;
			Matrix4d m = place.frame(x, place.top, z).rotateY(hash(i * 4.4) * 1.6);
			for (int part = 0; part < 3; part++) {
				double w = thick * (1 - part * .32);
				things.block(i % 3 == 0 ? BLUE : PACKED, new Matrix4d(m).translate(0, -long_ * (part + 1) / 3, 0), w, long_ / 3 + .01, w);
			}
		}
	}

	/** Frozen falls that have run down the walls from the ceiling, column beside column. */
	private void curtains(Things things, double t, double there) {
		double midX = (place.left + place.rightWall) / 2;
		double midZ = (place.back + place.front) / 2;
		for (int wall = 0; wall < 4; wall++) {
			double from = wall < 2 ? place.back : place.left;
			double to = wall < 2 ? place.front : place.rightWall;
			for (int i = 0; i < to - from; i++) {
				double n = noise((i + wall * 31) * .37 + 3);
				double u = from + i + .5;
				boolean door = Math.abs(u - (wall < 2 ? midZ : midX)) < 2.4;
				if (n < .24 || door && wall == 3) {
					continue;
				}
				double x = wall == 0 ? place.left : wall == 1 ? place.rightWall : u;
				double z = wall == 2 ? place.back : wall == 3 ? place.front : u;
				double began = creeps(x, z) + .4;
				double k = ease(ramp(t, began, began + 1.3)) * there;
				if (k <= 0) {
					continue;
				}
				double full = place.top * (.16 + n * .62 + (hash(i * 3.1 + wall) - .5) * .22);
				double long_ = Math.min(full, door ? place.top - 3.9 : place.top) * k;
				BlockState block = noise((i + wall * 17) * .6 + 50) > .55 ? BLUE : PACKED;
				Matrix4d m = place.frame(x, place.top - long_, z).rotateY(wall < 2 ? Math.PI / 2 : 0);
				double deep = .16 + hash(i * 2.3 + wall) * .22;
				things.block(block, m, 1, long_, deep);
				things.block(block, new Matrix4d(m).translate(hash(i + wall) * .4 - .2, -.55 * k, 0), .46, .6 * k, deep * .7);
			}
		}
	}

	/** Slanting columns of ice in the corners. */
	private void crystals(Things things, double t, double there) {
		for (int i = 0; i < 4; i++) {
			int right = i % 2 == 0 ? -1 : 1;
			int front = i < 2 ? -1 : 1;
			double x = right < 0 ? place.left + .7 : place.rightWall - .7;
			double z = front < 0 ? place.back + .7 : place.front - .7;
			for (int j = 0; j < 5; j++) {
				double n = hash(i * 7.3 + j * 1.9);
				double began = creeps(x, z) + .25 + j * .12;
				double k = out3(ramp(t, began, began + .5)) * there;
				if (k <= 0) {
					continue;
				}
				// They lean out of the corner, each its own way.
				Matrix4d m = place.frame(x + (j == 0 ? 0 : (hash(i + j * 3.3) - .5) * .9), -.2, z + (j == 0 ? 0 : (hash(i * 2 + j * 4.1) - .5) * .9))
						.rotateZ(right * (.10 + n * .34)).rotateX(-front * (.08 + hash(i + j * 8.1) * .34)).rotateY(n * 1.5);
				double wide = j == 0 ? .85 : .34 + n * .3;
				double high = (j == 0 ? 3.4 : 1.1 + hash(i * 3 + j) * 1.5) * k;
				BlockState block = j % 2 == 0 ? BLUE : PACKED;
				things.block(block, m, wide, high, wide);
				things.block(block, new Matrix4d(m).translate(0, high, 0).rotateY(.4), wide * .6, .34 * k, wide * .6);
			}
		}
	}

	/** The star stays on the wall, in ice. */
	private void star(Things things, double t, double there) {
		double k = out3(ramp(t, LOOSE + FLIGHT, LOOSE + FLIGHT + .3)) * there;
		if (k <= 0) {
			return;
		}
		Matrix4d m = place.frame(0, mark(), place.front - .03);
		things.block(BLUE, new Matrix4d(m).translate(0, -.16 * k, 0), .32 * k, .32 * k, .14);
		for (int i = 0; i < 6; i++) {
			Matrix4d ray = new Matrix4d(m).rotateZ(i * Maths.TAU / 6);
			things.block(PACKED, ray, .15, 1.65 * k, .08 + i * .002);
			for (int j = 1; j <= 2; j++) {
				for (int side = -1; side <= 1; side += 2) {
					things.block(PACKED, new Matrix4d(ray).translate(0, (.38 + j * .42) * k, 0).rotateZ(side * 1.05), .10, (.62 - j * .14) * k, .06 + i * .002);
				}
			}
		}
	}

	/** It goes on snowing a little along the walls for as long as the room is the hunter's. */
	private void flakes(Things things, double t, double there) {
		double k = ramp(t, THIN, THIN + 1) * there;
		for (int i = 0; i < 26 && k > 0; i++) {
			double u = (t * (.13 + hash(i * 2.1) * .08) + hash(i * 1.7)) % 1;
			double off = .3 + hash(i * 3.7) * 1.3;
			double along = hash(i * 5.3);
			double x = i % 4 == 0 ? place.left + off : i % 4 == 1 ? place.rightWall - off : lerp(place.left, place.rightWall, along);
			double z = i % 4 == 2 ? place.back + off : i % 4 == 3 ? place.front - off : lerp(place.back, place.front, along);
			double size = .05 * k * Math.min(1, Math.min(u, 1 - u) * 12);
			things.block(SNOW, place.frame(x + Math.sin(t * 1.1 + i) * .2, place.top * (1 - u), z + Math.cos(t * .9 + i) * .2).rotateY(t + i).rotateX(t * 1.3 + i), size, size, size);
		}
	}
}
