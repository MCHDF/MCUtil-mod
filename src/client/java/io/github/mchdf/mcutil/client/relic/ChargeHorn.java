package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * 돌진 뿔: held to gather, let go to charge. The horns of a ram made of light close around the player, then carry them
 * through whatever stands in the way.
 *
 * <p>What it draws of {@link Wire.RelicFx}, by its {@code act}: from {@code aim} on the player gathers; {@code dash}
 * carries them along, {@code n} being the strength, how many blocks, the seconds, the place it begins at and x and z of
 * the direction; {@code hit} strikes {@code mobs}; {@code end} takes the gathering away. The blow at the end comes by
 * itself, so {@code land} says nothing new.
 */
final class ChargeHorn implements Marked {
	/** Held to gather, let go to charge. */
	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Say.what("charge_horn", "aim");
		}

		@Override
		public void release(double seconds) {
			Vec3 look = Minecraft.getInstance().player.getLookAngle();
			Say.what("charge_horn", "release", look.x, look.y, look.z, Math.min(1, seconds / GATHERING));
		}

		@Override
		public void cancel() {
			Say.what("charge_horn", "cancel");
		}
	};

	private static final Light GOLD = Light.of(0xFFB43C, 3);
	private static final Light FIRE = Light.of(0xFF6A24, 4);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final double GATHERING = 1.1;
	private static final double DASH = .42;
	private static final int TEXT = 0xFFFFD66B;
	private static final int SHADOW = 0xFF150B0F;

	/** How far the horns have closed, 0 to 1. */
	private double gathered;
	private boolean dashing;
	private double length;
	private Vec3 ahead = Draw.NORTH;
	/** How much of the dash is over, 0 to 1. */
	private double dash;
	private boolean stopped;
	private List<Integer> struck = List.of();

	static void hear(Wire.RelicFx message) {
		ChargeHorn horn = Effects.find(ChargeHorn.class, message.who());
		switch (message.act()) {
			case "aim" -> {
				if (horn == null || horn.dashing) {
					Effects.start(new ChargeHorn(), message.who());
				}
			}
			case "dash" -> {
				if (horn == null || horn.dashing) {
					horn = Effects.start(new ChargeHorn(), message.who());
				}
				List<Double> n = message.n();
				horn.charge(n.get(1), new Vec3(n.get(6), 0, n.get(7)));
			}
			case "hit" -> {
				if (horn != null) {
					horn.struck = message.mobs();
				}
			}
			case "end" -> {
				if (horn != null) {
					horn.stopped = true;
				}
			}
			default -> {
			}
		}
	}

	private void charge(double blocks, Vec3 direction) {
		length = blocks;
		ahead = direction;
		dashing = true;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		Body me = scene.me();
		if (!struck.isEmpty()) {
			strike(scene);
		}
		if (stopped || scene.gone()) {
			return false;
		}
		if (!dashing) {
			gather(scene, me, dt);
			return true;
		}
		if (dash == 0) {
			scene.shake(.5);
			scene.burst(me.feet().add(0, .42, 0), 40, Burst.of(GOLD, FIRE).speed(5).life(.6).up(1));
			scene.wave(me.floor(), 3, GOLD).life(.5);
		}
		dash += dt / DASH;
		scene.fov = lerp(scene.fov, 98, Math.min(1, dt * 16));
		scene.burst(me.feet().add(rnd(-1, 1), rnd(.1, 2), rnd(-1, 1)), sparks(dt), Burst.of(GOLD, FIRE).speed(2).life(.5).size(.06));
		if (dash < 1) {
			return true;
		}
		scene.shake(1);
		scene.wave(add(me.floor(), ahead, 1.2), 5.5, FIRE).bend(.06).crack(3.6).life(.8);
		scene.burst(add(me.feet().add(0, .3, 0), ahead, 1.4), 70, Burst.of(GOLD, FIRE).speed(8).life(.8).up(2));
		return false;
	}

	private void gather(Scene scene, Body me, double dt) {
		if (gathered == 0) {
			scene.call("charge_horn", GOLD);
		}
		gathered = Math.min(1, gathered + dt / GATHERING);
		scene.fov = lerp(scene.fov, 62, Math.min(1, dt * 6));
		if (chance(60, dt)) {
			Vec3 from = add(me.eye(), me.look(), 2.2).add(rnd(-2, 2), rnd(-1.4, 1.2), rnd(-1, 1));
			scene.burst(from, 1, Burst.of(GOLD).speed(0).life(.7).size(.05).gravity(0).pull(26, () -> add(scene.me().eye(), scene.me().look(), 1.5)));
		}
	}

	/** Five in every sixtieth of a second, as in the design. */
	private static int sparks(double dt) {
		double n = 5 * 60 * dt;
		return (int) n + (chance(1, n - Math.floor(n)) ? 1 : 0);
	}

	private void strike(Scene scene) {
		for (int id : struck) {
			Body mob = scene.body(id);
			if (mob != null) {
				Vec3 away = mob.feet().subtract(scene.me().feet());
				double side = away.x * -ahead.z + away.z * ahead.x > 0 ? 1 : -1;
				Blows.strike(scene, mob, GOLD, Maths.unit(new Vec3(ahead.x - ahead.z * side * .7, 0, ahead.z + ahead.x * side * .7)));
				scene.wave(mob.chest(), 2, GOLD).life(.35).bend(.05).plane(Draw.EAST, Maths.UP);
				scene.shake(.9);
			}
		}
		struck = List.of();
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double k = dashing ? 1 : gathered;
		double on = dashing ? 1 - Math.pow(clamp(dash), 5) : 1;
		drawHorns(d, k, on);
		post.vignette(Light.rgb(.5, .16, .02), .35 * k * on);
		if (dashing) {
			drawRush(scene, d, on);
			post.speed(1.6 * on);
			post.chroma(.012 * on);
			post.rush();
		} else {
			drawPath(scene, d);
		}
	}

	private void drawHorns(Draw d, double k, double on) {
		double grown = clamp(k * 1.3);
		double strength = (dashing ? .75 : .45 * k) * on;
		for (int s = -1; s <= 1; s += 2) {
			for (int j = 0; j < 3; j++) {
				List<Vec3> points = new ArrayList<>(27);
				for (int i = 0; i <= 26; i++) {
					double u = i / 26.0;
					double h = -.5 + u * 5.2;
					double r = lerp(.52, .10, u) * (1 + j * .06);
					points.add(d.view(s * (.62 - Math.cos(h) * r * .85 + (1 - k) * .4), .10 + Math.sin(h) * r, -1.35 - u * .10 + j * .03));
				}
				d.over().ribbon(points, u -> u < grown ? .075 * (1 - u * .75) : 0, u -> (u < .2 ? FIRE : GOLD).fade(strength), Style.ENERGY, 4, 5, j * 3 + s);
			}
		}
		d.over().glow(d.view(0, .30, -1.4), .5 * k, GOLD.fade(.22 * k * on));
		d.lamp(d.view(0, 0, -1.6), 7, GOLD.times(.8 * k * on));
	}

	/** Arrows running along the way the dash will take, and a circle where it ends. */
	private void drawPath(Scene scene, Draw d) {
		Vec3 f = scene.me().ahead();
		Vec3 side = new Vec3(-f.z, 0, f.x);
		Vec3 ground = scene.me().feet().add(0, .04, 0);
		double far = reach();
		for (double at = 1.4; at < far; at += 1.05) {
			double u = clamp(1 - Math.abs(scene.t * 7 % far - at) / 1.8);
			Vec3 tip = add(ground, f, at);
			d.ribbon(List.of(add(add(tip, side, .85), f, -.5), tip, add(add(tip, side, -.85), f, -.5)), w -> .10, w -> GOLD.fade(.35 + u), Style.ENERGY, 3, 2, at, f);
		}
		d.flat(add(ground, f, far), 1.3, FIRE.fade(.8), Style.CIRCLE, 1, scene.t * 1.4, 2);
	}

	/** Lines of light flying past. */
	private static void drawRush(Scene scene, Draw d, double on) {
		Vec3 along = scene.me().look();
		for (int i = 0; i < 16; i++) {
			double h = i / 16.0 * TAU + hash(i) * .4;
			double r = 1.1 + hash(i + 9) * .8;
			double z = -((scene.t * 14 + hash(i + 3) * 6) % 6) - .8;
			d.over().streak(d.view(Math.cos(h) * r, Math.sin(h) * r * .8, z), along, 1.1, .02, (i % 3 == 0 ? WHITE : GOLD).fade(.7 * on));
		}
	}

	private double reach() {
		return dashing ? length : 6 + 4 * gathered;
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (!dashing) {
			String text = Math.round(reach()) + "블록";
			px.centered(PixelFont.NORMAL, text, view.width() / 2 + 1, view.height() / 2 + 27, SHADOW);
			px.centered(PixelFont.NORMAL, text, view.width() / 2, view.height() / 2 + 26, TEXT);
		}
	}
}
