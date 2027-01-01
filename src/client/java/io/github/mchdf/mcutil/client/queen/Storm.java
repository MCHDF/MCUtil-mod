package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;
import static io.github.mchdf.mcutil.net.QueenActs.settle;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.queen.Awake.Petal;
import io.github.mchdf.mcutil.client.queen.Awake.Star;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import net.minecraft.world.phys.Vec3;

/** What goes on by itself in the white void, whatever she does: its sky and floor, her blades, and the petals and stars in the air. */
final class Storm {
	/** So far the new colours run, which is farther than anybody sees, and so fast after her awakening. */
	private static final double EVERYWHERE = 400;
	private static final double SPREADS = 160;
	/** When she strikes, she gathers light for so many seconds, and thrusts her blades out then. */
	private static final double GATHERS = .62;
	/** So long the light of a star, the burning lines and the burst of the black hole are to be seen. */
	private static final double STAR_FADES = 1.25;
	private static final double BURN_FADES = 1.3;
	private static final double BLAST_FADES = 1.4;
	/** How high over the floor petals fly, and on how many of their last blocks they fade. That is short, for they hurt up to the end. */
	private static final double PETALS_FLY = 1.05;
	private static final double PETALS_FADE = .5;
	/** Whoever is nearer than this to where a star comes down feels it more. */
	private static final double NEAR = 3.5;

	private final Fight fight;
	private final Queen q;
	private final Awake aw;
	private final Floor floor;

	Storm(Fight fight) {
		this.fight = fight;
		q = fight.q;
		aw = fight.aw;
		floor = fight.floor;
	}

	void step(double dt) {
		if (!aw.on) {
			return;
		}
		Act act = fight.act;
		if (act != Act.AWAKEN) {
			aw.t += dt;
		}
		aw.sky[1] += dt * aw.rate * (fight.calm ? .3 : 1);
		if (act != Act.AWAKEN && act != Act.SLEEP) {
			aw.r = Math.min(EVERYWHERE, aw.r + dt * SPREADS);
			if (act != Act.HORIZON) {
				aw.mid = fight.head().p();
			}
		}
		blades();
		aw.sing += dt;
		q.halo.charge = aw.sing < GATHERS ? aw.sing / GATHERS * .93 : 0;
		aw.deco = settle(aw.deco, drifting(), 1.4, dt);
		aw.rain = settle(aw.rain, act == Act.RAIN && fight.a < 6.6 ? 1 : 0, 2.5, dt);
		aw.cubes += dt * (act != Act.AWAKEN ? .035 : aw.t > 0 ? .05 + .5 * Math.exp(-aw.t * .8) : .05);
		fight.space.far[3] = aw.cubes;
		floor.base[1] += dt * (.05 + .3 * floor.base[2]);
		floor.base[2] = Math.max(0, floor.base[2] - dt * 1.4);
		petals(act == Act.PETALS ? dt : fight.really(dt));
		stars(act == Act.RAIN ? dt : fight.really(dt));
		aw.burns.forEach(burn -> burn.age += dt);
		aw.burns.removeIf(burn -> burn.age >= BURN_FADES);
		if (aw.blast >= 0) {
			aw.blast = aw.blast + dt > BLAST_FADES ? -1 : aw.blast + dt;
		}
	}

	/** How many petals drift by in this act. */
	private double drifting() {
		return switch (fight.act) {
			case PETALS -> 1;
			case HORIZON -> .15;
			case SLEEP -> 0;
			case AWAKEN -> aw.t < 2 ? 0 : .4;
			default -> .4;
		};
	}

	/** She strikes: the light of floor and sky beats, and her blades are drawn back to be thrust out. */
	void beat() {
		if (aw.sing > GATHERS) {
			aw.sing = 0;
		}
		floor.base[2] = 1;
		q.flash = .3;
		aw.sky[3] = Math.max(aw.sky[3], .22);
		fight.around.cue(Cue.BEAT, fight.head().p(), 1);
	}

	/** Only her blades are drawn back and thrust out once more. */
	void thrust() {
		aw.sing = 0;
		fight.around.cue(Cue.BEAT, fight.head().p(), .5);
	}

	// ---- her blades --------------------------------------------------------------------------------------------

	/** Which blade comes first next time, and sparks at the point of each that comes to its place. */
	private void blades() {
		Queen.Halo halo = q.halo;
		if (halo.open <= .002) {
			halo.first = (int) Math.round(q.wheel / TAU * 4);
			halo.locked = 0;
			return;
		}
		int now = 0;
		for (Blades.Blade blade : Blades.at(fight)) {
			now |= blade.u() >= 1 ? 1 << blade.i() : 0;
		}
		int fresh = now & ~halo.locked;
		boolean opens = halo.open > halo.was;
		halo.was = halo.open;
		halo.locked = now;
		if (fresh == 0 || !opens) {
			return;
		}
		Fight.Head head = fight.head();
		for (Blades.Piece piece : Blades.pieces(fight, head, lookingAt(head.p()))) {
			if ((fresh >> piece.is().i() & 1) != 0) {
				boolean great = piece.is().great();
				Vec3 point = add(piece.point(), piece.up(), -.3);
				fight.around.burst(point, great ? 9 : 5, Burst.of(Void.C9, Void.C8, Void.C7).speed(4.5).life(.5).size(.055).gravity(3).drag(1));
				fight.around.cue(Cue.BLADE, point, great ? 1 : .6);
			}
		}
	}

	/** Eyes that look at a place. How wide they see does not matter to where her blades are. */
	private Eyes lookingAt(Vec3 p) {
		Vec3 ahead = unit(p.subtract(fight.eye));
		Vec3 right = unit(ahead.cross(UP));
		return new Eyes(fight.eye, right, right.cross(ahead), ahead, 1, 1, 1, true);
	}

	// ---- petals ------------------------------------------------------------------------------------------------

	/** A petal was struck back, or hit somebody, {@code age} seconds ago. */
	void strike(int id, boolean back, double age) {
		Vec3 eye = fight.head().p();
		for (Petal petal : aw.petals) {
			if (petal.is.id() != id || petal.back >= 0) {
				continue;
			}
			// That was where it flew at that time.
			petal.age -= age;
			fly(petal, eye, 0);
			if (back) {
				petal.back = 0;
				petal.at = petal.p;
				fight.around.burst(petal.p, 14, Burst.of(Void.C9, Void.C8).speed(5).life(.5).size(.05).gravity(4));
				fight.around.cue(Cue.PETAL_BACK, petal.p, 1);
				fight.catchUp(age, dt -> {
					fight.acts.fade(dt);
					fly(petal, eye, dt);
				});
			} else {
				petal.dead = true;
				fight.around.burst(petal.p, 10, Burst.of(Void.C9, Void.C8, Void.C7).speed(3).life(.5).size(.05).gravity(4));
				fight.around.cue(Cue.PETAL, petal.p, 1);
			}
		}
	}

	private void petals(double dt) {
		Vec3 eye = fight.head().p();
		for (Petal petal : aw.petals) {
			fly(petal, eye, dt);
			petal.fade *= fight.there;
		}
		aw.petals.removeIf(petal -> petal.dead);
	}

	/** One petal flies on, down to the floor, over it or back to her eye. */
	private void fly(Petal petal, Vec3 eye, double dt) {
		if (petal.dead) {
			return;
		}
		petal.age += dt;
		if (petal.back >= 0) {
			flyBack(petal, eye, dt);
		} else if (petal.age < QueenActs.PETAL_FLIES) {
			comeDown(petal, eye);
		} else {
			runOut(petal);
		}
	}

	private void flyBack(Petal petal, Vec3 eye, double dt) {
		petal.back += dt / QueenActs.PETAL_BACK;
		petal.p = mix(petal.at, eye, ease(petal.back)).add(0, Math.sin(petal.back * Math.PI) * 1.4, 0);
		if (petal.back >= 1) {
			petal.dead = true;
			fight.acts.hurt(eye);
			fight.around.shake(.15);
			fight.around.cue(Cue.HURT, eye, .6);
		}
	}

	/** Out of her eye it whirls down to the middle of the floor. */
	private void comeDown(Petal petal, Vec3 eye) {
		double u = petal.age / QueenActs.PETAL_FLIES;
		double e = ease(u);
		double way = petal.is.angle();
		double angle = way + (1 - u) * 5 * petal.is.dir();
		double out = 1.2 * Math.sin(u * Math.PI) + QueenActs.PETAL_FROM * u;
		petal.p = new Vec3(lerp(eye.x, QueenActs.MIDDLE, e) + Math.sin(angle) * out, lerp(eye.y, PETALS_FLY, e) + Math.sin(u * Math.PI) * 1.6,
				lerp(eye.z, QueenActs.MIDDLE, e) - Math.cos(angle) * out);
		petal.d = unit(new Vec3(lerp(0, Math.sin(way), u), -1 + u, lerp(1, -Math.cos(way), u)));
		petal.fade = ramp(u, 0, .3);
	}

	/** From there it runs outwards in a bow. */
	private void runOut(Petal petal) {
		QueenActs.Petal is = petal.is;
		double out = is.out(is.born() + petal.age);
		if (out < 0) {
			petal.dead = true;
			return;
		}
		double slope = is.dir() * out * QueenActs.PETAL_CURL;
		double sin = Math.sin(is.angle() + slope);
		double cos = Math.cos(is.angle() + slope);
		petal.p = new Vec3(is.x(out), PETALS_FLY + .16 * Math.sin((petal.age - QueenActs.PETAL_FLIES) * 3 + is.seed() * 20), is.z(out));
		petal.d = unit(new Vec3(sin + cos * slope, 0, -cos + sin * slope));
		petal.fade = 1 - ramp(out, QueenActs.PETAL_TO - PETALS_FADE, QueenActs.PETAL_TO);
	}

	// ---- stars -------------------------------------------------------------------------------------------------

	/** One of her stars sets out, or has done so {@code since} seconds ago, for this place. */
	void fall(QueenActs.Star is, double x, double z, double since) {
		Star star = new Star(is.slot(), x, z, hash((is.slot() + is.round() * 40) * 3.7 + 1.3));
		fall(star, since);
		aw.stars.add(star);
	}

	/** One that is meant for somebody, who was there {@code age} seconds ago. */
	void aimed(int slot, double x, double z, double age) {
		for (QueenActs.Star star : QueenActs.STARS) {
			if (star.aimed() && star.slot() == slot) {
				fall(star, x, z, age);
			}
		}
	}

	/** One star falls on; its age is how long it has been down. */
	private void fall(Star star, double dt) {
		boolean falls = star.left > 0;
		star.left -= dt;
		star.age = Math.max(0, -star.left);
		if (falls && star.left <= 0) {
			comeDown(star);
		}
	}

	private void stars(double dt) {
		for (Star star : aw.stars) {
			fall(star, dt);
			boolean over = star.age > STAR_FADES;
			if (over) {
				Floor.set(floor.fall, star.slot * 4, 0, 0, 0, 0);
			} else {
				Floor.set(floor.fall, star.slot * 4, star.x - QueenActs.MIDDLE, star.z - QueenActs.MIDDLE, clamp(1 - star.left / QueenActs.STAR_FALLS), star.age);
			}
		}
		aw.stars.removeIf(star -> star.age > STAR_FADES);
	}

	private void comeDown(Star star) {
		Vec3 at = new Vec3(star.x, .1, star.z);
		fight.around.burst(at, 9, Burst.of(Void.C9, Void.C8, Void.C7).speed(5).up(3).life(.6).size(.055).gravity(9));
		fight.around.shake(Math.hypot(star.x - fight.me.x, star.z - fight.me.z) < NEAR ? .28 : .10);
		fight.around.cue(Cue.STAR, at, 1);
	}

	/** What is in the air goes back by so many seconds. */
	void goBack(double seconds) {
		for (Petal petal : aw.petals) {
			petal.age -= seconds;
			petal.back = petal.back < 0 ? petal.back : Math.max(0, petal.back - seconds / QueenActs.PETAL_BACK);
		}
		aw.stars.forEach(star -> star.left += seconds);
		aw.burns.forEach(burn -> burn.age -= seconds);
		aw.blast = aw.blast < 0 ? aw.blast : Math.max(0, aw.blast - seconds);
	}
}
