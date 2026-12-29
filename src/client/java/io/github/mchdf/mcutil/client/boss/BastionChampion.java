package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.rnd;
import static io.github.mchdf.mcutil.client.boss.Noise.round;
import static io.github.mchdf.mcutil.client.boss.Noise.soft;
import static io.github.mchdf.mcutil.client.boss.Sheet.LEFT;
import static io.github.mchdf.mcutil.client.boss.Sheet.RIGHT;
import static io.github.mchdf.mcutil.client.boss.Sheet.SPAN;
import static io.github.mchdf.mcutil.client.boss.Sheet.TOP;

/** 성채 투사: molten gold in a blackstone mould with an axe blade at the end. */
final class BastionChampion extends Skin {
	private static final int[] MEDALS = {LEFT + 48, LEFT + 112, LEFT + 172};

	BastionChampion() {
		color = 0xFFD84A;
		collar = new int[] {0xF7C93C, 0x3B3441, 0xC98B22};
		pit = 0x1D1821;
		ghost = 0xFFFBE0;
		headX = 22;
		headY = 31;
		face = new Face(10, 8, 3).from("piglin/piglin_brute", 64).part(8, 8, 10, 8, 0, 0).part(32, 2, 4, 4, 3, 4).part(3, 1, 1, 2, 2, 6).part(3, 5, 1, 2, 7, 6);
		bits = new Stamp[] {Stamp.of(".yy. yYyy yyYy .yy.", 'y', 0xFFD84A, 'Y', 0xFFFBD0), Stamp.of("yy", 'y', 0xFFF0A8),
				Stamp.of(".y. yYy .y.", 'y', 0xF7C93C, 'Y', 0xFFFFFF), Stamp.of("y Y", 'y', 0xFFE07A, 'Y', 0xC98B22)};
		gravity = 88;
		ending = Ending.MELT;
	}

	@Override
	void body(Sheet on, double t, Moment s) {
		on.rails(5, LEFT - 14, RIGHT + 4, (x, y, row, above) -> {
			double shine = (x + row * 2 - t / 14) % 260;
			int stone;
			if (row == 1 || row == 0 && above) {
				stone = shine > 0 && shine < 9 ? 0xFFFDEB : row == 1 ? 0xF7C93C : 0xC98B22;
			} else if (row == 0) {
				stone = 0xC98B22;
			} else {
				stone = rnd(x / 4, row + (above ? 0 : 7)) > .84 ? 0xF7C93C : rnd(x / 6, row + (above ? 3 : 11)) > .55 ? 0x3B3441 : 0x2C2632;
			}
			on.dot(x, y, stone);
		});
		for (int x : MEDALS) {
			on.box(x, TOP - 7, 9, 3, 0xF7C93C);
			on.box(x + 1, TOP - 8, 7, 1, 0xFFF0A8);
			on.box(x + 8, TOP - 7, 1, 3, 0xC98B22);
			on.box(x + 3, TOP - 7, 3, 2, 0xB03A3A);
		}
		// The axe: its handle and the blade.
		on.box(RIGHT + 1, TOP - 1, 5, 12, 0x6B4A2C);
		on.box(RIGHT + 1, TOP - 1, 5, 2, 0x8E6540);
		for (int i = 0; i < 17; i++) {
			double h = 5 + i * .62 - (i > 13 ? (i - 13) * 2.2 : 0);
			for (int j = -round(h); j < round(h); j++) {
				on.dot(RIGHT + 5 + i, TOP + 5 + j, i > 13 ? 0xFFFDEB : j < -h + 2 ? 0xFFF0A8 : j > h - 3 ? 0xC98B22 : (i + j) % 9 == 0 ? 0xFFE07A : 0xF7C93C);
			}
		}
		on.box(RIGHT + 9, TOP + 3, 4, 4, 0xC98B22);
		on.box(RIGHT + 10, TOP + 4, 2, 2, 0xB03A3A);
	}

	@Override
	int fill(int x, int y, double t, Moment s) {
		double n = soft(x / 15.0 - t / 1500, y / 5.0 + t / 2600);
		return n > .7 ? 0xFFFBD0 : n > .52 ? 0xFFE46A : soft(x / 6.0 + t / 1300, y / 3.0) > .62 ? 0xF0A324 : y > 7 ? 0xD98A1C : 0xFBC42F;
	}

	@Override
	double edge(int y, double t, Moment s) {
		return y * .7 - 2 + Math.sin(y * .7 + t / 420) * (1.4 + 4 * s.jolt());
	}

	@Override
	void air(Sheet on, double t, Moment s) {
		Sparks.spray(7, t, 1300, (i, age, u, v) -> {
			double x = LEFT + u * SPAN;
			int y = TOP - 6 + i % 3 * 9;
			double glitter = Math.sin(age * 3.1);
			if (glitter > .5) {
				on.box(x - 1, y, 3, 1, 0xFFFDEB);
				on.box(x, y - 1, 1, 3, 0xFFFDEB);
			} else {
				on.dot(x, y, 0xFFF0A8, glitter);
			}
		});
	}

	/** One swing of the axe, and gold rains. */
	@Override
	int surge(Sheet on, double a, Moment s, double mark) {
		double q = a / .45;
		if (q < 1) {
			for (int k = 0; k < 420; k++) {
				double f = k / 420.0;
				double turn = -2.5 + (q * 1.5 + f * .5 - .25) * 3.1;
				double r = 8 * f * (1 - q * .6);
				for (double j = -r; j < r; j++) {
					on.dot(150 + Math.cos(turn) * (112 + j), 66 + Math.sin(turn) * (56 + j),
							j > r * .3 ? 0xFFFFFF : j > -r * .4 ? 0xFFF0A8 : 0xF7C93C, f * (1 - q * .5));
				}
			}
		}
		Sparks.toss(on, this, 46, Math.max(0, (a - .12) / .88), s.seed, LEFT, RIGHT, 30, 84);
		return 0;
	}
}
