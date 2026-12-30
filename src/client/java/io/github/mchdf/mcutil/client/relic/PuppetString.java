package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 꼭두각시 실: a thread shoots out at a mob and takes the player's view along. For five seconds they see through its
 * eyes, walk it about and strike with its arms, while their own body stands still on threads of its own; then the view
 * flies home and the mob bursts ({@link PuppetBurst}).
 *
 * <p>The mob goes where the plugin moves it. Only its look is the player's at once, so that the view follows the mouse.
 */
final class PuppetString implements Marked, Reins {
	private static final String RELIC = "puppet_string";

	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			PuppetString string = own();
			if (string == null) {
				Say.where(RELIC, "use");
			} else if (string.steers()) {
				Say.what(RELIC, "stop");
			}
		}

		@Override
		public void tick() {
			PuppetString string = own();
			if (string != null && string.steers()) {
				string.steer(Minecraft.getInstance().options);
			}
		}
	};

	static final Light THREAD = Light.of(0xC97BFF, 3);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final Light HAZE = Light.rgb(.16, .02, .30);
	private static final int TEXT = 0xFFE9C8FF;

	/** The view leaves the body this long before the mob is tied. */
	private static final double FLIGHT = .42;
	/** How far before the middle of the mob its eyes are. */
	private static final double FACE = .32;
	/** The threads before the eyes; one snaps with every part of the time. */
	private static final int THREADS = 6;
	private static final double SWING = .32;
	private static final double SLASH = .34;
	/** The plugin takes no blows closer together. */
	private static final double SWING_GAP = .4;
	/** How long to wait for word from the plugin beyond its own times. */
	private static final double PATIENCE = 1.5;
	/** Where threads hold a body: to the side and up, for one .6 wide and 1.95 high. */
	private static final double[][] JOINTS = {{-.34, 1.3}, {.34, 1.3}, {0, 1.95}, {-.14, .5}, {.14, .5}};
	private static final double CEILING = 6.9;

	// The sound is in B minor, as the evoker's spell is that the plugin lets be heard when the mob is tied. A music box runs
	// down in the player's ears: with every thread that snaps its tune and its bass go a step down, and less is left of them.
	// The last note, A sharp, stays open until the mob bursts, on B again.
	private static final int[][] TUNE = {{90, 86, 83}, {88, 85, 82}, {86, 83, 78}, {85, 82}, {83}, {82}};
	private static final int[] GROUND = {47, 46, 45, 43, 42};
	/** When the three beats from one thread to the next fall, as parts of that time: a waltz that limps. */
	private static final double[] WALTZ = {0, .38, .70};
	/** What the mob's arms pluck meanwhile, one string and the other in turn. */
	private static final int[][] STRINGS = {{59, 66}, {58, 64}, {57, 62}, {55, 61}, {54, 59}, {54, 58}};
	/** The thread runs up these notes, and the chord that ties the mob is run down again on the way home. */
	private static final int[] FLYING = {59, 62, 66, 71, 74, 78};
	private static final int[] KNOT = {59, 62, 66, 70};
	/** A snap is heard this long after its start. */
	private static final double SNAPPING = .1;
	/** So many struck mobs at most are heard at a time. */
	private static final int VOICES = 2;

	private final int puppet;
	private final String name;
	private final double hold;
	private final double home;
	private final PuppetArm arm;

	/** Seconds since the mob was tied, less than 0 while the thread and the view are on their way. */
	private double t;
	private boolean begun;
	private boolean tied;
	/** Whether the player has already steered it. */
	private boolean steered;
	private double late;
	/** Seconds since the threads let go, less than 0 while they hold. */
	private double out = -1;
	/** The puppet's look, counted as in {@link Body}. */
	private double yaw;
	private double pitch;
	private double sinceSwing = 9;
	private final List<Integer> struck = new ArrayList<>();
	/** The puppet, or where it last was. */
	private @Nullable Body mob;
	private double walked;
	/** The thread that has snapped last, as far as it has been heard. */
	private int snapped = -1;
	private int blows;
	private boolean homeward;
	private @Nullable Voice air;

	private PuppetString(Wire.RelicFx use) {
		puppet = use.mobs().getFirst();
		t = -use.n().get(0);
		hold = use.n().get(1);
		home = use.n().get(2);
		Entity entity = Minecraft.getInstance().level.getEntity(puppet);
		String told = use.text() == null ? "" : use.text();
		name = told.isEmpty() && entity != null ? entity.getType().getDescription().getString() : told;
		arm = PuppetArm.of(entity);
	}

	static void init() {
		Hud.hide(VanillaHudElements.CROSSHAIR, () -> own() != null);
	}

	private static @Nullable PuppetString own() {
		Minecraft client = Minecraft.getInstance();
		return client.player == null ? null : Effects.find(PuppetString.class, client.player.getId());
	}

	static void hear(Wire.RelicFx message) {
		if (message.act().equals("use")) {
			Effects.start(new PuppetString(message), message.who());
			return;
		}
		if (message.act().equals("burst")) {
			List<Double> n = message.n();
			Effects.start(new PuppetBurst(new Vec3(n.get(0), n.get(1), n.get(2)), message.mobs()), message.who());
			return;
		}
		PuppetString string = Effects.find(PuppetString.class, message.who());
		if (string == null) {
			return;
		}
		switch (message.act()) {
			case "tie" -> string.tied = true;
			case "swing" -> string.struck.addAll(message.mobs());
			case "out", "end" -> string.letGo();
			default -> {
			}
		}
	}

	/** Sends the view home, from wherever on its way it is. */
	private void letGo() {
		if (out < 0) {
			out = home * (1 - flown());
		}
	}

	// ---- steering ----

	@Override
	public boolean holds() {
		return true;
	}

	private boolean steers() {
		return tied && out < 0;
	}

	@Override
	public void turn(double right, double down) {
		if (steers()) {
			yaw += right * RAD;
			pitch = clamp(pitch - down * RAD, -Math.PI / 2, Math.PI / 2);
		}
	}

	@Override
	public void attack() {
		if (steers() && sinceSwing >= SWING_GAP) {
			sinceSwing = 0;
			soundSwing();
			Say.what(RELIC, "hit");
		}
	}

	private void steer(Options keys) {
		Say.what(RELIC, "steer", yaw / RAD - 180, -pitch / RAD, pull(keys.keyUp, keys.keyDown), pull(keys.keyLeft, keys.keyRight),
				keys.keyJump.isDown() ? 1 : 0);
	}

	private static double pull(KeyMapping one, KeyMapping other) {
		return (one.isDown() ? 1 : 0) - (other.isDown() ? 1 : 0);
	}

	// ---- the way of the view ----

	@Override
	public boolean step(Scene scene, double dt) {
		Body me = scene.me();
		boolean first = !begun;
		if (first) {
			begun = true;
			scene.call(RELIC, THREAD);
			scene.shake(.3);
			yaw = me.yaw();
			pitch = 0;
		}
		Body now = scene.body(puppet);
		if (now != null) {
			walked += mob == null ? 0 : now.feet().subtract(mob.feet()).horizontalDistance();
			mob = now;
		}
		if (mob == null || scene.gone()) {
			letGo();
			silence(scene);
			return false;
		}
		if (first) {
			soundThrow(scene);
		}
		sinceSwing += dt;
		strike(scene);
		if (out >= 0) {
			if (!homeward) {
				homeward = true;
				soundHome(scene);
			}
			out += dt;
		} else {
			goOn(scene, dt);
		}
		if (out >= (away() ? home : 0)) {
			return false;
		}
		if (scene.own()) {
			see(scene, me);
		}
		return true;
	}

	/** Moves the time on, which waits at its two ends for the plugin. */
	private void goOn(Scene scene, double dt) {
		double next = t + dt;
		double end = tied ? hold : 0;
		late = next > end ? late + dt : 0;
		t = Math.min(next, end);
		if (tied && !steered) {
			steered = true;
			t = Math.max(t, 0);
			scene.wave(mob.floor(), 5, THREAD).bend(.06);
			soundTie(scene);
		}
		int gone = Math.min(THREADS - 1, (int) (t / hold * THREADS));
		if (tied && scene.own() && gone > snapped) {
			snapped = gone;
			soundSnap(scene);
		}
		if (late > PATIENCE) {
			letGo();
		}
	}

	private void strike(Scene scene) {
		int heard = 0;
		for (int id : struck) {
			Body other = scene.body(id);
			if (other != null) {
				Blows.strike(scene, other, THREAD, Maths.unit(other.feet().subtract(mob.feet())));
				scene.shake(.5);
				soundStruck(scene, other, heard++);
			}
		}
		struck.clear();
	}

	/** Whether the view has left the player's own eyes. */
	private boolean away() {
		return t > -FLIGHT;
	}

	/** How much of the way to the mob, or back from it, is done. */
	private double flown() {
		return out >= 0 ? ease(out / home) : ease(ramp(t, -FLIGHT, 0));
	}

	/** Puts the camera where the view is now. With 흔들림 제거 it never flies: it goes dark, and opens again on the other side. */
	private void see(Scene scene, Body me) {
		scene.fov = 70;
		scene.roll = 0;
		if (!away()) {
			return;
		}
		double k = flown();
		boolean calm = Settings.calm();
		Vec3 ahead = Maths.look(yaw, 0);
		Vec3 eyes = add(mob.eye(), ahead, FACE);
		if (out >= 0) {
			if (calm && k <= .5) {
				look(scene, eyes, yaw, pitch);
			} else if (!calm) {
				double turn = Math.IEEEremainder(me.yaw() - yaw, 2 * Math.PI);
				look(scene, mix(eyes, me.eye(), k), yaw + turn * k, lerp(pitch, me.pitch(), k));
				scene.fov = 78 + Math.sin(k * Math.PI) * 40;
				scene.roll = -Math.sin(k * Math.PI) * .3;
			}
		} else if (t < 0) {
			if (calm && k > .5) {
				look(scene, eyes, yaw, 0);
			} else if (!calm) {
				look(scene, mix(me.eye(), add(eyes, ahead, -.5 * (1 - k)), k), yaw, me.pitch() * (1 - k));
				scene.fov = 70 + Math.sin(k * Math.PI) * 45;
				scene.roll = Math.sin(k * Math.PI) * .25;
			}
		} else {
			look(scene, calm ? eyes : eyes.add(0, Math.sin(walked * 2.5) * .03, 0), yaw, pitch);
			scene.fov = 78;
			scene.roll = Math.sin(scene.t * 1.7) * .02;
		}
	}

	/** Bodies the view is about to be inside of are left out. */
	private void look(Scene scene, Vec3 at, double yaw, double pitch) {
		scene.seeFrom(at, yaw, pitch);
		for (Body body : List.of(scene.me(), mob)) {
			if (body.eye().distanceTo(at) < .6 + body.width()) {
				scene.hide(body.id());
			}
		}
	}

	// ---- what it sounds like ----

	/** A string is plucked and pulled up while the thread flies; it winds round the mob, and air rushes past on the way in. */
	private void soundThrow(Scene scene) {
		Vec3 from = scene.me().eye();
		scene.sound(from, Clip.CAST, .45, 1.1);
		scene.sound(from, Clip.BOW, .35, 1.3);
		scene.sound(from, Clip.GUITAR, .45, Clip.GUITAR.pitch(54)).glide(Clip.GUITAR.pitch(66), .33);
		for (int i = 0; i < FLYING.length; i++) {
			int note = FLYING[i];
			whileHeld(scene, t + i * .05, () -> scene.sound(from, Clip.BANJO, .30, Clip.BANJO.pitch(note)));
		}
		whileHeld(scene, -FLIGHT - .08, () -> scene.sound(mob.chest(), Clip.LEASH, .9, 1.2));
		whileHeld(scene, -FLIGHT, () -> {
			scene.sound(mob.chest(), Clip.BASS, .45, Clip.BASS.pitch(42));
			if (scene.own()) {
				air = Sounds.inside(Clip.INHALE, .55, Clip.INHALING / FLIGHT);
			}
		});
	}

	/** The mob hangs on the threads: a crooked chord, and the other two beats of its waltz. The plugin's spell swells over it. */
	private void soundTie(Scene scene) {
		scene.sound(mob.chest(), Clip.DIDGERIDOO, .45, Clip.DIDGERIDOO.pitch(35));
		for (int i = 0; i < KNOT.length; i++) {
			int note = KNOT[i];
			whileHeld(scene, t + i * .02, () -> scene.sound(mob.chest(), Clip.HARP, .36, Clip.HARP.pitch(note)));
		}
		for (int i = 1; i < WALTZ.length; i++) {
			int high = KNOT[KNOT.length - i];
			whileHeld(scene, t + WALTZ[i] * hold / THREADS, () -> {
				scene.sound(mob.chest(), Clip.HARP, .22, Clip.HARP.pitch(62));
				scene.sound(mob.chest(), Clip.HARP, .22, Clip.HARP.pitch(high));
			});
		}
	}

	/** A thread before the eyes has snapped: the music box plays on up to the next one. */
	private void soundSnap(Scene scene) {
		if (snapped == 0) {
			Sounds.inside(Clip.SNAP, .6, 1.6);
		}
		if (snapped < GROUND.length) {
			Sounds.inside(Clip.BASS, .40 - .05 * snapped, Clip.BASS.pitch(GROUND[snapped]));
			double pitch = 1.5 - .1 * snapped;
			whileHeld(scene, t + hold / THREADS - SNAPPING, () -> Sounds.inside(Clip.SNAP, .7, pitch));
		}
		int[] tune = TUNE[snapped];
		Sounds.inside(Clip.GLOCKENSPIEL, .80, Clip.GLOCKENSPIEL.pitch(tune[0]));
		// A little out of tune, as an old music box is.
		Sounds.inside(Clip.CHIME, .45, Clip.CHIME.pitch(tune[0] + .15));
		for (int i = 1; i < tune.length; i++) {
			int note = tune[i];
			whileHeld(scene, t + WALTZ[i] * hold / THREADS, () -> Sounds.inside(Clip.GLOCKENSPIEL, .42, Clip.GLOCKENSPIEL.pitch(note)));
		}
	}

	/** The player pulls at the mob's arms: a string and the creak of wood, under the plugin's sweep. */
	private void soundSwing() {
		int[] strings = STRINGS[Math.max(0, snapped)];
		Sounds.inside(Clip.GUITAR, .60, Clip.GUITAR.pitch(strings[blows % 2]));
		Sounds.inside(Clip.WOOD, .50, .7 + .08 * (blows++ % 3));
	}

	/** The mob's arms are hollow. */
	private void soundStruck(Scene scene, Body other, int before) {
		if (before == 0) {
			scene.sound(other.chest(), Clip.KICK, .32, .85);
		}
		if (before < VOICES) {
			scene.sound(other.chest(), Clip.DICE, .6, .6 + .15 * before);
		}
	}

	/** The way in, backwards: the chord runs down and the string is let down, both from where the player's body stands. */
	private void soundHome(Scene scene) {
		silence(scene);
		double left = home - out;
		if (left < .25) {
			return;
		}
		Vec3 at = scene.me().chest();
		if (scene.own()) {
			air = Sounds.inside(Clip.INHALE, .50, clamp(Clip.INHALING / left, .5, 2));
		}
		scene.sound(at, Clip.GUITAR, .45, Clip.GUITAR.pitch(66)).glide(Clip.GUITAR.pitch(54), left);
		for (int i = 0; i < KNOT.length; i++) {
			int note = KNOT[KNOT.length - 1 - i];
			scene.cue(i * left / KNOT.length, () -> scene.sound(at, Clip.HARP, .34, Clip.HARP.pitch(note)));
		}
	}

	private void silence(Scene scene) {
		scene.mute();
		if (air != null) {
			air.fade();
		}
	}

	/** When {@link #t} has come to this second, unless the threads have let go by then. */
	private void whileHeld(Scene scene, double second, Runnable what) {
		scene.cue(second - t, () -> {
			if (out < 0) {
				what.run();
			}
		});
	}

	// ---- drawing ----

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (mob == null) {
			return;
		}
		if (t < 0) {
			drawThrow(scene, d);
		}
		if (t >= 0 || !scene.own()) {
			drawBodies(scene, d);
		}
		if (scene.own() && away()) {
			colour(post);
		}
		if (scene.own() && t >= 0 && out < 0) {
			drawThreads(scene, d);
			drawSlash(d);
			arm.draw(d, clamp(sinceSwing / SWING) % 1);
		}
	}

	/** The thread shoots out, wriggling, and then holds the mob from above. */
	private void drawThrow(Scene scene, Draw d) {
		double u = ramp(t, -.75, -FLIGHT);
		Vec3 from = d.view(-.2, -.3, -.6);
		List<Vec3> points = new ArrayList<>(21);
		for (int i = 0; i <= 20; i++) {
			double k = i / 20.0 * u;
			points.add(mix(from, mob.chest(), k).add(Math.sin(k * 20 + scene.t * 30) * .05 * (1 - u), Math.cos(k * 17 + scene.t * 26) * .05, 0));
		}
		d.ribbon(points, .035, THREAD, Style.ENERGY, 9, 12, 0);
		double near = clamp(1 - flown() * 1.6);
		if (u >= 1 && near > 0 && scene.own()) {
			d.aura(puppet, THREAD.fade(.7 * near), .3, .5);
			hang(scene, d, mob, .8 * near);
		}
	}

	/** The player's own body hangs on threads too, and whoever stands by sees both of them. */
	private void drawBodies(Scene scene, Draw d) {
		Body me = scene.me();
		boolean own = scene.own();
		if (own && Settings.calm() && out >= 0 && flown() > .5) {
			return;
		}
		if (t >= 0) {
			hang(scene, d, me, .8);
			d.lamp(me.feet().add(0, 1.5, 0), 4, THREAD.times(.4));
			d.aura(me.id(), THREAD.fade(.2), 0, .6);
		}
		if (!own) {
			double there = ramp(t, -FLIGHT, 0) * (out < 0 ? 1 : 1 - clamp(out / home));
			d.aura(puppet, THREAD.fade(.5 * there), .2, .5);
			hang(scene, d, mob, .8 * there);
		}
	}

	private static void hang(Scene scene, Draw d, Body body, double there) {
		Vec3 right = new Vec3(Math.cos(body.yaw()), 0, Math.sin(body.yaw()));
		for (int i = 0; i < JOINTS.length; i++) {
			double side = JOINTS[i][0] * body.width() / .6;
			Vec3 low = add(body.feet(), right, side).add(0, JOINTS[i][1] * body.height() / 1.95, 0);
			Vec3 high = add(body.feet(), right, side * 1.6).add(0, CEILING, 0);
			d.ribbon(List.of(low, mix(low, high, .5).add(Math.sin(scene.t * 3 + i) * .05, 0, 0), high), .016, THREAD.fade(there), Style.ENERGY, 12, 8, i);
			d.glow(low, .12, THREAD.fade(there));
		}
		d.flat(body.feet().add(0, CEILING + .05, 0), 1.3, THREAD.fade(there), Style.CIRCLE, 1, scene.t, 3);
	}

	private void colour(Post post) {
		double k = flown();
		double rush = Math.sin(k * Math.PI);
		if (Settings.calm() && (t < 0 || out >= 0)) {
			post.cut(clamp(1.35 * rush));
			if (t < 0 == k > .5) {
				post.tint(.92, .70, 1.12, .8);
				post.vignette(HAZE, .85);
			}
			return;
		}
		if (t < 0) {
			post.tint(.9, .66, 1.2, k);
			post.speed(1.6 * rush);
			post.chroma(.03 * k);
			return;
		}
		post.tint(.92, .70, 1.12, .8);
		post.vignette(HAZE, .85);
		post.speed(out < 0 ? 0 : 1.5 * rush);
		post.chroma(out < 0 ? .003 : .003 + .03 * rush);
	}

	/** Six threads run down past the eyes; one snaps with every part of the time that passes. */
	private void drawThreads(Scene scene, Draw d) {
		double left = hold - t;
		for (int i = 0; i < THREADS; i++) {
			double gone = clamp((THREADS - i) * hold / THREADS - left);
			double a = (i / (THREADS - 1.0) - .5) * 2;
			Vec3 high = d.view(a * 1.5, 1.05, -1.1);
			Vec3 low = d.view(a * .55, -.62 + Math.abs(a) * .1, -1);
			if (gone <= 0) {
				d.over().ribbon(List.of(high, add(mix(high, low, .5), d.right(), Math.sin(scene.t * 4 + i * 2) * .02), low), .0075, THREAD.fade(.8),
						Style.ENERGY, 12, 8, i);
			} else if (gone < .5) {
				Vec3 end = mix(low, high, .5 + gone);
				Light c = WHITE.fade(1 - gone * 2);
				d.over().ribbon(List.of(high, add(mix(high, end, .5), d.right(), Math.sin(gone * 60) * .06), end), .008, c, Style.ENERGY, 12, 8, i);
				d.over().glow(end, .10, c);
			}
		}
	}

	private void drawSlash(Draw d) {
		double u = sinceSwing / SLASH;
		if (u >= 1) {
			return;
		}
		List<Vec3> points = new ArrayList<>(19);
		for (int i = 0; i <= 18; i++) {
			double k = i / 18.0;
			double h = lerp(-.45, 1.05, k) * 1.9;
			points.add(d.view(Math.cos(h + .3) * 1.2, Math.sin(h - .45) * .62 - .05, -1.55 - .35 * Math.sin(k * Math.PI)));
		}
		double q = Maths.out3(u * 2.2);
		d.over().ribbon(points, k -> k < q ? .24 * Math.sin(clamp(k / Math.max(.05, q)) * Math.PI * .92 + .1) : 0,
				k -> THREAD.fade((1 - u) * 1.4 * clamp(k * 1.4)), Style.SWEEP, 7, u, 3);
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (t < 0 || out >= 0) {
			return;
		}
		int x = view.width() / 2;
		int y = view.height() / 2;
		String text = name + "의 눈 · " + (int) Math.ceil(hold - t) + "초";
		px.centered(PixelFont.NORMAL, text, x + 1, y + 45, Colors.INK);
		px.centered(PixelFont.NORMAL, text, x, y + 44, TEXT);
		px.fill(x - 4, y, 9, 1, TEXT);
		px.fill(x, y - 4, 1, 9, TEXT);
	}
}
