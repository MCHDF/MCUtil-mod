package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.world.phys.Vec3;

/**
 * The fight as it stands at this moment: what the plugin has said, what follows from it by {@link QueenActs}, and where
 * everything is that one can see. It knows nothing of the game or of pictures, so it can be played, asked and compared with
 * the design without either.
 *
 * <p>Places are those of the room, as in {@link QueenActs}; only what the plugin says comes in the world's.
 */
public final class Fight {
	/** What the fight sets off besides itself. Places are those of the room. */
	public interface Around {
		/** Sparks; {@code how} never says a direction, because the room may be turned. */
		void burst(Vec3 at, int n, Burst how);

		/** A ring of light that runs outwards over the floor; {@code bend} bends the picture at its edge. */
		void wave(Vec3 at, double radius, Light c, double life, double thick, double bend);

		/** Lets the view tremble; see {@link io.github.mchdf.mcutil.client.fx.Scene#shake}. */
		void shake(double strength);

		void cue(Cue cue, Vec3 at, double strength);
	}

	/** Nobody is there to see it, while the fight is caught up on. */
	public static final Around NOBODY = new Around() {
		@Override
		public void burst(Vec3 at, int n, Burst how) {
		}

		@Override
		public void wave(Vec3 at, double radius, Light c, double life, double thick, double bend) {
		}

		@Override
		public void shake(double strength) {
		}

		@Override
		public void cue(Cue cue, Vec3 at, double strength) {
		}
	};

	/** Where her head is, and how large. */
	record Head(Vec3 p, double r) {
	}

	/** Something the plugin has told of, and how many seconds ago it was when that was heard. */
	private record Happened(Wire.BossFx said, double age) {
	}

	/** No step is longer than this, however long a picture took, or whatever falls and settles would come out differently. For what was over long ago it need not be so exact. */
	private static final double LONGEST = 1 / 60.0;
	private static final double LONGEST_LONG_AGO = 1 / 30.0;
	/** What began longer ago than this has gone on so far without anybody seeing it. */
	private static final double UNSEEN = .1;
	/** By so much faster or slower everything goes while the clock is set right. If it is wrong by more seconds than {@code JUMP}, it jumps. */
	private static final double HURRY = .6;
	private static final double JUMP = .5;
	/** For what is played of a time in which nothing can have happened that the plugin still speaks of. */
	private static final double LONG_AGO = Double.POSITIVE_INFINITY;
	/** So little that it is only a matter of rounding. */
	private static final double NOTHING = 1e-9;
	/** She keeps everybody so far from her middle: as long as she wears her dress, and while it is broken. The plate that decides is one of the lowest row. */
	private static final double DRESS = 2.7;
	private static final double WAIST = 1.2;
	private static final int HEM = 20;
	/** Not faster than this, in blocks a second, or it would feel like a blow when she comes over somebody. */
	private static final double PUSH = 6;
	/** So near to a wall she moves nobody. */
	private static final double WALL = .5;

	final QueenActs.Room room;
	final Space space = new Space();
	final Queen q = new Queen();
	final Floor floor = new Floor();
	final Awake aw = new Awake();
	/** What she does, which act since the beginning that is, and for how many seconds she has been doing it; {@code before} is where the last step ended. */
	Act act = Act.OPEN;
	int count = -1;
	double a;
	double before = -1;
	/** Whether two rings come with the bells this time. */
	boolean rings;
	/** Seconds that everything has been moving, for whatever sways or turns by itself. */
	double t;
	/** Her health, 0 to 1. */
	double hp = 1;
	/** Whether her head is not to be drawn, whether her heart can be struck, how much of the light under her there is, and how white the picture flashes. */
	boolean headless = true;
	boolean open;
	double under = 1;
	double white;
	/** Whether everything sways less, because the player wants 흔들림 제거. */
	boolean calm;
	/** Where whoever watches stands, and their eye. */
	Vec3 me = new Vec3(QueenActs.MIDDLE, 0, 14);
	Vec3 eye = new Vec3(QueenActs.MIDDLE, 1.62, 14);
	Around around = NOBODY;
	/** How much there still is of what she has sent out: all of it, and less and less when she goes. */
	double there = 1;

	final Opening opening = new Opening(this);
	final Wreck wreck = new Wreck(this);
	final Crystals crystals = new Crystals(this);
	final Storm storm = new Storm(this);
	final Acts acts = new Acts(this);
	private final AwakeActs awakeActs = new AwakeActs(this);

	/** What the plugin has said since the last step: about time, and what has happened. The next one deals with it, for then it is known who watches and from where. */
	private final List<Runnable> said = new ArrayList<>();
	private final List<Happened> happened = new ArrayList<>();
	/** While the past is being played: how many seconds there are from there until now. What has happened waits until its moment comes. */
	private double ago;
	/** How far the act has been played, and how far it had been before this step; it never goes back, or something could happen twice. */
	private double reached = -1;
	private double from = -1;
	/** Seconds the act still has to make up for, or less than 0 if it is ahead. */
	private double behind;
	/** How much of a step has really passed; it is less than all of it while the act makes up for time. */
	private double real = 1;

	public Fight(QueenActs.Room room) {
		this.room = room;
		opening.open();
	}

	// ---- what the plugin says --------------------------------------------------------------------------------

	/** Her entrance began {@code age} seconds ago. If the fight goes on already, {@link #hear(Wire.BossAct, double)} comes next. */
	public void enter(double age) {
		said.add(() -> {
			double played = Math.min(age, QueenActs.ENTRANCE);
			t = age - played;
			play(played, LONG_AGO);
		});
	}

	/** An act begins, or the plugin's clock of it was wrong; {@code age} is how long ago by now. */
	public void hear(Wire.BossAct said, double age) {
		Act next = Act.of(said.act());
		if (next != null) {
			this.said.add(() -> {
				if (said.count() == count) {
					setRight(age);
					return;
				}
				// A little is made up for while it goes on, or she would jump; more is played at once.
				double since = age > UNSEEN ? age : 0;
				// If the last act was still ahead, so is what it has left in the air.
				goBack(since + Math.max(0, -behind));
				t -= since;
				prepare(next, since);
				begin(next, Math.min(age, 0));
				count = said.count();
				rings = next == Act.BELLS && number(said.n(), 0) >= 1;
				play(since, 0);
				behind = age - a;
			});
		}
	}

	/** Something that only the plugin knows; {@code age} is how long ago it was by now. */
	public void hear(Wire.BossFx said, double age) {
		if ("clock".equals(said.act())) {
			// A message may come late but never early, so the one that says the most is right.
			this.said.add(() -> {
				if (age > a) {
					setRight(age);
				}
			});
			return;
		}
		happened.add(new Happened(said, age));
	}

	/** The fight is over, and the room closes again. */
	public void leave() {
		said.add(opening::leave);
	}

	/** Whether nothing is left of her and the void. */
	public boolean over() {
		return opening.closed();
	}

	/** How many seconds there are until now while the past is being played, and 0 otherwise. */
	double ago() {
		return ago;
	}

	/** So much of a step of {@code dt} seconds has really passed: less than all of it while the act makes up for time. What is no part of the act has nothing to make up for, and goes by this. */
	double really(double dt) {
		return dt * real;
	}

	/** Seconds since the fight was over, or less than 0 while it goes on. */
	double leaving() {
		return opening.leaving();
	}

	/** Sets the clock of the act right: a little faster or slower for a while, or at once if it has gone too far wrong. */
	private void setRight(double age) {
		double wrong = age - a;
		behind = Math.abs(wrong) < JUMP ? wrong : 0;
		if (wrong >= JUMP) {
			t -= wrong;
			real = 0;
			play(wrong, 0);
			real = 1;
		} else if (wrong <= -JUMP) {
			goBack(-wrong);
			a = age;
		}
	}

	/** What is in the air goes back by so many seconds, because it was ahead, or because they are going to be played once more. */
	private void goBack(double seconds) {
		crystals.goBack(seconds);
		storm.goBack(seconds);
	}

	/**
	 * Whoever comes in later has not seen what must have happened before an act that began {@code since} seconds ago: her
	 * entrance, and before all that she does awake how she awakens. From then on one act always follows the same other one,
	 * so that is known too, and with it what of it is still in the air.
	 */
	private void prepare(Act next, double since) {
		if (act.ordinal() < Act.GREET.ordinal()) {
			double left = -a;
			for (Act one : Act.values()) {
				left += one.ordinal() >= act.ordinal() && one.ordinal() <= Act.GREET.ordinal() ? one.seconds : 0;
			}
			play(left, LONG_AGO);
		}
		if (next.ordinal() > Act.AWAKEN.ordinal() && !awake()) {
			playAll(Act.AWAKEN, LONG_AGO);
			if (next.ordinal() > Act.STAR.ordinal() && next != Act.SLEEP) {
				playAll(Act.values()[next.ordinal() - 1], since);
			}
		}
	}

	/** Plays a whole act that was over {@code since} seconds ago. */
	private void playAll(Act whole, double since) {
		begin(whole, 0);
		t -= whole.seconds;
		play(whole.seconds, since);
	}

	/** She does something else from now on, and has done so for {@code since} seconds. */
	private void begin(Act next, double since) {
		// A box that still stands bursts.
		wreck.open(1, 0);
		act = next;
		a = since;
		from = reached = -1;
		behind = 0;
		open = false;
		there = 1;
		Floor.clear(q.head.gaze);
		// What she was doing when she died has to fade instead, for that may have been in the middle of anything.
		if (next != Act.SLEEP) {
			clear();
		}
	}

	/** Nothing is left of what belonged to the last act alone. */
	private void clear() {
		for (double[] figure : new double[][] {floor.gaze, floor.rings, floor.star, floor.rose, floor.pit, floor.clock}) {
			Floor.clear(figure);
		}
		aw.flower = 0;
		q.hole = 0;
		if (act != Act.HORIZON) {
			q.heart.at = null;
		}
		q.heart.calm = false;
		q.head.beam = 0;
		q.head.narrow = 0;
		q.head.charge = 0;
		crystals.leavePosts();
	}

	/** Deals with something unless its moment is still to come, and says whether it has. Whoever comes in later is told what still goes on; that has begun without anybody seeing it. */
	private boolean happen(Happened one) {
		if (real == 0 || ago > 0 && one.age < ago) {
			return false;
		}
		List<Double> n = one.said.n();
		int which = (int) number(n, 0);
		double age = one.age - ago;
		Around watching = around;
		if (age > UNSEEN) {
			around = NOBODY;
		}
		switch (one.said.act()) {
			case "drop" -> crystals.drop(which, x(n, 1), z(n, 1), number(n, 3), number(n, 4), age);
			case "back" -> crystals.strikeBack(which, age);
			case "star" -> storm.aimed(which, x(n, 1), z(n, 1), age);
			case "petal" -> storm.strike(which, number(n, 1) >= 1, age);
			case "box" -> acts.enclose(x(n, 0), z(n, 0));
			case "open" -> wreck.open(number(n, 2) >= 1 ? 1 : .7, age);
			case "heart" -> acts.strikeHeart(new Vec3(room.roomX(number(n, 0), number(n, 2)), number(n, 1) - room.floorY(), room.roomZ(number(n, 0), number(n, 2))));
			case null, default -> {
			}
		}
		around = watching;
		return true;
	}

	private static double number(List<Double> n, int i) {
		return n == null || i >= n.size() || n.get(i) == null ? 0 : n.get(i);
	}

	/** Where in the room a place is whose x and z in the world are this number and the next. */
	private double x(List<Double> n, int i) {
		return room.roomX(number(n, i), number(n, i + 1));
	}

	private double z(List<Double> n, int i) {
		return room.roomZ(number(n, i), number(n, i + 1));
	}

	// ---- time ------------------------------------------------------------------------------------------------

	/**
	 * Moves everything on.
	 *
	 * @param me where whoever watches stands, and {@code eye} where they look from, both in the room
	 * @param hp her health, 0 to 1
	 */
	public void step(double dt, Vec3 me, Vec3 eye, double hp, boolean calm, Around around) {
		this.me = me;
		this.eye = eye;
		this.hp = hp;
		this.calm = calm;
		this.around = around;
		from = reached;
		for (Runnable one : said) {
			// Nothing counts any more once the fight is over.
			if (leaving() < 0) {
				one.run();
			}
		}
		said.clear();
		double hurry = clamp(behind, -dt * HURRY, dt * HURRY);
		behind -= hurry;
		real = hurry > 0 ? dt / (dt + hurry) : 1;
		inSteps(dt + hurry, LONGEST, this::move);
		real = 1;
		before = leaving() < 0 ? from : a;
	}

	/** The act goes on for so many seconds at once, which were over {@code since} seconds ago. */
	private void play(double seconds, double since) {
		ago = seconds + since;
		catchUp(seconds, since > 0 ? LONGEST_LONG_AGO : LONGEST, dt -> {
			move(dt);
			ago -= dt;
		});
		ago = 0;
		if (seconds > UNSEEN) {
			from = reached;
		}
	}

	/** Lets something that began so many seconds ago go on until now; if that is long, without anybody seeing it. */
	void catchUp(double seconds, DoubleConsumer move) {
		catchUp(seconds, LONGEST, move);
	}

	private void catchUp(double seconds, double longest, DoubleConsumer move) {
		Around watching = around;
		if (seconds > UNSEEN) {
			around = NOBODY;
		}
		inSteps(seconds, longest, move);
		around = watching;
	}

	private static void inSteps(double seconds, double longest, DoubleConsumer move) {
		int steps = (int) Math.ceil(seconds / longest - NOTHING);
		for (int i = 0; i < steps; i++) {
			move.accept(seconds / steps);
		}
	}

	private void move(double dt) {
		t += dt;
		if (leaving() >= 0) {
			opening.close(dt);
			return;
		}
		before = reached;
		a += dt;
		if (act.ordinal() < Act.GREET.ordinal() && a >= act.seconds - NOTHING) {
			begin(Act.values()[act.ordinal() + 1], a - act.seconds);
			before = reached;
		}
		if (act == Act.OPEN) {
			opening.open();
		} else {
			opening.stay();
			acts.rest(dt);
			if (awake()) {
				awakeActs.play(dt);
			} else {
				acts.play(dt);
			}
			happened.removeIf(this::happen);
			acts.box();
			goOn(dt);
		}
		reached = Math.max(reached, a);
	}

	/** What goes on by itself, whatever she does. */
	void goOn(double dt) {
		floor.under = under;
		storm.step(dt);
		crystals.stand(dt);
		acts.breathe(dt);
		wreck.step(dt);
		crystals.step(really(dt));
		wreck.comeBack(dt);
		if (q.heart.u > 0 && q.heart.gone < 1) {
			q.heartP = heart();
		}
	}

	/**
	 * How far she moves somebody who stands there in {@code dt} seconds: out of her dress, and towards the black hole. The pillars
	 * and the box are really in the way and need nothing.
	 */
	public Vec3 carried(Vec3 feet, double dt) {
		if (leaving() >= 0) {
			return Vec3.ZERO;
		}
		Vec3 way = Vec3.ZERO;
		Vec3 in = new Vec3(QueenActs.MIDDLE - feet.x, 0, QueenActs.MIDDLE - feet.z);
		double far = in.length();
		if (act == Act.HORIZON && far > QueenActs.PULL_NEAR) {
			double drawn = QueenActs.pull(a) * (calm ? QueenActs.PULL_CALM : QueenActs.PULL) * dt;
			way = in.scale(Math.min(drawn, far - QueenActs.PULL_NEAR) / far);
		}
		Vec3 out = new Vec3(feet.x - q.x, 0, feet.z - q.z);
		double near = out.length();
		double wide = q.gown[HEM].u >= 1 && q.gown[HEM].off <= 0 ? DRESS : q.fins > .5 ? WAIST : 0;
		if (near < wide) {
			// Whoever stands right in her middle goes towards the doorway.
			way = add(way, near < NOTHING ? new Vec3(0, 0, 1) : out.scale(1 / near), Math.min(PUSH * dt, wide - near));
		}
		return new Vec3(within(feet.x, way.x), 0, within(feet.z, way.z));
	}

	/** So much of a way along one axis as does not lead somebody into a wall. */
	private static double within(double at, double way) {
		return clamp(at + way, Math.min(at, WALL), Math.max(at, QueenActs.SIZE - WALL)) - at;
	}

	// ---- where things are --------------------------------------------------------------------------------------

	/** How strongly things sway. */
	double sway() {
		return calm ? .35 : 1;
	}

	/** From her own space into the room; she bends from the waist when she bows. */
	Vec3 world(Vec3 p) {
		return world(p.x, p.y, p.z);
	}

	Vec3 world(double x, double y, double z) {
		double k = Math.max(0, y - 3.6) * q.bow;
		double ahead = z + k * .9;
		double c = Math.cos(q.turn);
		double s = Math.sin(q.turn);
		return new Vec3(q.x + c * x + s * ahead, q.y + q.up + y - k * k * .16, q.z - s * x + c * ahead);
	}

	/** The same for a direction. */
	Vec3 way(Vec3 n) {
		double c = Math.cos(q.turn);
		double s = Math.sin(q.turn);
		return new Vec3(c * n.x + s * n.z, n.y, -s * n.x + c * n.z);
	}

	/** Her eye: the black sun in the sky, on its way down, or where she wears it. */
	Head head() {
		Queen.Head h = q.head;
		Vec3 home = world(h.off[0], Shape.HEAD_Y + h.off[1], .12 + h.off[2]);
		if (h.sky <= 0) {
			return new Head(home, h.r);
		}
		double u = 1 - h.sky;
		double e = ease(u);
		return new Head(mix(add(eye, Shape.SKY, 40), home, e).add(0, Math.sin(e * Math.PI) * 3, 0), lerp(9.236, h.r, ease(u * 1.05)));
	}

	/** Her heart: on its way to her out of the floor, in her breast, or wherever it hangs. */
	private Vec3 heart() {
		Vec3 home = q.heart.at == null ? world(Shape.HEART) : q.heart.at;
		return mix(q.heart.from, home, ease(q.heart.u)).add(0, Math.sin(ease(q.heart.u) * Math.PI) * 2.2, 0);
	}

	/** Whether she has begun to awaken; from then on she never is as she was before. */
	boolean awake() {
		return act.ordinal() >= Act.AWAKEN.ordinal();
	}

	/** How far the white void has come over a place, 0 to 1. */
	double passed(Vec3 p) {
		return aw.on ? ease(ramp(aw.r - p.distanceTo(aw.mid), -.3, 2.4)) : 0;
	}

	/** True in the one step in which this moment of the act comes. */
	boolean at(double moment) {
		return before <= moment && a > moment;
	}

	/** How long ago a moment of the act was when this step began, for whatever goes on from there and is moved by this step as well. */
	double since(double moment, double dt) {
		return a - dt - moment;
	}
}
