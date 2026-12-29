package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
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

	private final double holding;
	/** Who struck since the last step, -1 being nobody that can be seen. */
	private final List<Integer> caught = new ArrayList<>();
	private final List<Blow> blows = new ArrayList<>();
	private boolean burst;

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
		scene.later(ANSWER, () -> {
			Body struck = scene.body(id);
			if (struck != null) {
				Blows.strike(scene, struck, LIME, out);
				scene.burst(struck.chest(), 20, Burst.of(LIME).speed(5).towards(out, .3).life(.5));
				scene.shake(.4);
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
