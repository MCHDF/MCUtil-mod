package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import com.mojang.blaze3d.platform.Window;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 피의 붓: while the key is held the mouse moves a brush over the view, which stands still, and leaves blood in the
 * air. A ring binds the mobs it goes round, a line cuts those along it, a zigzag calls lightning on them.
 *
 * <p>The mouse belongs to the brush from the press on, but nothing shows before the plugin's {@code aim}: it may
 * refuse. What was painted is sent as directions from the eyes, and {@code draw} brings it back for everybody.
 */
final class BloodBrush implements Marked, Reins {
	private static final String RELIC = "blood_brush";

	/** The plugin puts the brush away after 4 seconds; the stroke has to be there before. */
	private static final double LONGEST = 3.7;
	/** How long to wait for the plugin's answer to the stroke. */
	private static final double PATIENCE = 1.5;
	private static final Light INK = Light.of(0xFF1022, 3.2);
	private static final Light BLOOD = Light.rgb(.9, .01, .03);
	private static final int TEXT = 0xFFFF8A86;
	/** The design's eye sees 70 degrees; this is the height of its view one block away. */
	private static final double DESIGN = 2 * Math.tan(35 * RAD);
	/** How far before the eyes the brush paints. */
	private static final double NEAR = 1.2;
	private static final double BOUND = 2.6;
	private static final double ZAP = .6;
	/** From the stroke to the blow of a cut and of the lightning. */
	private static final double BLOW = .1;

	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Effects.start(new BloodBrush(true), Minecraft.getInstance().player.getId());
			Say.what(RELIC, "aim");
		}

		@Override
		public void hold(double seconds) {
			if (seconds > LONGEST) {
				finish();
			}
		}

		@Override
		public void release(double seconds) {
			finish();
		}

		@Override
		public void cancel() {
			BloodBrush brush = own();
			if (brush != null && brush.painting) {
				brush.painting = false;
				Say.what(RELIC, "cancel");
			}
		}

		private void finish() {
			BloodBrush brush = own();
			if (brush != null && brush.painting) {
				brush.finish();
			}
		}
	};

	/** The stroke as the plugin has taken it, in the world. */
	private record Painted(Stroke.Shape shape, Vec3 eye, Vec3 ahead, List<Vec3> ways) {
		/** The stroke seen from the eyes, so far away from them. */
		List<Vec3> at(double distance) {
			List<Vec3> points = new ArrayList<>(ways.size());
			for (Vec3 way : ways) {
				points.add(add(eye, way, distance / way.dot(ahead)));
			}
			return points;
		}
	}

	/** Lightning that struck here at this moment. It stays where it is, even if nothing is left of the mob. */
	private record Bolt(Vec3 at, double since) {
	}

	private final Stroke stroke = new Stroke();
	/** Where the brush is on the view, counted like the stroke. */
	private double x;
	private double y;
	private boolean painting;
	/** The plugin has let the brush be used. */
	private boolean granted;
	private boolean refused;
	private boolean called;
	/** Seconds left to wait for {@code draw}. */
	private double waiting;
	private @Nullable Painted painted;
	/** The painted stroke's age, less than 0 until it is first moved on. */
	private double age = -1;
	private List<Integer> touched = List.of();
	/** Seconds each mob stays bound. */
	private final Map<Integer, Double> bound = new HashMap<>();
	private final List<Bolt> bolts = new ArrayList<>();
	/** How far the world has sunk into blood, 0 to 1. */
	private double sunk;
	/** Where the brush was in the last picture, for the drops that fall from it. */
	private Vec3 tip = Vec3.ZERO;

	private BloodBrush(boolean painting) {
		this.painting = painting;
		stroke.to(0, 0);
	}

	static void init() {
		Hud.hide(VanillaHudElements.CROSSHAIR, () -> {
			BloodBrush brush = own();
			return brush != null && brush.sunk > .3;
		});
	}

	private static @Nullable BloodBrush own() {
		Minecraft client = Minecraft.getInstance();
		return client.player == null ? null : Effects.find(BloodBrush.class, client.player.getId());
	}

	static void hear(Wire.RelicFx message) {
		BloodBrush brush = Effects.find(BloodBrush.class, message.who());
		switch (message.act()) {
			case "aim" -> {
				if (brush == null || !brush.painting) {
					brush = Effects.start(new BloodBrush(false), message.who());
				}
				brush.granted = true;
			}
			case "draw" -> {
				if (brush == null) {
					brush = Effects.start(new BloodBrush(false), message.who());
				}
				brush.paint(message.n(), message.mobs());
			}
			case "no" -> {
				if (brush != null && brush.painted == null) {
					brush.refused = true;
				}
			}
			case "end" -> {
				if (brush != null) {
					brush.putAway();
				}
			}
			default -> {
			}
		}
	}

	// ---- painting ----

	@Override
	public boolean holds() {
		return painting;
	}

	/** The brush goes as far over the view as the crosshair would have gone over the world. */
	@Override
	public void turn(double right, double down) {
		Window window = Minecraft.getInstance().getWindow();
		double wide = (double) window.getWidth() / window.getHeight() / 2 - .02;
		double view = view();
		x = clamp(x + right * RAD / view, -wide, wide);
		y = clamp(y - down * RAD / view, -.48, .48);
		stroke.to(x, y);
	}

	/** The height of the player's view one block away. */
	private static double view() {
		Minecraft client = Minecraft.getInstance();
		return client.options.getCameraType().isFirstPerson() ? 2 * Math.tan(client.options.fov().get() * RAD / 2) : DESIGN;
	}

	private void finish() {
		painting = false;
		Stroke.Shape shape = stroke.shape();
		if (shape == null) {
			Say.what(RELIC, "cancel");
			return;
		}
		waiting = PATIENCE;
		Body me = Body.of(Minecraft.getInstance().player);
		Vec3 right = new Vec3(Math.cos(me.yaw()), 0, Math.sin(me.yaw()));
		Vec3 up = right.cross(me.look());
		double view = view();
		List<Stroke.Point> points = stroke.even();
		double[] n = new double[1 + 3 * points.size()];
		n[0] = shape.ordinal();
		for (int i = 0; i < points.size(); i++) {
			Vec3 way = unit(add(add(me.look(), right, points.get(i).x() * view), up, points.get(i).y() * view));
			n[1 + 3 * i] = way.x;
			n[2 + 3 * i] = way.y;
			n[3 + 3 * i] = way.z;
		}
		Say.what(RELIC, "draw", n);
	}

	private void putAway() {
		painting = false;
		waiting = 0;
	}

	private void paint(List<Double> n, List<Integer> mobs) {
		putAway();
		granted = true;
		List<Vec3> ways = new ArrayList<>();
		Vec3 ahead = Vec3.ZERO;
		for (int i = 4; i + 2 < n.size(); i += 3) {
			Vec3 way = new Vec3(n.get(i), n.get(i + 1), n.get(i + 2));
			ways.add(way);
			ahead = ahead.add(way);
		}
		painted = new Painted(Stroke.Shape.values()[n.getFirst().intValue()], new Vec3(n.get(1), n.get(2), n.get(3)), unit(ahead), ways);
		touched = mobs;
	}

	// ---- what comes of it ----

	@Override
	public boolean step(Scene scene, double dt) {
		if (refused || scene.gone()) {
			return false;
		}
		if (granted && !called) {
			called = true;
			scene.call(RELIC, INK);
		}
		waiting = Math.max(0, waiting - dt);
		sunk = clamp(sunk + dt * (painting && granted ? 5 : -4));
		if (granted && painting && stroke.points().size() > 2 && chance(42, dt)) {
			scene.burst(tip, 1, Burst.of(INK).speed(.5).life(.6).size(.010).gravity(1.4));
		}
		bolts.removeIf(bolt -> scene.t - bolt.since > ZAP);
		if (painted != null) {
			if (age < 0) {
				age = 0;
				cast(scene);
			}
			age += dt;
		}
		bound.replaceAll((id, left) -> Math.min(left, freed(id) ? .3 : BOUND) - dt);
		bound.values().removeIf(left -> left <= 0);
		return painting || waiting > 0 || sunk > 0 || painted != null && age < 1 || !bound.isEmpty() || !bolts.isEmpty();
	}

	/** Whether a bound mob has its will back; a boss does long before the others. */
	private boolean freed(int id) {
		return age > .5 && Minecraft.getInstance().level.getEntity(id) instanceof Mob mob && !mob.isNoAi();
	}

	private void cast(Scene scene) {
		scene.shake(painted.shape == Stroke.Shape.RING ? .4 : .8);
		for (int id : touched) {
			Body mob = scene.body(id);
			if (mob == null) {
				continue;
			}
			switch (painted.shape) {
				case RING -> {
					bound.put(id, BOUND);
					Blows.strike(scene, mob, INK, null);
				}
				case CUT -> scene.later(BLOW, () -> Blows.strike(scene, now(scene, mob), INK, painted.ahead));
				case BOLT -> scene.later(BLOW, () -> {
					Body struck = now(scene, mob);
					Blows.strike(scene, struck, INK, null);
					bolts.add(new Bolt(struck.feet(), scene.t));
					scene.wave(struck.floor(), 2.4, INK).bend(.05).crack(1.8);
				});
			}
		}
	}

	/** Where the mob is by now, or was before the blow killed it. */
	private static Body now(Scene scene, Body mob) {
		Body now = scene.body(mob.id());
		return now == null ? mob : now;
	}

	// ---- drawing ----

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		post.slow(sunk);
		post.tint(1.05, .62, .66, .75 * sunk);
		post.vignette(Light.rgb(.12, 0, .01), .8 * sunk);
		post.grey(.35 * sunk);
		if (painted == null && granted && (painting || waiting > 0)) {
			List<Vec3> points = new ArrayList<>(stroke.points().size());
			for (Stroke.Point point : stroke.points()) {
				points.add(d.view(point.x() * DESIGN * NEAR, point.y() * DESIGN * NEAR, -NEAR));
			}
			tip = points.getLast();
			drawStroke(d, points, .032, 1);
			if (painting) {
				d.over().glow(tip, .12, INK);
			}
		}
		if (painted != null && age >= 0) {
			switch (painted.shape) {
				case RING -> drawStroke(d, painted.at(NEAR + age * 14), .032 * (1 + age * 11), 1 - age * 1.8);
				case CUT -> drawCut(d, post);
				case BOLT -> {
					drawStroke(d, painted.at(NEAR), .034 * (1 + age * 2), 1 - age * 3.2);
					post.flash(Light.rgb(.7, .03, .06), age > .08 && age < .3 ? .14 : 0);
				}
			}
		}
		bound.forEach((id, left) -> drawBonds(scene, d, id, Math.min(1, left * 3)));
		bolts.forEach(bolt -> drawLightning(scene, d, bolt));
	}

	private static void drawStroke(Draw d, List<Vec3> points, double wide, double there) {
		if (points.size() < 3 || there <= 0) {
			return;
		}
		d.over().ribbon(points, u -> wide * 2.6 * (.5 + .5 * noise(u * 9)) * Math.min(1, u * 14 + .2) * Math.min(1, (1 - u) * 9 + .25),
				u -> BLOOD.fade(.82 * there), Style.INK, 26, 0, 4);
		d.over().ribbon(points, u -> wide * .42 * Math.min(1, u * 14 + .2), u -> INK.fade(.8 * there), Style.ENERGY, 8, 5, 1);
	}

	/** The line flies out into the room, growing with the distance. */
	private void drawCut(Draw d, Post post) {
		if (age >= 1) {
			return;
		}
		double z = NEAR + out3(age * 1.6) * 13;
		List<Vec3> points = painted.at(z);
		d.ribbon(points, u -> .10 * z * .30 * (.4 + Math.sin(u * Math.PI)), u -> INK.fade(1.3 * (1 - age)), Style.ENERGY, 9, 9, 2);
		d.ribbon(points, u -> .5 * z * .16 * Math.sin(u * Math.PI), u -> INK.fade(.8 * (1 - age)), Style.MIST, 0, 0, 3);
		d.lamp(points.get(points.size() / 2), 8, INK.times(.8 * (1 - age)));
		post.flash(Light.rgb(1, .02, .05), age < .12 ? .35 * (1 - age * 8) : 0);
	}

	/** Three bands of blood circle a bound mob, over a ring on the ground. */
	private static void drawBonds(Scene scene, Draw d, int id, double there) {
		Body mob = scene.body(id);
		if (mob == null) {
			return;
		}
		double r = mob.width() / 2 + .32;
		double tall = mob.height() / 1.95;
		for (int j = 0; j < 3; j++) {
			List<Vec3> points = new ArrayList<>(25);
			for (int i = 0; i <= 24; i++) {
				double h = i / 24.0 * TAU + scene.t * (j % 2 == 0 ? -3 : 3) + j;
				points.add(mob.feet().add(Math.cos(h) * (r + .05 * Math.sin(h * 3)), (.45 + j * .5) * tall + Math.sin(h + j) * .16, Math.sin(h) * r));
			}
			d.ribbon(points, .055, INK.fade(.95 * there), Style.ENERGY, 9, 6, j);
		}
		d.flat(mob.feet().add(0, .04, 0), r + .53, INK.fade(.9 * there), Style.CIRCLE, 1, -scene.t * 2, 1);
		d.lamp(mob.feet().add(0, 1, 0), 3, INK.times(.5 * there));
		d.wash(id, Light.rgb(.8, .01, .03).fade(.25 * there));
	}

	private static void drawLightning(Scene scene, Draw d, Bolt bolt) {
		double left = ZAP - (scene.t - bolt.since);
		Vec3 at = bolt.at;
		d.bolt(at.add(.6, 7, -.4), at, at.x * 7 + Math.floor(scene.t * 24), .09 * left + .02, INK.fade(left * 2), 5, .13);
		d.lamp(at.add(0, 2, 0), 9, INK.times(left * 1.6));
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (painted != null && age < .8) {
			int middle = view.width() / 2;
			int line = view.height() / 2 + 44;
			px.centered(PixelFont.NORMAL, painted.shape.label, middle + 1, line + 1, Colors.INK);
			px.centered(PixelFont.NORMAL, painted.shape.label, middle, line, TEXT);
		}
	}
}
