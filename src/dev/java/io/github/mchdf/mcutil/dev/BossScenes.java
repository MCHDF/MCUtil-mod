package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.boss.BossBar;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;

/**
 * The boss bars at three screen pixels to one of theirs, words included, so look at them with {@code --scale 1}:
 * {@code boss-<id>} is a whole fight of 15 seconds, {@code bossstate-<what>} one thing that happens in a fight, and
 * {@code queen-<what>} the same for the Queen of the Void, whose bar shares nothing with the others. They follow the
 * scripts of the design's boards, so both can be laid side by side.
 */
public final class BossScenes {
	private static final int ZOOM = 3;
	private static final double STEP = 60;

	private record Boss(String id, String name, List<Double> bounds, List<String> traits) {
	}

	/** What the server would say at a time in milliseconds. */
	private interface Script {
		Wire.Boss at(Boss boss, double t);
	}

	private static final List<Double> TWO = List.of(.5);
	private static final List<Double> THREE = List.of(.66, .33);
	private static final List<Double> FOUR = List.of(.75, .5, .25);
	private static final List<Double> AWAKENED = List.of(.75, .5, .25, .2);

	private static final List<Boss> BOSSES = List.of(
			new Boss("bog_archer", "늪의 사수", TWO, List.of("단단함")),
			new Boss("sand_king", "모래 무덤 왕", TWO, List.of("신속")),
			new Boss("slime_lord", "끈적 군주", TWO, List.of("메아리")),
			new Boss("gale_caster", "회오리 술사", THREE, List.of("가시")),
			new Boss("swamp_witch", "늪지 마녀", THREE, List.of("흡혈")),
			new Boss("frost_hunter", "서리 사냥꾼", THREE, List.of("보호막")),
			new Boss("raid_chief", "약탈단 두목", THREE, List.of("호위", "단단함")),
			new Boss("fang_priest", "송곳니 대사제", THREE, List.of("분노", "메아리")),
			new Boss("bastion_champion", "성채 투사", THREE, List.of("보호막", "가시")),
			new Boss("flame_watcher", "화염 감시자", THREE, List.of("신속", "흡혈")),
			new Boss("black_knight", "검은 성의 기사", FOUR, List.of("단단함", "가시", "분노")),
			new Boss("pale_tree", "창백한 고목", FOUR, List.of("보호막", "메아리", "흡혈")),
			new Boss("deep_warden", "심연의 파수꾼", FOUR, List.of("신속", "호위", "메아리")));
	private static final Boss QUEEN = new Boss("void_queen", "공허의 여왕", AWAKENED, List.of());

	private BossScenes() {
	}

	public static void add(Preview preview) {
		for (Boss boss : BOSSES) {
			scene(preview, "boss-" + boss.id, boss, BossScenes::fight);
		}
		scene(preview, "bossstate-1-open", BOSSES.get(5), (boss, t) -> say(boss, 1, 1, 0, 0, 0, false, false, false));
		scene(preview, "bossstate-2-hurt", BOSSES.get(8), (boss, t) -> say(boss, steps(t, 0, .9, 900, .82, 1500, .7, 2100, .62, 2700, .5, 3300, .43),
				1, steps(t, 0, .1, 900, .25, 1500, .4, 2100, .55, 2700, .7, 3300, .82), 0, 0, false, false, false));
		scene(preview, "bossstate-3-phase", BOSSES.get(1), (boss, t) -> say(boss, steps(t, 0, .64, 800, .57, 1500, .5), t < 1500 ? 1 : 2, .4, 0, 0, false, false, false));
		scene(preview, "bossstate-4-groggy", BOSSES.get(6), (boss, t) -> say(boss, steps(t, 0, .8, 700, .76, 1300, .72, 1900, .68, 2700, .6, 3500, .52, 4300, .44),
				1, steps(t, 0, .6, 700, .74, 1300, .88, 1900, 0), 0, t < 1900 || t >= 5400 ? 0 : (5400 - t) / 1000, false, false, false));
		scene(preview, "bossstate-5-shield", BOSSES.get(4), (boss, t) -> say(boss, steps(t, 0, .7, 4000, .6), 2, .3,
				steps(t, 0, 0, 700, .1, 1900, .07, 2600, .04, 3300, 0), 0, false, false, false));
		scene(preview, "bossstate-6-rage", BOSSES.get(10), (boss, t) -> say(boss, .55, 2, .5, 0, 0, t > 1200, false, false));
		scene(preview, "bossstate-7-awaken", BOSSES.get(12), (boss, t) -> say(boss, steps(t, 0, .22, 900, .2, 1300, .62), t < 900 ? 4 : 5, t < 900 ? .5 : -1, 0, 0, false, true, true));
		scene(preview, "bossstate-8-end", BOSSES.get(11), (boss, t) -> say(boss, steps(t, 0, .12, 900, .06, 1500, 0), 4, .3, 0, 0, false, false, false));
		scene(preview, "boss-" + QUEEN.id, QUEEN, BossScenes::reign);
		scene(preview, "queen-1-open", QUEEN, (boss, t) -> queen(1, 1, 0, 0));
		scene(preview, "queen-2-hurt", QUEEN, (boss, t) -> queen(steps(t, 0, .9, 900, .82, 1500, .7, 2100, .62, 2700, .5, 3300, .43),
				1, steps(t, 0, .1, 900, .25, 1500, .4, 2100, .55, 2700, .7, 3300, .82), 0));
		scene(preview, "queen-3-phase", QUEEN, (boss, t) -> queen(steps(t, 0, .89, 800, .82, 1500, .75), t < 1500 ? 1 : 2, .4, 0));
		scene(preview, "queen-4-groggy", QUEEN, (boss, t) -> queen(steps(t, 0, .8, 700, .76, 1300, .72, 1900, .68, 2700, .6, 3500, .52, 4300, .44),
				1, steps(t, 0, .6, 700, .74, 1300, .88, 1900, 0), t < 1900 || t >= 5400 ? 0 : (5400 - t) / 1000));
		scene(preview, "queen-5-awaken", QUEEN, (boss, t) -> queen(steps(t, 0, .22, 400, .2, 4500, .14, 6200, .07), t < 1000 ? 4 : 5, t < 1000 ? .5 : 0, 0));
		scene(preview, "queen-6-end", QUEEN, (boss, t) -> queen(steps(t, 0, .12, 900, .06, 1500, 0), 5, 0, 0));
	}

	/** Twenty-three blows from the first to the last. */
	private static Wire.Boss fight(Boss boss, double t) {
		int blows = (int) Math.clamp((t - 1500) / 480, 0, 23);
		double hp = 1 - blows / 23.0;
		int phase = 1 + (int) boss.bounds.stream().filter(bound -> hp <= bound).count();
		boolean stunned = blows > 8 && blows % 9 < 4;
		return say(boss, hp, phase, blows % 9 / 9.0, 0, stunned ? 60 : 0, false, false, false);
	}

	/** Hers stops for four seconds at a fifth of her health, for then she awakens. */
	private static Wire.Boss reign(Boss boss, double t) {
		double blow = 1500 + 19 * 480;
		double since = t - blow;
		Wire.Boss said = fight(boss, since < 0 ? t : Math.max(blow, t - 4000));
		boolean waking = since >= 0 && since < 4000;
		return queen(waking ? .2 : said.hp(), since < 1370 ? Math.min(4, said.phase()) : 5, since < 0 ? said.stagger() : 0, waking ? 0 : said.stunned());
	}

	private static Wire.Boss queen(double hp, int phase, double stagger, double stunned) {
		return say(QUEEN, hp, phase, stagger, 0, stunned, false, true, false);
	}

	/** The value that follows the last time already reached; {@code list} is time, value, time, value. */
	private static double steps(double t, double... list) {
		double value = list[1];
		for (int i = 0; i < list.length; i += 2) {
			value = t >= list[i] ? list[i + 1] : value;
		}
		return value;
	}

	private static Wire.Boss say(Boss boss, double hp, int phase, double stagger, double shield, double stunned, boolean enraged, boolean awakened, boolean strong) {
		List<Double> bounds = awakened ? AWAKENED : boss.bounds;
		return new Wire.Boss(boss.id, boss.name, hp <= 0 ? "DYING" : "FIGHT", hp, 1, phase, bounds.size() + 1, bounds, strong, awakened, enraged, shield, stagger,
				stunned, boss.traits, false);
	}

	private static void scene(Preview preview, String name, Boss boss, Script script) {
		preview.scene(name, BossBar.WIDTH * ZOOM, BossBar.HEIGHT * ZOOM, (on, seconds) -> {
			double end = seconds * 1000;
			BossBar bar = new BossBar(script.at(boss, 0), 0);
			Pixels picture = new Pixels(BossBar.WIDTH, BossBar.HEIGHT);
			for (double t = 0; t <= end; t += STEP) {
				bar.show(script.at(boss, t), t);
				picture.clear();
				bar.paint(picture, t, false);
			}
			if (bar.over(end)) {
				return;
			}
			on.image(new Image(picture.width, picture.height, picture.argb), 0, 0, picture.width, picture.height, 0, 0, on.width, on.height);
			on.alpha = bar.wordsAlpha(end);
			on.translate(BossBar.MARGIN * ZOOM, 0);
			bar.words().paint(on, ZOOM);
		});
	}
}
