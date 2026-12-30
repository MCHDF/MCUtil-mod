package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.count;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 뒤집는 추: while the key is held a weight hangs in the middle of the view, which stands still. A flick of the mouse swings
 * it that way, and for two seconds the mobs around fall after it: up against the ceiling, sideways into a wall, or flat onto
 * the floor.
 *
 * <p>The mouse belongs to the weight from the press on, but nothing shows before the plugin's {@code aim}: it may refuse.
 * {@code fall} says who falls and where to, {@code crash} who has hit, {@code back} that they fall down again.
 */
final class TumblingWeight implements Marked, Reins {
	private static final String RELIC = "tumbling_weight";
	static final Light PULL = Light.of(0xFF3FB8, 2.1);
	private static final Light PALE = Light.of(0xFFC2EC, 2.4);
	private static final Light DUST = Light.rgb(.10, .09, .10);

	/** Mobs this near fall. */
	private static final double REACH = 9;
	/** How far the mouse has to go to swing the weight, the view being 1 high, and from where on it shows which way that is. */
	private static final double FLICK = .14;
	private static final double NOTICED = .025;
	/** What is left of the flick after that must not turn the player's head. */
	private static final double FOLLOWING = .2;
	/** How long to wait for the plugin's answer to the flick. */
	private static final double PATIENCE = 1.5;
	/** Gravity comes back so long after it should have at the latest. */
	private static final double SLACK = .6;
	private static final double FADING = .3;
	private static final int STREAKS = 64;
	/** Nearer to the player's eyes than this there are none, or they would run right through the view. */
	private static final double CLEAR = 1.8;
	private static final double CIRCLE = 6.4;

	/** How far the four signs are from the crosshair, the view being 1 high: the weight points at them like the hand of a clock. */
	private static final double MARKS = .385;
	/** Under the tip of the weight begins the HUD, so the sign for the floor stands beside it. */
	private static final double BELOW = .235;
	private static final double ASIDE = .10;
	/** From a sign to its word, in GUI pixels. */
	private static final int APART = 9;
	private static final int LIT = 0xFFFF8FDB;
	private static final int DIM = 0x8CFFD6F0;
	private static final int LIT_TEXT = 0xFFFFD0F0;
	private static final int DIM_TEXT = 0xB2F1E6D3;

	/** So many mobs at most are heard to crash in the same moment, and moments are so far apart. */
	private static final int VOICES = 3;
	private static final double MOMENT = .1;

	/** Where the mouse can go, x to the right and y upwards on the view. */
	private enum Way {
		UP("천장", 0, 1), DOWN("바닥", 0, -1), LEFT("왼쪽 벽", -1, 0), RIGHT("오른쪽 벽", 1, 0);

		private final String label;
		private final int x;
		private final int y;

		Way(String label, int x, int y) {
			this.label = label;
			this.x = x;
			this.y = y;
		}

		static @Nullable Way of(double x, double y) {
			if (Math.hypot(x, y) < NOTICED) {
				return null;
			}
			return Math.abs(x) > Math.abs(y) ? x > 0 ? RIGHT : LEFT : y > 0 ? UP : DOWN;
		}

		/** The axis of the world that is meant: left and right are the walls nearest to those sides of the view. */
		Vec3 in(Body me) {
			Vec3 side = me.side().scale(x);
			return y != 0 ? new Vec3(0, y, 0) : Math.abs(side.x) > Math.abs(side.z) ? new Vec3(Math.signum(side.x), 0, 0)
					: new Vec3(0, 0, Math.signum(side.z));
		}

		/** The angle of the weight when it hangs that way. */
		double angle() {
			return Math.atan2(x, -y);
		}
	}

	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Effects.start(new TumblingWeight(true), Minecraft.getInstance().player.getId());
			Say.what(RELIC, "aim");
		}

		@Override
		public void release(double seconds) {
			cancel();
		}

		@Override
		public void cancel() {
			TumblingWeight weight = Effects.find(TumblingWeight.class, Minecraft.getInstance().player.getId());
			if (weight != null && weight.holding) {
				weight.holding = false;
				Say.what(RELIC, "cancel");
			}
		}
	};

	/** Everything around falls this way, as the plugin says. */
	private record Fall(Vec3 from, Vec3 pull, double seconds, List<Fallen> mobs) {
		static Fall of(Wire.RelicFx message) {
			List<Double> n = message.n();
			Vec3 pull = place(n, 4);
			List<Fallen> mobs = new ArrayList<>();
			for (int i = 0; i < message.mobs().size(); i++) {
				int at = 8 + i * 4;
				mobs.add(new Fallen(message.mobs().get(i), pull, place(n, at), n.get(at + 3)));
			}
			return new Fall(place(n, 0), pull, n.get(7), mobs);
		}

		private static Vec3 place(List<Double> n, int at) {
			return new Vec3(n.get(at), n.get(at + 1), n.get(at + 2));
		}
	}

	private final Plumb plumb = new Plumb();
	/** Whether it is this player's own, begun by their key; others are only heard of. */
	private final boolean mine;
	/** The key is down and the mouse has not been flicked. */
	private boolean holding;
	/** The plugin has let the weight be used. */
	private boolean granted;
	private boolean refused;
	private boolean putAway;
	/** The flick so far on the view, and where it goes. */
	private double x;
	private double y;
	private @Nullable Way way;
	private double following;
	private double waiting;
	private double goal;
	/** These are too heavy to fall. */
	private final Set<Integer> heavy = new HashSet<>();

	private @Nullable Fall fall;
	/** Seconds since everything began to fall, less than 0 until it is first moved on. */
	private double age = -1;
	private boolean pulling;
	/** Gravity has just come back. */
	private boolean slack;
	private final List<Integer> torn = new ArrayList<>();
	private @Nullable Hall hall;
	private Vec3 circle = Vec3.ZERO;
	private @Nullable Pebbles pebbles;
	private boolean cut;
	private double there = 1;

	private boolean hung;
	private @Nullable Way heardWay;
	private double creak;
	private double moment = -1;
	private int voices;

	private TumblingWeight(boolean mine) {
		this.mine = mine;
		holding = mine;
	}

	static void hear(Wire.RelicFx message) {
		TumblingWeight weight = Effects.find(TumblingWeight.class, message.who());
		boolean aimed = weight != null && weight.fall == null && !weight.putAway;
		switch (message.act()) {
			case "aim" -> (aimed ? weight : Effects.start(new TumblingWeight(false), message.who())).granted = true;
			case "heavy" -> {
				if (aimed) {
					weight.heavy.addAll(message.mobs());
				}
			}
			case "fall" -> (aimed ? weight : Effects.start(new TumblingWeight(false), message.who())).begin(Fall.of(message));
			case "tug" -> {
				if (weight != null) {
					weight.torn.addAll(message.mobs());
				}
			}
			case "crash" -> {
				if (weight != null && weight.fall != null) {
					weight.fall.mobs.stream().filter(mob -> message.mobs().contains(mob.id)).forEach(Fallen::hit);
				}
			}
			case "back" -> {
				if (weight != null && weight.fall != null) {
					weight.back(message);
				}
			}
			case "no" -> {
				if (aimed) {
					weight.refused = true;
				}
			}
			case "end" -> {
				if (aimed) {
					weight.putAway();
				} else if (weight != null) {
					weight.cut = true;
				}
			}
			default -> {
			}
		}
	}

	private void begin(Fall what) {
		granted = true;
		holding = false;
		waiting = 0;
		fall = what;
		pulling = true;
	}

	private void back(Wire.RelicFx message) {
		pulling = false;
		slack = true;
		for (Fallen mob : fall.mobs) {
			int at = message.mobs().indexOf(mob.id);
			if (at >= 0 && at < message.n().size()) {
				mob.back(message.n().get(at));
			}
		}
	}

	private void putAway() {
		putAway = true;
		holding = false;
		waiting = 0;
	}

	/** Whether the weight hangs in the middle of the view and waits for the flick. */
	private boolean aiming() {
		return granted && fall == null && (mine ? holding : !putAway);
	}

	// ---- the mouse ----

	@Override
	public boolean holds() {
		return holding || following > 0;
	}

	@Override
	public boolean walks() {
		return true;
	}

	@Override
	public void turn(double right, double down) {
		if (!holding) {
			return;
		}
		double view = BloodBrush.view();
		x += right * RAD / view;
		y -= down * RAD / view;
		way = Way.of(x, y);
		if (way != null && Math.hypot(x, y) > FLICK) {
			holding = false;
			following = FOLLOWING;
			waiting = PATIENCE;
			Vec3 pull = way.in(Body.of(Minecraft.getInstance().player));
			Say.what(RELIC, "flick", pull.x, pull.y, pull.z);
		}
	}

	private double drawn() {
		return Math.min(1, Math.hypot(x, y) / FLICK);
	}

	// ---- what comes of it ----

	@Override
	public boolean step(Scene scene, double dt) {
		if (refused) {
			scene.mute();
			return false;
		}
		if ((cut || scene.gone()) && there == 1) {
			cut = true;
			pulling = false;
			scene.mute();
			if (fall != null) {
				fall.mobs.forEach(Fallen::free);
			}
		}
		if (cut) {
			there = Math.max(0, there - dt / FADING);
		}
		following -= dt;
		waiting -= dt;
		boolean aiming = aiming();
		boolean swung = pulling || granted && fall == null && waiting > 0;
		if (aiming && !hung) {
			hung = true;
			soundHang(scene);
		}
		turn(scene.me(), swung);
		plumb.step(dt, goal, aiming || swung, swung);
		if (aiming) {
			soundAiming(scene);
		} else if (hung && fall == null && !swung && !cut) {
			hung = false;
			soundPutAway(scene);
		}
		if (fall != null) {
			if (age < 0) {
				age = 0;
				start(scene);
			}
			age += dt;
			fall(scene, dt);
		}
		return holding || aiming || waiting > 0 || plumb.there() && !cut || fall != null && (!fall.mobs.isEmpty() || pebbles != null || pulling);
	}

	/** Where the weight wants to be on the view. Once it pulls it points there however the player turns, unless they look right along it. */
	private void turn(Body me, boolean swung) {
		if (fall != null && swung) {
			Vec3 side = me.side();
			double right = fall.pull.dot(side);
			double up = fall.pull.dot(side.cross(me.look()));
			if (Math.hypot(right, up) > .35) {
				goal = Math.atan2(right, -up);
			}
		} else if (way == null || fall != null || !mine) {
			goal = 0;
		} else {
			goal = way.angle() * (swung ? 1 : Math.min(1, drawn() * 1.6));
		}
	}

	private void start(Scene scene) {
		Body me = scene.me();
		hall = Hall.around(me.eye());
		scene.shake(.5);
		scene.wave(me.floor(), REACH, PULL.times(.7)).bend(.05).life(.7).thick(.07);
		Vec3 middle = Vec3.ZERO;
		List<Body> mobs = fall.mobs.stream().map(mob -> scene.body(mob.id)).filter(mob -> mob != null).toList();
		for (Body mob : mobs) {
			middle = add(middle, mob.chest(), 1.0 / mobs.size());
		}
		if (mobs.isEmpty()) {
			middle = add(me.eye(), me.ahead(), Ground.free(me.eye(), me.ahead(), 5));
		}
		Vec3 pull = fall.pull;
		circle = add(hall.side(new Vec3(middle.x, hall.low().y + 2.4, middle.z), pull), pull, -.04);
		if (pull.y >= 0) {
			pebbles = new Pebbles(me.floor(), hall);
		}
		soundFall(scene, mobs);
	}

	private void fall(Scene scene, double dt) {
		Vec3 pull = fall.pull;
		if (pulling && age > fall.seconds + SLACK) {
			pulling = false;
			fall.mobs.forEach(Fallen::free);
		}
		for (int id : torn) {
			Body mob = scene.body(id);
			if (mob != null) {
				Blows.strike(scene, mob, PULL, pull);
				soundTorn(scene, mob);
			}
		}
		torn.clear();
		for (Iterator<Fallen> all = fall.mobs.iterator(); all.hasNext();) {
			Fallen mob = all.next();
			switch (mob.step(scene, dt)) {
				case HIT -> {
					crash(scene, mob.place, pull.scale(-1), pull.y < 0 ? .8 : 1);
					Blows.strike(scene, mob.middle(), PULL, null);
					soundCrash(scene, mob.place);
				}
				case LANDED -> {
					Vec3 floor = new Vec3(mob.middle().x, Ground.below(mob.middle()), mob.middle().z);
					crash(scene, floor, Maths.UP, pull.y > 0 ? .9 : .5);
					if (pull.y > 0) {
						Blows.strike(scene, mob.middle(), PULL, null);
					}
					soundLanding(scene, floor, pull.y > 0);
				}
				case OVER -> all.remove();
				case NOTHING -> {
				}
			}
		}
		if (slack) {
			slack = false;
			soundBack(scene);
		}
		if (pebbles != null && !pebbles.step(dt, pulling ? pull : Vec3.ZERO)) {
			pebbles = null;
		}
		if (pulling && pull.y >= 0) {
			for (int i = count(180, dt); i > 0; i--) {
				scene.burst(hall.at(rnd(.05, .95), rnd(.02, .97), rnd(.05, .95)), 1,
						Burst.of(PALE).speed(0).drift(pull.scale(rnd(3, 7))).life(.7).size(.028).drag(-.8).gravity(0));
			}
		}
	}

	/** Somebody hits a surface here that faces {@code out}. */
	private static void crash(Scene scene, Vec3 at, Vec3 out, double big) {
		boolean flat = out.y != 0;
		Vec3[] plane = plane(out);
		scene.wave(add(at, out, .05), 2.1 * big, PULL.times(flat ? .5 : .3)).life(.5).bend(.04).crack((flat ? 1.35 : 1.1) * big).plane(plane[0], plane[1]);
		scene.burst(add(at, out, .15), flat ? 14 : 8, Burst.of(PULL, PALE).speed(5).towards(out, .9).life(.55).size(.05));
		scene.burst(add(at, out, .2), flat ? 5 : 3,
				Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(1.6).towards(out, 1.2).life(1.1).size(.34).gravity(1.2).dark(.5).drag(2.5));
		scene.shake(.55 * big);
	}

	/** Two directions in a surface that faces along {@code out}. */
	private static Vec3[] plane(Vec3 out) {
		return new Vec3[] {out.y != 0 ? Draw.EAST : new Vec3(Math.abs(out.z), 0, Math.abs(out.x)), out.y != 0 ? Draw.NORTH : Maths.UP};
	}

	/** Those that would fall now, for the marks while the player aims; the plugin looks for itself. */
	private List<Body> near(Body me) {
		List<Body> mobs = new ArrayList<>();
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof Mob mob && mob.isAlive() && !heavy.contains(mob.getId())
					&& mob.position().subtract(me.feet()).horizontalDistance() < REACH) {
				mobs.add(Body.of(mob));
			}
		}
		return mobs;
	}

	// ---- what it sounds like ----

	/** A chain runs out, and the heavy bob at its end pulls it tight with a jerk. */
	private void soundHang(Scene scene) {
		Vec3 at = scene.me().before(0, .1, -1);
		scene.sound(at, Clip.CHAINMAIL, .9, rnd(.85, .95));
		for (double second : new double[] {.05, .10, .17}) {
			later(scene, second * rnd(.85, 1.15), () -> scene.sound(at, Clip.LINK, .55, rnd(.72, .84)));
		}
		later(scene, .24, () -> {
			scene.sound(at, Clip.HEAVY_CORE, .9, rnd(.58, .64));
			scene.sound(at, Clip.LEASH, .5, rnd(.6, .66));
		});
		creak = scene.t + .9;
	}

	/** While it hangs the chain creaks under it, and clanks whenever the weight turns another way. */
	private void soundAiming(Scene scene) {
		Vec3 at = scene.me().before(0, .1, -1);
		if (way != heardWay && scene.t > .3) {
			heardWay = way;
			if (way != null) {
				creak = scene.t + rnd(.5, .8);
				scene.sound(at, Clip.LINK, .7, rnd(.78, .92));
				scene.sound(at, Clip.LEASH, .3, rnd(.72, .8));
			}
		}
		if (scene.t > creak) {
			creak = scene.t + rnd(.6, 1.1);
			scene.sound(at, Clip.CREAKING, .8, rnd(.62, .74));
		}
	}

	/** Nothing has come of it: the chain is gathered up again. */
	private static void soundPutAway(Scene scene) {
		Vec3 at = scene.me().before(0, .1, -1);
		scene.sound(at, Clip.CHAINMAIL, .7, rnd(1.1, 1.2));
		scene.cue(.09, () -> scene.sound(at, Clip.LINK, .4, rnd(.95, 1.05)));
	}

	/**
	 * The weight rushes past and jerks its chain taut, and the whole room gives way: masonry groans on the side that is down
	 * now, whoever stood there is swept off their feet, and stones scrape off the floor and rattle down over there. As long as
	 * it lasts the chain strains, more and more, until it slackens.
	 */
	private void soundFall(Scene scene, List<Body> mobs) {
		Vec3 me = scene.me().chest();
		Vec3 side = add(me, fall.pull, 3);
		scene.sound(me, Clip.SWEEP, .65, rnd(.52, .58));
		later(scene, .07, () -> scene.sound(add(me, fall.pull, 1.5), Clip.CHAIN, .32, rnd(.52, .58)));
		if (fall.pull.y < 0) {
			scene.sound(me, Clip.FLAP, .4, .6);
			return;
		}
		scene.sound(side, Clip.GATE, .65, .56);
		later(scene, .05, () -> scene.sound(side, Clip.BREEZE, 1, .62));
		mobs.stream().limit(VOICES).forEach(mob -> later(scene, rnd(.02, .14), () -> scene.sound(mob.chest(), Clip.CLOTH_EQUIP, 1, rnd(.6, .72))));
		for (double second = .04; second < .34; second += rnd(.05, .10)) {
			Vec3 at = scene.me().floor().add(rnd(-4, 4), 0, rnd(-4, 4));
			later(scene, second, () -> scene.sound(at, rnd(0, 1) < .4 ? Clip.GRAVEL : Clip.ROCK, rnd(.45, .7), rnd(.8, .95)));
		}
		double arriving = Math.sqrt(2 * Math.min(12, hall.side(me, fall.pull).distanceTo(me)) / 25);
		for (double second = arriving + .05; second < arriving + .5; second += rnd(.05, .11)) {
			Vec3 at = hall.side(me.add(rnd(-4, 4), rnd(-1, 2), rnd(-4, 4)), fall.pull);
			later(scene, second, () -> scene.sound(at, rnd(0, 1) < .5 ? Clip.BASALT : Clip.DRIPSTONE, rnd(.4, .65), rnd(.95, 1.15)));
		}
		// Its twitch is loudest 2.23 s from its beginning, just before all of them come down.
		later(scene, .08, () -> scene.sound(side, Clip.CREAKING_TWITCH, .5, 2.23 / Math.max(1.2, fall.seconds - .1)));
		for (double second = .8; second < fall.seconds - .2; second += rnd(.35, .55)) {
			double loud = .3 + .25 * second / fall.seconds;
			later(scene, second, () -> scene.sound(scene.me().before(0, .3, -1), Clip.LEASH, loud, rnd(.56, .64)));
		}
	}

	/** Somebody too heavy to fall is torn at: armour groans and the ground grinds under them. */
	private void soundTorn(Scene scene, Body mob) {
		scene.sound(mob.chest(), Clip.STRONG_HIT, .9, rnd(.55, .62));
		scene.sound(mob.floor(), Clip.GRAVEL, .7, rnd(.55, .62));
	}

	/** A body slams into stone, which cracks and crumbles down a moment later. In the first crash of all the plugin's mace is heard too. */
	private void soundCrash(Scene scene, Vec3 at) {
		if (!heard(scene)) {
			return;
		}
		double loud = voices == 1 ? 1 : .6;
		scene.sound(at, Clip.RAVAGER_STEP, .7 * loud, rnd(.56, .66));
		scene.sound(at, Clip.KNOCK, .6 * loud, rnd(.62, .72));
		scene.sound(at, fall.pull.y < 0 ? Clip.GRAVEL : Clip.BASALT, loud, rnd(.6, .7));
		if (voices == 1) {
			later(scene, .03, () -> scene.sound(at, Clip.BONE, 1, rnd(.6, .7)));
		}
		if (fall.pull.y >= 0) {
			double drop = Math.sqrt(2 * Math.max(.5, at.y - Ground.below(at.add(fall.pull.scale(-.3)))) / 22);
			Vec3 under = new Vec3(at.x, at.y - 3, at.z);
			for (int i = 0; i < 3 - voices + 1; i++) {
				later(scene, drop + rnd(0, .3), () -> scene.sound(under, Clip.DRIPSTONE, rnd(.35, .6), rnd(1.05, 1.3)));
			}
		}
	}

	/** The chain goes slack and rattles, and everybody drops, the stones with them. */
	private void soundBack(Scene scene) {
		Vec3 at = scene.me().before(0, .1, -1);
		scene.sound(at, Clip.CHAIN, .3, rnd(.62, .7));
		for (double second : new double[] {.07, .15, .26}) {
			later(scene, second * rnd(.85, 1.15), () -> scene.sound(at, Clip.LINK, .5, rnd(.8, .95)));
		}
		if (fall.pull.y < 0) {
			return;
		}
		scene.sound(scene.me().chest(), Clip.UPDRAFT, .4, .55);
		for (double second = .62; second < 1.15; second += rnd(.07, .14)) {
			Vec3 stone = scene.me().floor().add(rnd(-4, 4), 0, rnd(-4, 4));
			later(scene, second, () -> scene.sound(stone, Clip.ROCK, rnd(.5, .8), rnd(1, 1.2)));
		}
	}

	/** Down on the floor again: from the ceiling with all its weight and a crack of bones, from a wall with a dull thud. */
	private void soundLanding(Scene scene, Vec3 at, boolean hard) {
		if (!heard(scene)) {
			return;
		}
		double loud = voices == 1 ? 1 : .65;
		scene.sound(at, Clip.FALL, loud * (hard ? 1 : .7), rnd(.52, .6));
		scene.sound(at, Clip.KNOCK, loud * (hard ? .7 : .3), rnd(.5, .56));
		if (hard) {
			scene.sound(at, Clip.RAVAGER_STEP, .9 * loud, rnd(.52, .6));
			scene.sound(at, Clip.BONE, loud, rnd(.72, .84));
			scene.sound(at, Clip.GRAVEL, .4 * loud, rnd(.72, .84));
		}
	}

	/** Whether there is still room for one more crash in this moment; counts it. */
	private boolean heard(Scene scene) {
		if (scene.t - moment > MOMENT) {
			moment = scene.t;
			voices = 0;
		}
		return ++voices <= VOICES;
	}

	/** After so many seconds, unless it has been cut short or put away by then. */
	private void later(Scene scene, double seconds, Runnable sound) {
		scene.cue(seconds, () -> {
			if (!cut && !refused && (fall != null || !putAway)) {
				sound.run();
			}
		});
	}

	// ---- drawing ----

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		boolean swung = pulling || granted && fall == null && waiting > 0;
		if (mine && scene.own() && aiming() && way != null) {
			drawLandings(scene, d, way.in(scene.me()), .35 + .65 * drawn());
		}
		if (fall != null && age >= 0) {
			drawPull(scene, d, post);
		}
		plumb.draw(d, scene.t, mine ? drawn() : 0, aiming(), swung, there,
				mine && Minecraft.getInstance().options.getCameraType().isFirstPerson());
	}

	/** Where everybody will end up: a circle there, and a line that runs to it. */
	private void drawLandings(Scene scene, Draw d, Vec3 pull, double k) {
		Vec3[] plane = plane(pull);
		for (Body tick : near(scene.me())) {
			Body mob = scene.body(tick.id());
			if (mob == null) {
				continue;
			}
			Vec3 to = add(Fallen.landing(mob, pull), pull, -.05);
			d.aura(mob.id(), PULL.fade(.20 * k), 0, .6);
			d.flat(to, .95, PULL.fade(.95 * k), Style.CIRCLE, 1, scene.t * 2, 1, plane[0], plane[1]);
			if (pull.y >= 0) {
				Vec3 from = pull.y > 0 ? mob.chest() : new Vec3(mob.chest().x, to.y, mob.chest().z);
				List<Vec3> line = new ArrayList<>(33);
				for (int i = 0; i <= 32; i++) {
					line.add(mix(from, to, i / 32.0));
				}
				d.ribbon(line, u -> .035, u -> PULL.fade(k * (.10 + .9 * Math.pow(.5 + .5 * Math.sin(u * 26 - scene.t * 20), 5))), Style.ENERGY, 2, 3, 0);
			}
		}
	}

	/** The whole room streams the new way, towards a great circle. */
	private void drawPull(Scene scene, Draw d, Post post) {
		if (pebbles != null) {
			pebbles.draw(d, there);
		}
		double on = ramp(age, 0, .2) * (1 - ramp(age, fall.seconds - .3, fall.seconds)) * there;
		Vec3 pull = fall.pull;
		if (on > 0) {
			if (pull.y >= 0) {
				drawStreaks(scene.me().eye(), d, pull, on);
			}
			Vec3[] plane = plane(pull);
			d.flat(circle, CIRCLE * out3(age * 2.4), PULL.fade(.36 * on), Style.CIRCLE, 1, age * .6, 2, plane[0], plane[1]);
			d.lamp(add(circle, pull, -1.6), 10, PULL.times(.22 * on));
			post.tint(1.10, .84, 1.06, .5 * on);
		}
		post.chroma(.010 * Math.max(0, 1 - age * 4) * there);
	}

	private void drawStreaks(Vec3 eye, Draw d, Vec3 pull, double on) {
		double long_ = hall.along(pull);
		Vec3 up = hall.side(Vec3.ZERO, pull.scale(-1));
		for (int i = 0; i < STREAKS; i++) {
			Vec3 at = hall.at(hash(i), hash(i + 40), hash(i + 80));
			if (at.subtract(eye).cross(pull).length() < CLEAR) {
				continue;
			}
			double way = (hash(i + 120) * long_ + age * (13 + 9 * hash(i + 7))) % long_;
			Vec3 start = new Vec3(pull.x == 0 ? at.x : up.x, pull.y == 0 ? at.y : up.y, pull.z == 0 ? at.z : up.z);
			d.streak(add(start, pull, way), pull, .7 + hash(i + 3) * .8, .016, (i % 3 == 0 ? PALE : PULL).fade(.65 * on));
		}
	}

	@Override
	public boolean crosshair() {
		return !(mine && aiming());
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (!mine || !aiming()) {
			return;
		}
		PixelFont font = PixelFont.NORMAL;
		for (Way one : Way.values()) {
			boolean on = one == way;
			double out = (one == Way.DOWN ? BELOW : MARKS) * view.height() + (on ? 4 + 2 * Math.sin(scene.t * 14) : 0);
			int cx = (int) Math.round(view.width() / 2.0 + one.x * out + (one == Way.DOWN ? ASIDE * view.height() : 0));
			int cy = (int) Math.round(view.height() / 2.0 - one.y * out);
			for (int j = 0; j < (on ? 2 : 1); j++) {
				for (int i = -4; i <= 4; i++) {
					int back = Math.abs(i) - j * 4;
					px.fill(cx + (one.x != 0 ? -one.x * back : i), cy + (one.y != 0 ? one.y * back : i), one.x != 0 ? 2 : 1, one.y != 0 ? 2 : 1, on ? LIT : DIM);
				}
			}
			double half = font.width(one.label) / 2.0;
			Caption.write(px, font, one.label, cx + one.x * (APART + half) + (one == Way.DOWN ? APART + half : 0), cy - (one == Way.UP ? APART + 4 : 0),
					on ? LIT_TEXT : DIM_TEXT);
		}
	}
}
