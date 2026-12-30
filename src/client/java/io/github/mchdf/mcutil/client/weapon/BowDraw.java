package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import net.minecraft.world.phys.Vec3;

/** A bow being drawn: light gathers at the arrow's tip, and a ring closes around it when it is drawn all the way. */
final class BowDraw implements Marked {
	/** The game's bow is drawn after a second. */
	private static final double DRAWN = 1;
	private static final double FLASH = .35;
	private final Weapon weapon;
	private double held;

	BowDraw(Weapon weapon) {
		this.weapon = weapon;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		held = Using.seconds(scene.me().id(), weapon);
		if (held > .15 && chance(40 * weapon.force(), dt)) {
			double a = Maths.rnd(0, Maths.TAU);
			Vec3 from = Aim.before(scene.me(), .02 + Math.cos(a) * .34, -.02 + Math.sin(a) * .34, -1.3);
			scene.burst(from, 1, Pieces.drops(weapon.tone(1.3)).speed(.1).life(.3).size(.012).gravity(0).drag(0)
					.pull(14, () -> Aim.before(scene.me(), .02, -.02, -1.2)));
		}
		return held >= 0;
	}

	/** How far the bow is drawn, as the game counts it. */
	private double force() {
		return Math.min(1, (held * held + held * 2) / 3);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double g = force();
		Vec3 tip = d.view(.02, -.02, -1.25);
		d.over().glow(tip, .03 + .055 * g * weapon.force(), weapon.tone(1.3).fade(.55 * g), .6);
		double full = (held - DRAWN) / FLASH;
		if (full > 0 && full < 1) {
			d.over().flat(tip, .30 * (1 - out3(full)) + .06, weapon.tone(1.5).fade(1 - full * .4), Style.WAVE, .82, .10, 1, d.right(), d.up());
		}
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		Using.gauge(view, px, Math.min(1, held / DRAWN), weapon.color());
	}
}
