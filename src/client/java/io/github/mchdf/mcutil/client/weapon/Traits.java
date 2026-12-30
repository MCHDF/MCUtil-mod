package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Scene;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;

/** What the traits do at the moment of a hit. What stays on a mob for a while are its {@link Marks}. */
final class Traits {
	private static final Light BRIGHT_BLOOD = Light.of(0xFF1E30, 1.1);
	private static final Light FED = Light.rgb(.55, .03, .06);
	/** How long a bolt of 연쇄 번개 is seen, how long it takes to the next mob, and how long until it leaps on from there. */
	private static final double BOLT = .4;
	private static final double LEAP = .05;
	private static final double HOP = .1;

	private Traits() {
	}

	/** 화염. */
	static void fire(Scene scene, Body mob, double seconds) {
		scene.burst(mob.chest(), 12, Pieces.drops(Hues.FIRE).speed(2.4).life(.6).gravity(-4));
		Marks.on(mob.id()).burn(seconds);
	}

	/** 출혈. */
	static void bleed(Scene scene, Body mob, double seconds) {
		scene.burst(mob.chest(), 12, Pieces.drops(Hues.BLOOD).speed(2.6).life(.7).gravity(11));
		Marks.on(mob.id()).bleed(seconds);
	}

	/** Its wounds hurt again. */
	static void bled(Scene scene, Body mob) {
		scene.burst(mob.chest(), 7, Pieces.drops(Hues.BLOOD).speed(1.8).life(.7));
	}

	/** 냉기. */
	static void frost(Scene scene, Body mob, double seconds) {
		scene.burst(mob.chest(), 14, Pieces.drops(Hues.ICE, Hues.WHITE).speed(2.6).life(.8).gravity(5));
		scene.wave(mob.feet().add(0, .04, 0), .95, Hues.ICE).life(.4).crack(1);
		Marks.on(mob.id()).freeze(seconds);
	}

	/** 넉백. */
	static void push(Scene scene, Body mob, Vec3 direction) {
		Pieces.ring(scene, add(mob.chest(), direction, .3), direction, .85, Hues.WIND).life(.32).bend(.02);
		Pieces.ring(scene, add(mob.chest(), direction, 1), direction, .60, Hues.WIND.times(.8)).life(.42);
		Marks.on(mob.id()).slide();
	}

	/** 연쇄 번개: from a place to the first of these mobs, from there to the next one, and so on. */
	static void chain(Strike strike, Supplier<Vec3> start, List<Body> mobs) {
		Scene scene = strike.scene();
		Supplier<Vec3> from = start;
		for (int i = 0; i < mobs.size(); i++) {
			Supplier<Vec3> to = chest(scene, mobs.get(i));
			leap(strike, from, to, i * HOP);
			Body mob = mobs.get(i);
			scene.later(i * HOP + LEAP, () -> {
				scene.burst(to.get(), 12, Pieces.drops(Hues.SPARK).speed(5).life(.35));
				scene.wave(now(scene, mob).floor(), 1, Hues.SPARK).life(.35);
			});
			from = to;
		}
	}

	/** One bolt, which shoots across after {@code wait} and then flickers between the two until it has faded. */
	private static void leap(Strike strike, Supplier<Vec3> from, Supplier<Vec3> to, double wait) {
		double seed = Maths.rnd(0, 99);
		strike.show(wait, BOLT, (d, post, u) -> {
			Vec3 a = from.get();
			Vec3 tip = mix(a, to.get(), clamp(u * BOLT / LEAP));
			d.over().bolt(a, tip, seed + Math.floor(u * BOLT * 22) * 9, .030, Hues.SPARK.fade((1 - u) * 1.2), 2, .13);
			d.lamp(tip, 6, Hues.SPARK.times((1 - u) * .7));
		});
	}

	/** The middle of a mob wherever it is by now, or where it was when the lightning set out if it is gone. */
	static Supplier<Vec3> chest(Scene scene, Body mob) {
		return () -> now(scene, mob).chest();
	}

	private static Body now(Scene scene, Body mob) {
		Body now = scene.body(mob.id());
		return now == null ? mob : now;
	}

	/** 처형. */
	static void execute(Strike strike, Body mob) {
		Scene scene = strike.scene();
		scene.burst(mob.chest(), 22, Pieces.drops(Hues.BLOOD).speed(6).life(.6));
		scene.wave(mob.floor(), 1.7, Hues.BLOOD).life(.5);
		scene.shake(.3);
		strike.show(.5, (d, post, u) -> {
			drawStroke(d, mob.chest(), 1, clamp(u * 6), 1 - u);
			drawStroke(d, mob.chest(), -1, clamp(u * 6 - .9), 1 - u);
			d.lamp(mob.chest(), 5, Hues.BLOOD.times((1 - u) * .8));
		});
	}

	/** One of the two strokes of the cross, {@code grown} from 0 to 1, with so much of it left. */
	private static void drawStroke(Draw d, Vec3 at, int side, double grown, double left) {
		if (grown > 0) {
			Vec3 along = unit(add(d.right(), d.up(), side));
			d.over().streak(at, along, 1.7 * out3(grown), .11 * left, Hues.BLOOD.times(1.6).fade(left * 1.5));
			d.over().streak(at, along, 1.3 * out3(grown), .035 * left, Hues.WHITE.fade(left));
		}
	}

	/** 흡혈: the blood of the dead flies to whoever killed it. */
	static void drain(Strike strike, Body mob) {
		Scene scene = strike.scene();
		scene.burst(mob.chest(), 34, Pieces.drops(Hues.BLOOD.times(1.1), BRIGHT_BLOOD).life(1.5).size(.055).gravity(0).drag(2.6)
				.pull(30, () -> scene.me().feet().add(0, 1.15, 0)));
		strike.show(.62, .7, (d, post, u) -> post.vignette(FED, .34 * Math.sin(u * Math.PI)));
	}
}
