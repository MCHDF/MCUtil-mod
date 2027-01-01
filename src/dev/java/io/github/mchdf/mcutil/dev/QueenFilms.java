package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * The fight of 공허의 여왕 with the plugin's part played here, by the clock the pictures go by: after her entrance every act once, in the
 * order in which they come in a fight, and somebody who strikes back what can be struck. Whoever begins it later on is told what a
 * player is told who comes in later.
 */
final class QueenFilms {
	/**
	 * Something the plugin says so many seconds after her entrance has begun.
	 *
	 * @param lasts for how many seconds more whoever comes in is told of it too
	 * @param hour which crystal falls, or -1 if this is about something else
	 * @param n its numbers, by where the player stands then
	 */
	private record News(double at, double lasts, int hour, String act, BiFunction<Double, Double, List<Double>> n) {
		private News(double at, double lasts, String act, BiFunction<Double, Double, List<Double>> n) {
			this(at, lasts, -1, act, n);
		}

		/** The same, but over at the latest then. */
		private News until(double end) {
			return new News(at, Math.min(lasts, end - at), hour, act, n);
		}
	}

	private static final Wire.Boss NO_BAR = new Wire.Boss(null, null, null, 0, 0, 0, 0, List.of(), false, false, false, -1, -1, 0, List.of(), false);
	private static final double HEALTH = 960;
	private static final List<Double> BOUNDS = List.of(.75, .5, .25, .2);
	/** Her health at the beginning of each act after the entrance, and at the end of the last one. */
	private static final double[] HEALTHS = {1, .9, .74, .5, .45, .2, .2, .165, .13, .1, .045, 0, 0};
	private static @Nullable QueenFilms playing;

	private final QueenActs.Room room;
	private final double began;
	private final List<News> news = new ArrayList<>();
	private int count;
	private Wire.@Nullable Boss told;

	static {
		LevelExtractionEvents.END_EXTRACTION.register(context -> {
			if (playing != null) {
				playing.tell();
			}
		});
	}

	private QueenFilms(QueenActs.Room room, double age) {
		this.room = room;
		began = Hud.now() - age;
		for (Act act : Act.values()) {
			happen(act, begins(act));
		}
		news.sort(Comparator.comparingDouble(News::at));
		news.removeIf(one -> one.at + one.lasts < age);
	}

	/** Begins the fight for a room and her body in it, {@code age} seconds after her entrance has begun. */
	static void play(Wire.Entrance entrance) {
		over();
		Session.accept(entrance);
		playing = new QueenFilms(QueenActs.Room.of(entrance.roomX(), entrance.roomY(), entrance.roomZ(), entrance.size(), entrance.towardX(), entrance.towardZ()),
				entrance.age());
		playing.tell();
	}

	/** She is dead, or everybody else. */
	static void over() {
		playing = null;
		Session.accept(NO_BAR);
		Session.accept(new Wire.Entrance(null, false, List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
		Session.accept(new Wire.BossAct(null, null, 0, 0, List.of()));
	}

	/** When an act begins, or when all is over for null. */
	static double begins(@Nullable Act act) {
		double at = 0;
		for (Act one : Act.values()) {
			if (one == act) {
				break;
			}
			at += one.seconds;
		}
		return at;
	}

	private void tell() {
		double now = Hud.now() - began;
		if (now >= begins(null)) {
			over();
			return;
		}
		Act act = Act.OPEN;
		for (Act one : Act.values()) {
			act = begins(one) <= now ? one : act;
		}
		Wire.Boss bar = bar(act, now - begins(act));
		if (!bar.equals(told)) {
			told = bar;
			Session.accept(bar);
		}
		if (act.ordinal() > Act.GREET.ordinal() && count != act.ordinal()) {
			count = act.ordinal();
			Session.accept(new Wire.BossAct(QueenActs.ID, act.name(), count, now - begins(act), act == Act.BELLS ? List.of(0.0) : List.of()));
		}
		var player = Minecraft.getInstance().player;
		while (!news.isEmpty() && news.getFirst().at <= now) {
			News one = news.removeFirst();
			Session.accept(new Wire.BossFx(QueenActs.ID, one.act, now - one.at, one.n.apply(room.roomX(player.getX(), player.getZ()), room.roomZ(player.getX(), player.getZ())),
					one.act.equals("drop") || one.act.equals("star") ? -1 : player.getId()));
		}
	}

	private static Wire.Boss bar(Act act, double a) {
		int fought = act.ordinal() - Act.BELLS.ordinal();
		// In steps, as blows would take it from her.
		double hp = fought < 0 ? 1 : QueenActs.lerp(HEALTHS[fought], HEALTHS[fought + 1], Math.floor(QueenActs.ramp(a, 1.5, act.seconds - .5) * 8) / 8);
		boolean awake = act.awake() && (act != Act.AWAKEN || a > 1.37);
		int phase = awake ? 5 : 1 + (int) BOUNDS.stream().limit(3).filter(bound -> hp <= bound).count();
		boolean bare = act == Act.HEART && QueenActs.heartBare(a) > QueenActs.HEART_OPEN;
		return new Wire.Boss(QueenActs.ID, "공허의 여왕", act == Act.SLEEP ? "DYING" : fought < 0 ? "INTRO" : "FIGHT", hp * HEALTH, HEALTH, phase, 5, BOUNDS, false, true,
				false, -1, awake ? -1 : act == Act.BELLS && a > 7 ? 1 / 3.0 : 0, bare ? 6 : 0, List.of(), false);
	}

	// ---- what happens in each act ----

	private void happen(Act act, double begins) {
		switch (act) {
			case BELLS -> {
				for (int i = 0; i < QueenActs.HOURS - 1; i++) {
					drop(begins + QueenActs.bellAt(i), i, QueenActs.hourX(i), QueenActs.hourZ(i), QueenActs.bellFalls(i), QueenActs.bellStays(i));
				}
				int last = QueenActs.HOURS - 1;
				double falls = QueenActs.bellFalls(last);
				double stays = QueenActs.bellStays(last);
				news.add(new News(begins + QueenActs.bellAt(last), falls + stays, last, "drop",
						(x, z) -> numbers(last, QueenActs.aimX(x), QueenActs.aimZ(z, QueenActs.BELL_LEAST_Z), falls, stays)));
				back(begins + 7.1, last);
				back(begins + 7.9, 4);
			}
			case FOLD -> {
				double at = begins + QueenActs.BOX_AT;
				news.add(new News(at, 3.35, "box", (x, z) -> place(QueenActs.boxX(x), QueenActs.boxZ(z), List.of())));
				news.add(new News(at + 3.35, 1.7, "open", (x, z) -> place(QueenActs.boxX(x), QueenActs.boxZ(z), List.of(0.0))));
			}
			case HEART -> heart(begins, 2.4, 7.3, QueenActs.HEART_Y, 7.2 + QueenActs.HEART_AHEAD);
			case STAR -> {
				for (int i = 0; i < 3; i++) {
					back(begins + QueenActs.STAR_ENDS + .45 + i * .6, 5 + i);
				}
			}
			case PETALS -> {
				for (double at = 2.1; at < 8; at += .9) {
					strike(begins, at);
				}
			}
			case RAIN -> {
				for (QueenActs.Star star : QueenActs.STARS) {
					double at = begins + star.from();
					if (star.crystal() >= 0) {
						drop(at, star.crystal(), star.x(), star.z(), QueenActs.STAR_FALLS, QueenActs.STAYS);
					} else if (star.aimed()) {
						news.add(new News(at, QueenActs.STAR_FALLS + 1.25, "star", (x, z) -> numbers(star.slot(), QueenActs.starAim(x), QueenActs.starAim(z))));
					}
				}
				back(begins + 6.9, 3);
				back(begins + 7.7, 5);
				back(begins + 8.4, 6);
			}
			case HORIZON -> heart(begins, 6.7, 8.2, QueenActs.HORIZON_HEART_Y, QueenActs.MIDDLE);
			case HANDS -> {
				for (QueenActs.Beside one : QueenActs.BESIDE) {
					news.add(new News(begins + one.at(), QueenActs.BESIDE_FALLS + QueenActs.BESIDE_STAYS, one.crystal(), "drop", (x, z) -> numbers(one.crystal(),
							QueenActs.aimX(x + one.x()), QueenActs.aimZ(z + one.z(), QueenActs.BESIDE_LEAST_Z), QueenActs.BESIDE_FALLS, QueenActs.BESIDE_STAYS)));
					back(begins + one.at() + 2.3, one.crystal());
				}
			}
			default -> {
			}
		}
	}

	private void drop(double at, int hour, double x, double z, double falls, double stays) {
		news.add(new News(at, falls + stays, hour, "drop", (mine, my) -> numbers(hour, x, z, falls, stays)));
	}

	private void back(double at, int hour) {
		news.replaceAll(one -> one.hour == hour && one.at < at ? one.until(at) : one);
		news.add(new News(at, QueenActs.BACK + QueenActs.AWAY + QueenActs.HOMEWARD, "back", (x, z) -> List.of((double) hour)));
	}

	/** Blows on her heart, one after the other. */
	private void heart(double begins, double from, double to, double y, double z) {
		for (double at = from; at < to; at += .55) {
			news.add(new News(begins + at, .3, "heart", (mine, my) -> List.of(room.worldX(QueenActs.MIDDLE, z), room.floorY() + y, room.worldZ(QueenActs.MIDDLE, z))));
		}
	}

	/** The teal petal over the floor that is nearest to the player then flies back. */
	private void strike(double begins, double a) {
		news.add(new News(begins + a, QueenActs.PETAL_BACK, "petal", (x, z) -> QueenActs.PETALS.stream().filter(petal -> petal.calm() && petal.out(a) >= 0)
				.min(Comparator.comparingDouble(petal -> Math.hypot(petal.x(petal.out(a)) - x, petal.z(petal.out(a)) - z)))
				.map(petal -> List.of((double) petal.id(), 1.0)).orElse(List.of(-1.0, 1.0))));
	}

	/** A number, a place in the room as one in the world, and what comes after it. */
	private List<Double> numbers(double first, double x, double z, double... more) {
		List<Double> all = new ArrayList<>(List.of(first, room.worldX(x, z), room.worldZ(x, z)));
		for (double one : more) {
			all.add(one);
		}
		return all;
	}

	private List<Double> place(double x, double z, List<Double> more) {
		List<Double> all = new ArrayList<>(List.of(room.worldX(x, z), room.worldZ(x, z)));
		all.addAll(more);
		return all;
	}
}
