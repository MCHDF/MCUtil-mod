package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Fire, blood and ice that stay on a mob for a while, and the dust it raises when it is pushed. It belongs to the mob. */
public final class Marks implements Effect {
	private static final Light COLD = Light.rgb(.16, .42, .75);
	private static final double DRIP = .11;
	private static final double SLIDE = .55;
	private static final int CRYSTALS = 6;
	/** How wide and high the mobs are that the numbers here are made for. */
	private static final double WIDE = .6;
	private static final double HIGH = 1.95;
	private double fire;
	private double blood;
	private double drip;
	private double frost;
	private double iced;
	private double slide;
	private boolean dead;

	private Marks() {
	}

	/** The marks of this mob. */
	static Marks on(int mob) {
		Marks marks = Effects.find(Marks.class, mob);
		return marks == null ? Effects.start(new Marks(), mob) : marks;
	}

	/** Whether a weapon has set this mob on fire, so the game's own flames stay away, even while it falls over. */
	public static boolean burning(int mob) {
		Marks marks = Effects.find(Marks.class, mob);
		return marks != null && marks.fire > 0;
	}

	void burn(double seconds) {
		fire = Math.max(fire, seconds);
	}

	void bleed(double seconds) {
		blood = Math.max(blood, seconds);
	}

	void freeze(double seconds) {
		frost = Math.max(frost, seconds);
	}

	void slide() {
		slide = SLIDE;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.gone()) {
			return false;
		}
		dead |= dead(scene.me().id());
		if (dead) {
			return fire > 0;
		}
		Body mob = scene.me();
		double w = mob.width() / WIDE;
		double h = mob.height() / HIGH;
		if (fire > 0) {
			fire -= dt;
			if (chance(34, dt)) {
				Vec3 at = mob.feet().add(rnd(-.32, .32) * w, rnd(.1, 1.7) * h, rnd(-.25, .25) * w);
				scene.burst(at, 1, Burst.of(Hues.FIRE, Hues.FIRE, Hues.FLAME).kind(Burst.Kind.SMOKE).speed(.3).up(1.7).life(.55).size(.12).gravity(-2).drag(1));
			}
		}
		if (blood > 0) {
			blood -= dt;
			drip -= dt;
			if (drip < 0) {
				drip = DRIP;
				scene.burst(mob.chest().add(rnd(-.25, .25) * w, rnd(-.3, .2) * h, rnd(-.25, .25) * w), 1, Pieces.drops(Hues.BLOOD).speed(.4).life(.8));
			}
		}
		if (frost > 0) {
			frost -= dt;
			iced = Math.min(1, iced + dt * 6);
			if (chance(9, dt)) {
				Vec3 at = mob.chest().add(rnd(-.4, .4) * w, rnd(.2, .8) * h, rnd(-.4, .4) * w);
				scene.burst(at, 1, Burst.of(Hues.WHITE).kind(Burst.Kind.GLOW).speed(.3).life(1).size(.03).gravity(1));
			}
		} else {
			iced = Math.max(0, iced - dt * 2);
		}
		if (slide > 0) {
			slide -= dt;
			if (chance(40, dt)) {
				scene.burst(mob.feet().add(0, .1, 0), 1, Pieces.smoke(Hues.STONE).speed(.5).up(.4).life(.6).size(.16));
			}
		}
		return fire > 0 || blood > 0 || frost > 0 || iced > 0 || slide > 0;
	}

	private static boolean dead(int mob) {
		return Minecraft.getInstance().level.getEntity(mob) instanceof LivingEntity living && living.isDeadOrDying();
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (dead) {
			return;
		}
		Body mob = scene.me();
		if (fire > 0) {
			d.lamp(mob.chest(), 3.4, Hues.FIRE.times(.35 * Math.min(1, fire * 2)));
		}
		if (iced > 0) {
			d.aura(mob.id(), Hues.ICE.fade(.30 * iced), 0, .2);
			// Half of the design's .5: the game's mobs are darker than its own and would lose their faces.
			d.wash(mob.id(), COLD.fade(.28 * iced));
			drawCrystals(d, mob);
		}
	}

	/** Ice that grows around its feet. */
	private void drawCrystals(Draw d, Body mob) {
		for (int i = 0; i < CRYSTALS; i++) {
			double a = i * TAU / CRYSTALS;
			double r = (.34 + hash(i) * .2) * mob.width() / WIDE;
			Vec3 up = unit(new Vec3(Math.cos(a) * .5, 1, Math.sin(a) * .5));
			Vec3 foot = mob.feet().add(Math.cos(a) * r, 0, Math.sin(a) * r);
			d.streak(add(foot, up, .2 * iced), up, (.22 + hash(i + 7) * .2) * iced, .07, Hues.ICE.fade(.9));
		}
	}
}
