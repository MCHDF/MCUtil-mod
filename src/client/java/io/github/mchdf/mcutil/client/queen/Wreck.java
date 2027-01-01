package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** What breaks: the plates of her dress, which come back when she has rested, and the box, which bursts into splinters. */
final class Wreck {
	/** So many seconds pass from when nothing is left of a plate until it sets out to come back. */
	private static final double RESTS = 5;
	/** A side of the box bursts into so many splinters along each edge. */
	private static final int SPLINTERS = 4;
	private static final double FALLS = 5;

	private final Fight fight;
	private final Queen q;

	Wreck(Fight fight) {
		this.fight = fight;
		q = fight.q;
	}

	// ---- her dress ---------------------------------------------------------------------------------------------

	/** A place before one of the plates, so far from the middle of her dress and so high. */
	Vec3 on(Shape.Plate plate, double r, double y) {
		double angle = plate.angle() + q.spin;
		return fight.world(Math.sin(angle) * r, y, Math.cos(angle) * r);
	}

	/** Breaks off so many plates that hang: those before her, the lower ones rather than the upper ones, or else row by row from the top. */
	void plates(int n, boolean front) {
		List<Integer> hang = new ArrayList<>();
		for (int i = 0; i < q.gown.length; i++) {
			if (q.gown[i].u >= 1 && q.gown[i].off <= 0) {
				hang.add(i);
			}
		}
		hang.sort((a, b) -> Double.compare(rank(b, front), rank(a, front)));
		List<Integer> broken = hang.subList(0, Math.min(n, hang.size()));
		for (int i : broken) {
			q.gown[i].off = .001;
			q.gown[i].hot = .8;
			Shape.Plate plate = Shape.PLATES.get(i);
			Vec3 middle = on(plate, (plate.topR() + plate.hemR()) / 2, (plate.topY() + plate.hemY()) / 2);
			fight.around.burst(middle, 12, Burst.of(Void.C9, Void.C8, Void.C7).speed(4).life(.7).size(.05).gravity(6));
		}
		if (!broken.isEmpty()) {
			fight.around.cue(Cue.BREAK, fight.world(0, 2.5, 0), Math.min(1, broken.size() / 12.0));
		}
	}

	/** All of her dress breaks, and what was still on its way to her as well. */
	void all() {
		plates(q.gown.length, false);
		for (Queen.Plate plate : q.gown) {
			if (plate.u > 0 && plate.off <= 0) {
				plate.off = .001;
			}
		}
	}

	/** The higher this is, the sooner a plate breaks. */
	private double rank(int i, boolean front) {
		Shape.Plate plate = Shape.PLATES.get(i);
		return Math.cos(plate.angle() + q.spin) + plate.tier() * (front ? .5 : -2);
	}

	/** A plate comes to its place. */
	void arrive(Shape.Plate plate, Vec3 at) {
		fight.around.cue(Cue.PLATE, at, .6 + .2 * plate.tier());
	}

	/** Lets a broken plate set out for its place again. */
	void mend(Queen.Plate plate) {
		if (plate.off > 0) {
			plate.off = 0;
			plate.u = .001;
			plate.rest = 0;
		}
	}

	void step(double dt) {
		for (Queen.Plate plate : q.gown) {
			plate.hot = Math.max(0, plate.hot - dt * 1.8);
			if (plate.off > 0) {
				plate.off = Math.min(1, plate.off + dt * .75);
			}
		}
		fly(dt);
	}

	/** The broken plates come back once she has rested, as long as the fight goes on. */
	void comeBack(double dt) {
		boolean rests = switch (fight.act) {
			case BELLS -> fight.a > 1;
			case RING, FOLD, GAZE, HEART -> true;
			default -> false;
		};
		if (!rests || fight.leaving() >= 0) {
			return;
		}
		for (int i = 0; i < q.gown.length; i++) {
			Queen.Plate plate = q.gown[i];
			if (plate.off >= 1 && fight.act != Act.HEART) {
				plate.rest += dt;
				if (plate.rest > RESTS) {
					mend(plate);
				}
			} else if (plate.u > 0 && plate.u < 1 && plate.off <= 0) {
				plate.u = Math.min(1, plate.u + dt);
				if (plate.u >= 1) {
					plate.hot = .6;
					Shape.Plate is = Shape.PLATES.get(i);
					arrive(is, on(is, is.hemR(), is.hemY()));
				}
			}
		}
	}

	// ---- the box -----------------------------------------------------------------------------------------------

	/** The box bursts, or has burst {@code age} seconds ago; {@code strength} says how loud that is. */
	void open(double strength, double age) {
		Queen.Box box = q.box;
		if (box == null) {
			return;
		}
		q.box = null;
		double size = QueenActs.boxSize(fight.a - age);
		double half = size / 2;
		int[][] sides = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
		for (int i = 0; i < sides.length; i++) {
			int x = sides[i][0];
			int z = sides[i][1];
			Vec3 across = new Vec3(z * size, 0, -x * size);
			Vec3 corner = add(new Vec3(box.x + x * half, size, box.z + z * half), across, -.5);
			shatter(corner, across, new Vec3(0, -size, 0), Engraving.rect("box" + i % 2), new Vec3(x, .1, z), i * 11);
		}
		shatter(new Vec3(box.x - half, size, box.z - half), new Vec3(size, 0, 0), new Vec3(0, 0, size), Engraving.rect("box0"), new Vec3(0, 1, 0), 57);
		fight.catchUp(age, this::fly);
		Vec3 middle = new Vec3(box.x, 1.6, box.z);
		fight.around.burst(middle, 40, Burst.of(Void.C9, Void.C8, Void.C7).speed(8).life(.6).size(.06).gravity(4).from(1.4));
		fight.around.wave(new Vec3(box.x, .03, box.z), 6, Void.C8, .7, .05, .02);
		fight.around.shake(.5);
		fight.around.cue(Cue.BOX, middle, strength);
	}

	/** A flat piece of glass with this corner and these two edges flies apart, rather towards {@code out}; no two with another {@code id} do so in the same way. */
	private void shatter(Vec3 corner, Vec3 a, Vec3 b, double[] rect, Vec3 out, int id) {
		int n = SPLINTERS;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				double h = i * 7.1 + j * 3.3 + id;
				Vec3 at = add(add(corner, a, (i + .5) / n), b, (j + .5) / n);
				double[] part = {rect[0] + rect[2] * i / n, rect[1] + rect[3] * j / n, rect[2] / n, rect[3] / n};
				Vec3 way = add(out.scale(1.5 + hash(h) * 3).add(0, 1 + hash(h + 1) * 2.5, 0), any(h + 2), 3);
				q.shards.add(new Queen.Shard(at, a.scale(1.0 / n), b.scale(1.0 / n), part, way, unit(any(h + 5)), (hash(h + 8) - .5) * 9, .9 + hash(h + 9) * .8,
						(int) (200 + h % 40)));
			}
		}
	}

	/** Any direction and length, always the same for the same {@code n}. */
	private static Vec3 any(double n) {
		return new Vec3(hash(n) - .5, hash(n + 1) - .5, hash(n + 2) - .5);
	}

	private void fly(double dt) {
		q.shards.removeIf(shard -> {
			shard.age += dt;
			return shard.age >= shard.life;
		});
		for (Queen.Shard shard : q.shards) {
			shard.v = shard.v.add(0, -FALLS * dt, 0);
			shard.at = add(shard.at, shard.v, dt);
		}
	}
}
