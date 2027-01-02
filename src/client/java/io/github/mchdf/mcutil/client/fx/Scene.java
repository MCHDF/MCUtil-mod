package io.github.mchdf.mcutil.client.fx;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** The world of one effect: its time, whom it belongs to, its sparks and waves, and what it does to the view. */
public final class Scene {
	private static final int MAX_SPARKS = 900;
	private static final double CALL = 1.1;
	private static final double SWING = .34;

	private record Later(double when, Runnable what) {
	}

	private record Call(String icon, Light c, double began) {
	}

	private record Swing(Light c, double wide, boolean flipped, double began) {
	}

	/** Seconds since the effect began. */
	public double t;
	/** The view's width as in the design: 70 is usual, 98 a dash. A third of the difference is shown. */
	public double fov = 70;
	/** The view's tilt in radians, positive to the left. A fifth of it is shown. */
	public double roll;
	/** Whether sparks and swings stand still in the air. */
	public boolean stopped;
	Eye.@Nullable Elsewhere elsewhere;
	/** Seconds that are still to be caught up on in this very picture, after a hitch of the game. */
	double behind;
	private final int who;
	private final ArrayDeque<Spark> sparks = new ArrayDeque<>();
	private final List<Wave> waves = new ArrayList<>();
	private final List<Later> due = new ArrayList<>();
	private final List<Voice> voices = new ArrayList<>();
	private Body me;
	private boolean own;
	private @Nullable Call call;
	private @Nullable Swing swing;
	private @Nullable Object blow;
	private boolean struck;

	Scene(int who, Body me) {
		this.who = who;
		this.me = me;
		blow = blow();
	}

	// ---- who and where ----

	/** Whoever the effect belongs to, or where they last were if they are gone. */
	public Body me() {
		return me;
	}

	/** Whether they have left, died or are out of sight; an effect that waits for word from the server ends then. */
	public boolean gone() {
		return body(who) == null;
	}

	/** Whether the player sees the world through the eyes this effect belongs to. */
	public boolean own() {
		return own;
	}

	/** A mob or player by its id, or null if it is no longer there. */
	public @Nullable Body body(int id) {
		Minecraft client = Minecraft.getInstance();
		Entity entity = client.level == null ? null : client.level.getEntity(id);
		return entity == null ? null : Body.of(entity, partial(client, entity));
	}

	/** Which way somebody's body is turned, wherever they look; it counts as {@link Body#yaw}. */
	public double turn(Body of) {
		Minecraft client = Minecraft.getInstance();
		return client.level != null && client.level.getEntity(of.id()) instanceof LivingEntity living
				? (Mth.rotLerp(partial(client, living), living.yBodyRotO, living.yBodyRot) + 180) * Maths.RAD : of.yaw();
	}

	/** Whether whoever the effect belongs to has just raised their weapon for another blow. */
	public boolean struck() {
		return struck;
	}

	/** The blow of theirs that is going on, another one every time. */
	private @Nullable Object blow() {
		Minecraft client = Minecraft.getInstance();
		return client.level != null && client.level.getEntity(who) instanceof LivingEntity living ? living.getCurrentSwing() : null;
	}

	private static float partial(Minecraft client, Entity entity) {
		var camera = client.gameRenderer.mainCamera();
		return entity == camera.entity() ? camera.getCameraEntityPartialTicks(client.getDeltaTracker())
				: client.getDeltaTracker().getGameTimeDeltaPartialTick(!client.level.tickRateManager().isEntityFrozen(entity));
	}

	// ---- what it can do ----

	/** {@code n} sparks from a place. */
	public void burst(Vec3 at, int n, Burst how) {
		double floor = how.falls() ? Ground.below(at) : Double.NEGATIVE_INFINITY;
		for (int i = 0; i < n; i++) {
			sparks.add(how.spark(at, floor));
		}
		while (sparks.size() > MAX_SPARKS) {
			sparks.removeFirst();
		}
	}

	/** A ring of light racing outwards to this radius. The wave given back can be made to bend, crack or stand upright. */
	public Wave wave(Vec3 at, double radius, Light c) {
		Wave wave = new Wave(at, radius, c);
		waves.add(wave);
		return wave;
	}

	/** Lets the view tremble: .3 for something noticeable, 1 for the strongest there is. It calms down by itself. */
	public void shake(double strength) {
		if (own) {
			Eye.shake(strength);
		}
	}

	/** The relic itself rises before the eyes and bursts into light. {@code relic} is its id. */
	public void call(String relic, Light c) {
		call = new Call("mcutil:textures/relic/" + relic + ".png", c, t);
	}

	/** The edge of a blade leaves an arc of light before the eyes, from the right and from the left in turn. */
	public void swing(Light c, double wide) {
		swing = new Swing(c, wide, swing != null && !swing.flipped, t);
	}

	/** Plays a sound from a place, {@code volume} from 0 to 1 and {@code pitch} from .5 to 2. It outlasts the effect, unless {@link #hush} breaks it off. */
	public Voice sound(Vec3 at, Clip clip, double volume, double pitch) {
		Voice voice = Sounds.at(at, clip, volume, pitch);
		voices.add(voice);
		return voice;
	}

	/** Breaks off whatever sound of this effect is still to be heard, in this very moment. */
	public void hush() {
		voices.forEach(Voice::hush);
		voices.clear();
	}

	/** Lets whatever sound of this effect is still to be heard die away quickly. */
	public void mute() {
		voices.forEach(Voice::fade);
		voices.clear();
	}

	/** Does something after so many seconds, unless the effect has ended by then. */
	public void later(double seconds, Runnable what) {
		due.add(new Later(t + seconds, what));
	}

	/**
	 * {@link #later} for a sound. It is left out if the game stands still over it, or everything missed would be heard at
	 * once afterwards.
	 */
	public void cue(double seconds, Runnable sound) {
		if (seconds <= 0) {
			sound.run();
			return;
		}
		double when = t + seconds;
		later(seconds, () -> {
			if (t + behind - when < Sounds.LATE) {
				sound.run();
			}
		});
	}

	/** Stops a mob in its pose until the next step; call it in every step that wants it. */
	public void hold(int entity) {
		Stillness.hold(entity);
	}

	/** Leaves a mob out of the picture until the next step, such as one the player sees out of; its light is still drawn. */
	public void hide(int entity) {
		if (own) {
			Unseen.hide(entity);
		}
	}

	/** Leaves the player of this effect out of the others' picture until the next step. */
	public void vanish() {
		if (!own) {
			Unseen.hide(who);
		}
	}

	/**
	 * Sweeps a mob off its feet until the next step: turned further round, tilted (less than 0 leans back) and rolled
	 * about its feet, in radians. Call it in every step that wants it.
	 */
	public void tumble(int entity, double turn, double tilt, double roll) {
		Tumble.want(entity, turn, tilt, roll);
	}

	/**
	 * Draws a mob somewhere else until the next step: so many blocks away from where the server has it, turned by the axes of
	 * the world about its middle and only so much of its height, 1 being all of it. Call it in every step that wants it.
	 */
	public void tumble(Body mob, Vec3 by, Quaternionf turn, double tall) {
		Tumble.want(mob.id(), by, turn, mob.height() / 2, tall);
	}

	/**
	 * Moves a mob as the effect wants until the next step: {@code state} changes what the game goes by, such as its steps, and
	 * {@code limbs} every part of its model after that. Call it in every step that wants it.
	 */
	public void pose(int entity, Consumer<LivingEntityRenderState> state, Consumer<Limbs> limbs) {
		Poses.want(entity, state, limbs);
	}

	/** Lets the player see from another place, without their hand, until the next step; call it in every step that wants it. */
	public void seeFrom(Vec3 at, double yaw, double pitch) {
		if (own) {
			elsewhere = new Eye.Elsewhere(at, yaw, pitch, true);
		}
	}

	/**
	 * Carries the player along: their eyes are at {@code at} until the next step, as if they stood there themself. Their
	 * hand stays and their body is not seen where it really is. In third person nothing happens, the body moves alone.
	 */
	public void carry(Vec3 at, double yaw, double pitch) {
		if (own && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			elsewhere = new Eye.Elsewhere(at, yaw, pitch, false);
		}
	}

	// ---- for the engine ----

	int who() {
		return who;
	}

	/** Looks where everybody is in this picture. */
	void locate(int watching) {
		own = who == watching;
		Body now = body(who);
		if (now != null) {
			me = now;
		}
	}

	void step(double dt) {
		t += dt;
		elsewhere = null;
		Object now = blow();
		struck = now != null && now != blow;
		blow = now;
		if (!stopped) {
			sparks.removeIf(spark -> !spark.step(dt));
		}
		waves.removeIf(wave -> !wave.step(dt));
		if (call != null) {
			if (t - call.began > CALL) {
				call = null;
			} else if (t - call.began < .1) {
				burst(me.before(.10, -.52 + risen((t - call.began) / CALL), -1), Maths.count(180, dt), Burst.of(call.c).speed(.8).life(.5).size(.012).gravity(-.5));
			}
		}
		for (int i = 0; i < due.size(); i++) {
			if (due.get(i).when <= t) {
				due.remove(i--).what.run();
			}
		}
	}

	/** Whether nothing is left to be seen once the effect itself has ended. */
	boolean quiet() {
		return sparks.isEmpty() && waves.isEmpty() && call == null && (swing == null || t - swing.began > SWING);
	}

	void draw(Draw d, Post post) {
		for (Spark spark : sparks) {
			spark.draw(d, stopped);
		}
		for (Wave wave : waves) {
			wave.draw(d, post);
		}
		if (swing != null && t - swing.began < SWING) {
			drawSwing(swing, d);
		}
		if (call != null) {
			drawCall(call, d);
		}
	}

	private void drawSwing(Swing s, Draw d) {
		double u = (t - s.began) / SWING;
		double p = Maths.out3(u * 2.2);
		List<Vec3> points = new ArrayList<>();
		for (int i = 0; i <= 18; i++) {
			double k = i / 18.0;
			double h = Maths.lerp(-.45, 1.05, k) * 1.9;
			points.add(d.view((s.flipped ? -1 : 1) * Math.cos(h + .3) * .95 * s.wide, Math.sin(h - .45) * .52 * s.wide - .05, -1.55 - .35 * Math.sin(k * Math.PI)));
		}
		d.over().ribbon(points, k -> k < p ? .17 * s.wide * Math.sin(Maths.clamp(k / Math.max(.05, p)) * Math.PI * .92 + .1) * (1 - u * .5) : 0,
				k -> s.c.fade((1 - u) * 1.2 * Maths.clamp(k * 1.4)), Style.SWEEP, 7, u, 3);
		if (u < .5) {
			d.lamp(d.view(0, 0, -1.8), 5, s.c.times(.7 * (1 - u)));
		}
	}

	/** How far the relic has risen before the eyes, u saying how much of its time is over. */
	private static double risen(double u) {
		return Maths.out3(u * 2.4) * .23;
	}

	private void drawCall(Call c, Draw d) {
		double u = (t - c.began) / CALL;
		double up = -.52 + risen(u);
		Matrix4d m = d.viewSpace().translate(.10, up, -.95).rotateY(-.9 + Maths.out3(u * 2) * 1.1).scale(.23 * (1 + u * .2));
		d.over().sprite(c.icon, m, .75, c.c.times(.6).fade(Maths.clamp(u * 2.2 - 1.2) * .8), Maths.clamp(u * 2.3 - 1.25));
		d.over().glow(d.view(.10, up, -1), .30 * (1 - u) + .06, c.c.fade(.16 * (1 - u)), 0);
	}
}
