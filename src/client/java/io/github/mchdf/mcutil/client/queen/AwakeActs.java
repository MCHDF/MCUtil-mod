package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.net.QueenActs.settle;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.queen.Queen.Crystal;
import io.github.mchdf.mcutil.client.queen.Queen.Where;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import io.github.mchdf.mcutil.net.QueenActs.Petal;
import net.minecraft.world.phys.Vec3;

/** What she does from her awakening to her end. {@link Storm} has what goes on by itself meanwhile. */
final class AwakeActs {
	/** So far above its old place her eye hangs, and how large it is when she becomes the black hole. */
	private static final double HANGS = .65;
	private static final double BLACK_HOLE = 1.55;
	/** When the white void breaks out of her eye in {@link Act#AWAKEN}. */
	private static final double BREAKS_OUT = 2.75;
	/** When the black hole lets go of the middle of the room in {@link Act#HORIZON}. */
	private static final double LETS_GO = 8.5;
	/** How fast the wall of its burst runs outwards, and where it begins and ends. */
	private static final double WALL_RUNS = 15.5;
	private static final double WALL_FROM = 3.2;
	private static final double WALL_ENDS = WALL_FROM + WALL_RUNS * 1.3;
	/** So many seconds after her death what she was doing is gone. */
	private static final double LETS_BE = .4;

	/** One of her two flowers, as the light on the floor follows it: its first petal, how many arms it has, and how fast it turns. */
	private record Flower(Petal first, int arms, double turns) {
		/** The flower that begins with this petal. All of the first petals come at once, and the next one after them is the first of the arm again. */
		static Flower of(Petal first) {
			int arms = 1;
			while (QueenActs.PETALS.get(first.id() + arms).born() == first.born()) {
				arms++;
			}
			Petal next = QueenActs.PETALS.get(first.id() + arms);
			return new Flower(first, arms, (next.angle() - first.angle()) / (next.born() - first.born()));
		}
	}

	private static final Flower FLOWER = Flower.of(QueenActs.PETALS.getFirst());
	private static final Flower SECOND_FLOWER = Flower.of(QueenActs.PETALS.stream().filter(petal -> petal.dir() < 0).findFirst().orElseThrow());

	private final Fight fight;
	private final Queen q;
	private final Awake aw;
	private final Space space;
	private final Floor floor;

	AwakeActs(Fight fight) {
		this.fight = fight;
		q = fight.q;
		aw = fight.aw;
		space = fight.space;
		floor = fight.floor;
	}

	void play(double dt) {
		switch (fight.act) {
			case AWAKEN -> awaken(dt);
			case STAR -> star(dt);
			case PETALS -> petals(dt);
			case RAIN -> rain(dt);
			case HORIZON -> horizon(dt);
			case HANDS -> hands(dt);
			case SLEEP -> sleep(dt);
			default -> {
			}
		}
	}

	/** Where she hangs and how she moves when nothing else is said. */
	private void hang(double dt) {
		boolean hole = fight.act == Act.HORIZON && fight.a < LETS_GO;
		Queen.Head head = q.head;
		double sway = fight.sway();
		q.awake = 1;
		q.fins = 0;
		q.veil = 0;
		for (Queen.Hand hand : q.hands) {
			hand.u = 0;
		}
		q.heart.gone = 1;
		q.light = .4;
		fight.acts.walk(dt);
		q.x = settle(q.x, QueenActs.MIDDLE, 2, dt);
		head.r = settle(head.r, hole ? BLACK_HOLE : Blades.SIZE, 3, dt);
		// She begins to sway to the sides only after she has awakened, and little by little.
		head.off[0] = sway * .22 * Math.sin(fight.t * .5) * ease(ramp(aw.t, 5.4, 6.6));
		head.off[1] = settle(head.off[1], (hole && fight.a > 0 ? -.35 : HANGS) + sway * .16 * Math.sin(fight.t * .8), 3, dt);
		head.off[2] = 0;
		head.eclipse = 1;
		head.charge = .3;
		head.narrow = 0;
		q.wheel += dt * .22;
		q.halo.turn += dt * (.10 + q.halo.charge * .5);
		q.halo.open = settle(q.halo.open, 1, 1.6, dt);
		for (Crystal crystal : q.crown) {
			crystal.wheel = 1;
		}
		fight.under = 0;
		space.hole[2] = .24;
		aw.on = true;
		aw.flip = false;
		aw.all = 0;
		aw.rate = settle(aw.rate, .05, 1.5, dt);
		aw.sky[0] = settle(aw.sky[0], 1, 1.2, dt);
		aw.sky[2] = settle(aw.sky[2], 0, 3, dt);
		aw.sky[3] = settle(aw.sky[3], 0, 1.8, dt);
		aw.front = settle(aw.front, 0, 1.2, dt);
		aw.lit = 99;
		aw.dark = 0;
		aw.bead = 0;
		floor.base[0] = Math.min(1, floor.base[0] + dt * .5);
	}

	// ---- total eclipse -----------------------------------------------------------------------------------------

	/** Her dress bursts, every light goes out, the far ones first, and out of her eye comes another void. */
	private void awaken(double dt) {
		double a = fight.a;
		double u = a - BREAKS_OUT;
		double gather = ramp(a, 0, 1.6);
		double grows = ease(ramp(a, .7, 2.3));
		if (fight.at(.04)) {
			fight.wreck.all();
			fight.around.shake(.4);
			// So a great blade stands upright when the first one comes out.
			q.wheel = TAU * 5 / 24 - .25 * (BREAKS_OUT + .7 - a);
		}
		aw.on = true;
		aw.t = Math.max(0, u);
		undress(gather, dt);
		eye(a, u, gather, grows, dt);
		ring(a, u, dt);
		space.hole[2] = .32 - .08 * grows;
		eclipse(a, u, dt);
		if (fight.at(BREAKS_OUT)) {
			q.flash = .8;
			q.awake = 1;
			fight.around.shake(.75);
			fight.around.burst(aw.mid, 90, Burst.of(Void.C9, Void.C9, Void.C8).speed(15).life(1.3).size(.08).gravity(.5).drag(1));
			fight.around.wave(new Vec3(QueenActs.MIDDLE, .03, .6), 14, Void.C9, 1.2, .06, .03);
		}
		fight.under = 1 - grows;
		floor.base[0] = ramp(u, .15, 2.4);
		floor.base[2] = Math.max(floor.base[2], u > 0 ? Math.exp(-u * 1.2) : 0);
		if (fight.at(BREAKS_OUT + 3.6) || fight.at(BREAKS_OUT + 4.5)) {
			fight.storm.beat();
		}
	}

	/** What she wears besides her dress goes out. */
	private void undress(double gather, double dt) {
		q.fins = Math.min(q.fins, 1 - gather);
		q.veil = Math.min(q.veil, 1 - gather);
		for (Queen.Hand hand : q.hands) {
			hand.u = Math.min(hand.u, 1 - gather);
		}
		q.heart.gone = ramp(fight.a, .9, 1.4);
		// It may still have lain bare.
		q.heart.bare = settle(q.heart.bare, 0, 4, dt);
		q.light = 1 - .6 * gather;
	}

	/** Her eye flies away from her and grows; it closes, and opens as the black sun of another sky. */
	private void eye(double a, double u, double gather, double grows, double dt) {
		Queen.Head head = q.head;
		fight.acts.walk(dt);
		head.r = lerp(Shape.EYE_R, Blades.SIZE, grows);
		head.off[1] = Math.max(head.off[1], HANGS * grows);
		head.eclipse = ease(ramp(a, .9, 1.9));
		if (u < 0) {
			head.open = Math.min(settle(head.open, 1, 6, dt), 1 - ease(ramp(a, .25, 1.1)));
			head.charge = .8 * gather * (1 - ramp(a, 1.7, 2.2));
		} else {
			head.open = ease(ramp(u, 0, .22));
			head.charge = .3 + .7 * Math.exp(-u * 1.5);
		}
		head.narrow = u > 0 ? .7 * Math.exp(-u * 1.6) : 0;
	}

	/** Her crown becomes a ring round the eye, and blade after blade comes out between eye and ring. */
	private void ring(double a, double u, double dt) {
		for (Crystal crystal : q.crown) {
			if (crystal.at == Where.GONE || crystal.at == Where.STUCK && a < .3) {
				fight.crystals.flyIn(crystal);
			}
			if (crystal.at == Where.FLY) {
				fight.crystals.comeHome(crystal, dt * 1.1, crystal.hot);
			}
			crystal.wheel = ease(ramp(a, .8, 2.0));
		}
		q.wheel += dt * .25;
		q.halo.open = ease(ramp(u, .7, 3.4));
		q.halo.turn += dt * (.10 + 1.1 * Math.exp(-Math.max(0, u - .7) * .9));
	}

	/** The light shrinks to a point, and then the wave of new colours runs over everything. */
	private void eclipse(double a, double u, double dt) {
		boolean out = u > 0;
		aw.mid = fight.head().p();
		aw.dark = .985 * ramp(a, .15, .5);
		aw.lit = u < 0 ? lerp(70, 2.7, Math.pow(ramp(a, .2, 1.95), .42)) : Math.max(2.7, aw.r);
		aw.bead = ramp(a, 1.95, 2.6) * (1 - ramp(u, 0, .12));
		aw.r = out ? 2.3 + 8 * u + 24 * u * u : -1;
		aw.front = out ? 1.15 * Math.exp(-u * .9) : 0;
		aw.flip = out && u < .85;
		aw.shell[0] = Math.max(0, aw.r * lerp(.55, 1, ramp(u, .15, .85)) - 1.6);
		aw.shell[1] = aw.r;
		aw.sky[0] = ramp(u, .5, 3.6);
		aw.sky[2] = 0;
		aw.sky[3] = Math.max(settle(aw.sky[3], 0, 1.8, dt), out ? .85 * Math.exp(-u * 1.7) : 0);
		aw.rate = out ? .05 + 1.6 * Math.exp(-u * 1.1) : 0;
	}

	// ---- her new powers ----------------------------------------------------------------------------------------

	/** The twelve hours stand round the floor, and light joins them to a star, three times another one. */
	private void star(double dt) {
		double a = fight.a;
		hang(dt);
		double setOut = QueenActs.plantedAt(0) - Crystals.GETS_THERE;
		if (fight.at(setOut)) {
			fight.crystals.plant(fight.since(setOut, dt));
		}
		fight.crystals.turn(QueenActs.starTurn(a));
		if (fight.at(QueenActs.STAR_ENDS)) {
			fight.crystals.leaveStanding(fight.since(QueenActs.STAR_ENDS, dt));
		}
		QueenActs.Figure figure = QueenActs.figure(a);
		if (figure == null) {
			Floor.clear(floor.star);
		} else {
			Floor.set(floor.star, 0, figure.step(), figure.turn(), ramp(a, figure.from(), figure.at() - .15), QueenActs.burning(figure, a) * .7);
		}
		for (QueenActs.Figure one : QueenActs.FIGURES) {
			if (fight.at(one.at())) {
				burn(one, fight.since(one.at(), dt));
			}
		}
	}

	private void burn(QueenActs.Figure figure, double since) {
		fight.storm.beat();
		fight.around.shake(.35);
		Awake.Burn burn = new Awake.Burn(figure.step(), figure.turn());
		burn.age = since;
		aw.burns.add(burn);
		for (Crystal crystal : q.crown) {
			crystal.hot = .9;
		}
	}

	/** She opens like a flower: petals pour from the eye to the middle of the floor and run outwards in turning arms. */
	private void petals(double dt) {
		double a = fight.a;
		hang(dt);
		double on = ramp(a, .3, 1.0) * (1 - ramp(a, 6.6, 7.4));
		if (on > .5 && aw.sing > 1.25) {
			fight.storm.thrust();
		}
		q.head.charge = .3 + .5 * on;
		q.head.narrow = .35 * on;
		aw.flower = ease(ramp(a, .15, 1.2)) * (1 - ease(ramp(a, 7.2, 8.4)));
		aw.turned = a;
		// While the past is played only those matter that are still in the air now, be it on their way back to her.
		double now = a + fight.ago() - QueenActs.PETAL_BACK;
		for (Petal petal : QueenActs.PETALS) {
			if (fight.at(petal.born()) && (now < petal.born() + QueenActs.PETAL_FLIES || petal.out(now) >= 0)) {
				aw.petals.add(new Awake.Petal(petal, fight.since(petal.born(), dt)));
			}
		}
		if (a < SECOND_FLOWER.first.born()) {
			rose(FLOWER, 1 - ramp(a, 3.5, 3.9));
		} else {
			rose(SECOND_FLOWER, 1 - ramp(a, 7.0, 7.9));
		}
		if (fight.at(FLOWER.first.born()) || fight.at(SECOND_FLOWER.first.born())) {
			fight.storm.beat();
		}
	}

	/** Light on the floor between the arms of a flower, that runs outwards with its first petals. */
	private void rose(Flower flower, double left) {
		Petal first = flower.first;
		double since = fight.a - first.born();
		double turn = first.angle() + flower.turns * (since - QueenActs.PETAL_FLIES + QueenActs.PETAL_FROM / first.speed());
		double far = clamp(1.6 + (since - QueenActs.PETAL_FLIES) * first.speed(), 0, 9.4);
		Floor.set(floor.rose, 0, flower.arms, turn * first.dir(), far, first.dir() * .85 * ramp(since, .35, .9) * left);
	}

	/** The stars of the sky come down one after the other, in the order in which seeds stand in a sunflower. */
	private void rain(double dt) {
		hang(dt);
		aw.rate = settle(aw.rate, .9 * (1 - ramp(fight.a, 6.5, 7.5)), 6.3216, dt);
		if (fight.at(.2)) {
			fight.storm.beat();
		}
		for (QueenActs.Star star : QueenActs.STARS) {
			if (!fight.at(star.from())) {
				continue;
			}
			if (star.crystal() >= 0) {
				Floor.set(floor.fall, star.slot() * 4, 0, 0, 0, 0);
			} else if (!star.aimed()) {
				fight.storm.fall(star, star.x(), star.z(), fight.since(star.from(), dt));
			}
		}
	}

	/** She becomes the black hole. Everything is drawn to her and bursts, and the only safe place is close to her. */
	private void horizon(double dt) {
		double a = fight.a;
		double u = a - QueenActs.BANG;
		hang(dt);
		Queen.Head head = q.head;
		boolean closed = a < 8.6;
		q.halo.open = closed ? 1 - ease(ramp(a, 0, 1.0)) : ease(ramp(a, 8.7, 10.3));
		head.open = closed ? 1 - ease(ramp(a, .5, 1.1)) : ease(ramp(a, 9.0, 9.4));
		q.hole = ease(ramp(a, .9, 2.0)) * (1 - ease(ramp(a, 8.2, 8.9)));
		head.charge = .3 * (1 - q.hole);
		if (q.hole > 0) {
			head.narrow = 1 + q.hole;
		}
		q.wheel += dt * 3.2 * ramp(a, 1, 5.5) * (1 - ramp(a, 5.8, 7));
		double pull = QueenActs.pull(a);
		double wall = u > 0 ? WALL_FROM + WALL_RUNS * u : 0;
		aw.sky[2] = pull;
		aw.rate = settle(aw.rate, .05 + 1.3 * pull, 5.0029, dt);
		aw.cubes += dt * .5 * pull;
		Floor.set(floor.pit, 0, q.hole, QueenActs.calmPlace(a), pull * (1 - ramp(a, 5.0, 5.5)), wall < WALL_ENDS ? wall : 0);
		bang(a, u);
		double bare = QueenActs.horizonHeart(a);
		Queen.Heart heart = q.heart;
		heart.gone = bare > 0 ? 0 : 1;
		heart.u = 1;
		heart.bare = bare;
		heart.grow = bare;
		heart.calm = true;
		heart.at = new Vec3(QueenActs.MIDDLE, lerp(5.4, QueenActs.HORIZON_HEART_Y, bare) + .1 * Math.sin(fight.t * 2), QueenActs.MIDDLE);
		fight.open = bare > QueenActs.HORIZON_HEART_OPEN;
	}

	/** In the end the light falls into her as well, and comes back all at once. */
	private void bang(double a, double u) {
		aw.mid = new Vec3(QueenActs.MIDDLE, 3.2, QueenActs.MIDDLE);
		aw.lit = u < 0 ? lerp(60, 4.4, Math.sqrt(ramp(a, 4.7, 5.6))) : lerp(4.4, 99, ramp(u, 0, .5));
		aw.all = 1;
		aw.dark = .97 * ramp(a, 4.6, 4.9) * (1 - ramp(u, .35, .6));
		aw.flip = u > 0 && u < .75;
		aw.shell[0] = Math.max(0, (3.2 + 22 * u) * lerp(.35, 1, ramp(u, .1, .75)));
		aw.shell[1] = 3.2 + 22 * u + 26 * u * u;
		if (fight.at(QueenActs.BANG)) {
			aw.sky[3] = 1;
			aw.blast = 0;
			fight.storm.beat();
			fight.around.shake(.8);
			fight.around.burst(new Vec3(QueenActs.MIDDLE, 1, QueenActs.MIDDLE), 120, Burst.of(Void.C9, Void.C9, Void.C8).speed(17).life(1).size(.08).gravity(1).drag(.8));
		}
	}

	/** Three hands of light go round the floor, each at its own pace. */
	private void hands(double dt) {
		double a = fight.a;
		hang(dt);
		if (fight.at(.15)) {
			fight.storm.beat();
		}
		double up = QueenActs.handsUp(a);
		for (int i = 0; i < 3; i++) {
			Floor.set(floor.clock, i * 4, QueenActs.hand(i, a), QueenActs.handWide(i), up, QueenActs.handLong(i));
		}
		aw.rate = settle(aw.rate, .5 * up, 5.0029, dt);
	}

	// ---- her end -----------------------------------------------------------------------------------------------

	/** The eye closes, and the new colours go back into it. */
	private void sleep(double dt) {
		double a = fight.a;
		letBe(dt);
		closeEye(dt);
		q.halo.open *= share(1 - ease(ramp(a, .1, 1.7)), 1 - ease(ramp(a - dt, .1, 1.7)));
		q.halo.turn -= dt * .8;
		q.wheel += dt * .4;
		fight.under = 0;
		double r = Math.pow(1 - ramp(a, 1.0, 3.0), 1.7) * 100;
		q.awake = r > 0 ? 1 : 0;
		aw.on = r > 0;
		aw.mid = fight.head().p();
		aw.r = r;
		aw.front = r > 0 && r < 99 ? .9 : 0;
		aw.sky[0] = 1;
		aw.sky[2] = Math.max(settle(aw.sky[2], 0, 3, dt), .6 * ramp(a, .8, 2.4));
		aw.sky[3] = settle(aw.sky[3], 0, 1.8, dt);
		aw.rate = -.6 * ramp(a, .8, 2.0);
		floor.base[0] = r > 0 ? 1 : 0;
		for (int i = 0; i < q.crown.length; i++) {
			if (a > .4 + i * .10) {
				fight.crystals.burst(i);
			}
		}
		fight.headless = a > 4.15;
		if (fight.at(4.1)) {
			burst(fight);
		}
		space.hole[2] = lerp(.24, 1, ramp(a, 3.6, 5.1));
	}

	/** The last of her: a point of light that flies apart. */
	static void burst(Fight fight) {
		fight.white = .5;
		fight.around.burst(fight.head().p(), 90, Burst.of(Void.C9, Void.C8, Void.C7).speed(9).life(1.6).size(.07).gravity(.4).drag(1.6));
	}

	/** She may have died in the middle of anything, and what she was doing goes out. */
	private void letBe(double dt) {
		double a = fight.a;
		double share = share(1 - ease(a / LETS_BE), 1 - ease((a - dt) / LETS_BE));
		fade(floor, share);
		aw.flower *= share;
		aw.turned += dt;
		double wall = floor.pit[3] > 0 ? floor.pit[3] + WALL_RUNS * dt : 0;
		floor.pit[3] = wall < WALL_ENDS ? wall : 0;
		q.heart.gone = Math.min(1, q.heart.gone + dt * 4);
		q.heart.bare = settle(q.heart.bare, 0, 4, dt);
		q.hole = Math.max(0, q.hole - dt * 2);
		aw.dark = settle(aw.dark, 0, 8, dt);
		aw.flip = false;
		// Petals that are still in the air do not get to the walls any more.
		fight.there = 1 - ramp(a, 1.0, 2.6);
	}

	private void closeEye(double dt) {
		double a = fight.a;
		Queen.Head head = q.head;
		fight.acts.walk(dt);
		head.off[0] = settle(head.off[0], 0, 5, dt);
		head.off[1] = settle(head.off[1], HANGS, 5, dt);
		head.off[2] = settle(head.off[2], 0, 5, dt);
		head.eclipse = 1 - ease(ramp(a, 2.6, 3.2));
		head.charge = settle(head.charge, 0, 4, dt);
		// If she was the black hole, she has to be an eye again before it can close.
		head.narrow = q.hole > 0 ? 1 + q.hole : settle(head.narrow, 0, 4, dt);
		head.open = Math.min(q.hole > 0 ? head.open : settle(head.open, 1, 6, dt), 1 - ease(ramp(a, 2.3, 3.2)));
		head.r = a < 3.3 ? settle(head.r, Blades.SIZE, 3, dt) : Blades.SIZE * (1 - ease(ramp(a, 3.3, 4.2))) + .001;
	}

	/** How much of what there was a step ago there still is, if it goes out by these numbers. */
	static double share(double now, double before) {
		return before > 0 ? now / before : 0;
	}

	/** Leaves only so much of all the light she draws on the floor. */
	static void fade(Floor floor, double share) {
		floor.gaze[2] *= share;
		floor.rings[3] *= share;
		floor.rings[7] *= share;
		floor.star[2] *= share;
		floor.star[3] *= share;
		floor.rose[3] *= share;
		for (int i = 0; i < 3; i++) {
			floor.pit[i] *= share;
			floor.clock[i * 4 + 2] *= share;
		}
	}
}
