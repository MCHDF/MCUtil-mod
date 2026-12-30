package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * 가시 껍데기: a shell of light around the player. Blows are caught in it and leave it again as thorns.
 *
 * <p>{@code use} says how long it holds, {@code block} whose blow it has caught, or nobody's.
 */
final class ThornShell extends Fading {
	private static final Light LIME = Light.of(0xA6FF4A, 2.2);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final double RADIUS = 1.75;
	/** How high above the feet its middle is. */
	private static final double MIDDLE = 1.1;
	private static final int THORNS = 26;
	/** The plugin answers a blow this many seconds after it. */
	private static final double ANSWER = .1;

	/** By then the shell has grown and locks. */
	private static final double GROWN = .35;
	/** When a branch gives a crack while it bends. */
	private static final double[] BENDING = {.10, .19, .25};
	/** Wood creaks louder and louder for so long before the shell bursts, a deep groan and, at this pitch, a crackle that ends in a snap. */
	private static final double GROANING = 2.4;
	private static final double CRACKLE = 1.7;
	private static final double CRACKLING = 2.3 / CRACKLE;
	/** Splinters fall for so long after it. */
	private static final double FALLING = .8;
	/** Blows that follow each other more quickly than this are not heard one by one. */
	private static final double APART = .15;

	private final double holding;
	/** Who struck since the last step, -1 being nobody that can be seen. */
	private final List<Integer> caught = new ArrayList<>();
	private final List<Blow> blows = new ArrayList<>();
	private boolean burst;
	/** When a blow was last heard. */
	private double heardAt = -1;

	/** A blow in the shell and the thorns that answer it. */
	private static final class Blow {
		private static final double SECONDS = .6;

		private final Vec3 at;
		private final int mob;
		private final double seed = rnd(0, 30);
		private double age;

		private Blow(Vec3 at, int mob) {
			this.at = at;
			this.mob = mob;
		}
	}

	private ThornShell(double seconds) {
		holding = seconds;
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new ThornShell(message.n().getFirst()), message.who());
			case "block" -> {
				ThornShell shell = Effects.find(ThornShell.class, message.who());
				if (shell != null) {
					shell.caught.add(message.mobs().isEmpty() ? -1 : message.mobs().getFirst());
				}
			}
			case "end" -> cut(ThornShell.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("thorn_shell", LIME);
		scene.wave(scene.me().floor(), 3.4, LIME).bend(.04);
		scene.shake(.3);
		soundGrowing(scene);
		soundLeaving(scene);
	}

	@Override
	boolean go(Scene scene, double dt) {
		for (int id : caught) {
			catchBlow(scene, id);
		}
		caught.clear();
		blows.forEach(blow -> blow.age += dt);
		blows.removeIf(blow -> blow.age > Blow.SECONDS);
		if (scene.t > holding && !burst) {
			burst = true;
			scene.burst(scene.me().feet().add(0, 1.2, 0), 60, Burst.of(LIME).speed(4).from(1.6).life(.8));
			scene.wave(scene.me().floor(), 5, LIME).bend(.04);
			soundBurst(scene);
		}
		return !burst || !blows.isEmpty();
	}

	private void catchBlow(Scene scene, int id) {
		Vec3 middle = middle(scene);
		Body mob = scene.body(id);
		Vec3 out = mob == null ? scene.me().ahead() : unit(mob.chest().subtract(middle));
		Vec3 at = add(middle, out, RADIUS);
		blows.add(new Blow(at, id));
		scene.wave(at, 1.1, LIME).life(.4).plane(unit(out.cross(Maths.UP)), Maths.UP);
		soundBlow(scene, at, id);
		scene.later(ANSWER, () -> {
			Body struck = scene.body(id);
			if (struck != null) {
				Blows.strike(scene, struck, LIME, out);
				scene.burst(struck.chest(), 20, Burst.of(LIME).speed(5).towards(out, .3).life(.5));
				scene.shake(.4);
			}
		});
	}

	// ---- what it sounds like ----

	/** Branches bend and creak, crack three times and lock with a clack of wood; then the thorns spring out. */
	private void soundGrowing(Scene scene) {
		Vec3 at = scene.me().chest();
		Voice creak = scene.sound(at, Clip.CREAKING_TWITCH, 1, .8);
		scene.later(GROWN - .05, creak::fade);
		later(scene, .03, () -> scene.sound(at, Clip.BRANCH, .8, .6));
		later(scene, .12, () -> scene.sound(at, Clip.LEAVES, .9, .9));
		for (int i = 0; i < BENDING.length; i++) {
			double loud = .6 + .1 * i;
			later(scene, BENDING[i], () -> scene.sound(at, Clip.STEM, loud, rnd(.74, .86)));
		}
		later(scene, GROWN - .08, () -> scene.sound(at, Clip.WOOD, .9, .65));
		later(scene, GROWN - .03, () -> scene.sound(at, Clip.WOOD_HIT, .25, .7));
		later(scene, GROWN + .05, () -> scene.sound(at, Clip.BRANCH_PLACE, .6, 1.5));
	}

	/** Shortly before its end the wood is under tension: it groans and crackles, and snaps in the moment the shell bursts. */
	private void soundLeaving(Scene scene) {
		later(scene, holding - GROANING, () -> scene.sound(scene.me().chest(), Clip.CREAK, .5, 1.5));
		later(scene, holding - CRACKLING, () -> scene.sound(scene.me().chest(), Clip.CREAKING_TWITCH, .6, CRACKLE));
	}

	/**
	 * Under the plugin's shield hard wood takes the blow with a dry crack. The thorns are heard when they strike, one after the
	 * other, if there is somebody to strike.
	 */
	private void soundBlow(Scene scene, Vec3 at, int id) {
		if (scene.t - heardAt < APART) {
			return;
		}
		heardAt = scene.t;
		scene.sound(at, Clip.WOOD_HIT, .28, rnd(1.15, 1.35));
		scene.sound(at, Clip.STEM, .8, rnd(.74, .86));
		double strikes = scene.t + ANSWER;
		later(scene, strikes - .04, () -> soundStruck(scene, id, Clip.THORN_HURT, .6, rnd(.92, 1.08)));
		later(scene, strikes + rnd(.03, .05), () -> soundStruck(scene, id, Clip.PIERCE, .9, rnd(.97, 1.13)));
		later(scene, strikes + rnd(.07, .10), () -> soundStruck(scene, id, Clip.ARROW, .5, rnd(1.1, 1.3)));
	}

	private static void soundStruck(Scene scene, int id, Clip clip, double volume, double pitch) {
		Body struck = scene.body(id);
		if (struck != null) {
			scene.sound(struck.chest(), clip, volume, pitch);
		}
	}

	/** The wood breaks. Leaves flutter off, and splinters rain down, fewer and fewer. */
	private void soundBurst(Scene scene) {
		scene.mute();
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.BRANCH, .9, .9);
		scene.sound(at, Clip.WOOD_BREAK, .45, 1.1);
		later(scene, scene.t + .06, () -> scene.sound(around(scene), Clip.LEAVES, 1, 1.1));
		later(scene, scene.t + .22, () -> scene.sound(around(scene), Clip.LEAF_LITTER, 1, .9));
		later(scene, scene.t + .45, () -> scene.sound(around(scene), Clip.LEAVES, .8, .8));
		for (double after = .18; after < FALLING; after += rnd(.06, .16)) {
			double loud = lerp(1, .4, after / FALLING);
			later(scene, scene.t + after, () -> soundSplinter(scene, loud));
		}
	}

	private static void soundSplinter(Scene scene, double loud) {
		double which = rnd(0, 3);
		Vec3 at = around(scene);
		if (which < 1) {
			scene.sound(at, Clip.STEM, .5 * loud, rnd(1.2, 1.7));
		} else if (which < 2) {
			scene.sound(at, Clip.WOOD_CLICK, .35 * loud, rnd(1.2, 1.7));
		} else {
			scene.sound(at, Clip.BAMBOO, .9 * loud, rnd(1.2, 1.7));
		}
	}

	/** Somewhere on the ground near the player. */
	private static Vec3 around(Scene scene) {
		return scene.me().floor().add(rnd(-2, 2), 0, rnd(-2, 2));
	}

	/** At this second of the shell, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	private static Vec3 middle(Scene scene) {
		return scene.me().feet().add(0, MIDDLE, 0);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (!burst) {
			drawShell(scene, d, post);
		}
		for (Blow blow : blows) {
			drawThorns(scene, d, blow);
		}
	}

	private void drawShell(Scene scene, Draw d, Post post) {
		double t = scene.t;
		double k = Math.min(1, t * 4) * Math.min(1, (holding - t) * 3) * there;
		double r = RADIUS * (.4 + .6 * out3(t * 3));
		Vec3 middle = middle(scene);
		d.dome(middle, r, LIME.fade(.5 * k), Style.SHIELD, 1, 26, 0, -.35);
		for (int i = 0; i < THORNS; i++) {
			double e = Math.asin(1 - (i + .5) / THORNS * 1.35);
			double h = i * 2.39996;
			Vec3 out = new Vec3(Math.cos(e) * Math.cos(h), Math.sin(e), Math.cos(e) * Math.sin(h));
			Vec3 foot = add(middle, out, r * .98);
			Vec3 tip = add(middle, out, r + .55 + Math.sin(t * 5 + i) * .06);
			Light c = (i % 4 == 0 ? WHITE : LIME).fade(.9 * k);
			d.ribbon(List.of(foot, mix(foot, tip, .5), tip), u -> .075 * (1 - u) + .004, u -> c, Style.ENERGY, 3, 2, i);
		}
		d.flat(scene.me().feet().add(0, .03, 0), 2.5, LIME.fade(.7 * k), Style.CIRCLE, clamp(t * 2), t * .6, 1);
		d.lamp(scene.me().feet().add(0, 1.6, 0), 6, LIME.times(.25 * k));
		post.tint(.92, 1.05, .88, .4 * k);
	}

	private void drawThorns(Scene scene, Draw d, Blow blow) {
		double k = (1 - blow.age / Blow.SECONDS) * there;
		d.over().glow(blow.at, .8 * k, LIME.fade(.8 * k));
		d.lamp(blow.at, 6, LIME.times(k));
		Body mob = scene.body(blow.mob);
		if (mob == null) {
			return;
		}
		for (int i = 0; i < 3; i++) {
			Vec3 from = blow.at.add((hash(blow.seed + i) - .5) * .8, (hash(blow.seed + i + 4) - .5) * .8, 0);
			d.bolt(from, mob.chest(), blow.seed + i * 5 + Math.floor(blow.age * 24), .055, LIME.fade(k), 1, .08);
		}
	}
}
