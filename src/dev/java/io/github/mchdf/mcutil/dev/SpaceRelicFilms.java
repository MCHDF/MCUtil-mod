package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The design's films of 갈고리 사슬, 검은 별, 되감는 모래시계 and 꿰뚫는 눈, moment for moment, with the server's part played here. They
 * expect the room of {@code tools/relic-room}: {@code tools/play do world < tools/relic-room}, then {@code freeze},
 * {@code call io.github.mchdf.mcutil.dev.SpaceRelicFilms#hook} and {@code film hook 5.4 20}.
 */
final class SpaceRelicFilms {
	/** Where the design's place 0, 0, 0 is: the corner of the room's floor. */
	private static final Vec3 ORIGIN = new Vec3(100, -60, 100);

	private SpaceRelicFilms() {
	}

	/** One thing after another; each part begins at its second and is then played in every step until the next begins. */
	private static final class Film implements Effect {
		private final List<Double> times = new ArrayList<>();
		private final List<Consumer<Double>> parts = new ArrayList<>();
		private final double length;

		private Film(double length) {
			this.length = length;
		}

		/** From this second on, called with the seconds since then; the first time with 0. */
		private Film from(double second, Consumer<Double> part) {
			times.add(second);
			parts.add(part);
			return this;
		}

		private int playing = -1;

		@Override
		public boolean step(Scene scene, double dt) {
			while (playing + 1 < parts.size() && scene.t >= times.get(playing + 1)) {
				parts.get(++playing).accept(0.0);
			}
			if (playing >= 0) {
				parts.get(playing).accept(Math.max(1e-6, scene.t - times.get(playing)));
			}
			return scene.t < length;
		}

		@Override
		public void draw(Scene scene, Draw d, Post post) {
		}
	}

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	private static Vec3 at(double x, double y, double z) {
		return ORIGIN.add(x, y, z);
	}

	private static void put(Vec3 feet) {
		player().setPos(feet);
		player().setOldPosAndRot();
		player().setDeltaMovement(Vec3.ZERO);
	}

	/** Lets the player look at a place, as the design's hand does it. */
	private static void look(Vec3 at) {
		Vec3 way = at.subtract(player().getEyePosition());
		turn((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	private static void turn(float yaw, float pitch) {
		player().setYRot(yaw);
		player().setXRot(pitch);
		player().setOldPosAndRot();
	}

	private static List<Mob> mobs() {
		List<Mob> mobs = new ArrayList<>();
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof Mob mob) {
				mobs.add(mob);
			}
		}
		mobs.sort(Comparator.comparingInt(Entity::getId));
		return mobs;
	}

	private static Mob nearest(Vec3 at) {
		return mobs().stream().min(Comparator.comparingDouble(mob -> mob.distanceToSqr(at))).orElseThrow();
	}

	private static Vec3 chest(Entity mob) {
		return mob.position().add(0, mob.getBbHeight() * .55, 0);
	}

	private static void say(String relic, String act, int cast, List<Double> n, List<Integer> mobs, String text) {
		Session.accept(new Wire.RelicFx(relic, act, cast, player().getId(), n, mobs, text));
	}

	/** Says by the HUD's clock when it began, to find the sounds of the film in what {@code heard} answers. */
	private static String play(Film film) {
		Effects.clear();
		Effects.start(film, player().getId());
		return String.format(Locale.ROOT, "playing from %.3f", Hud.now());
	}

	/** Pulls the skeleton at the back, then flies to the wall, falls down there and looks back into the room. */
	static String hook() {
		put(at(9.5, 0, 15));
		Mob caught = nearest(at(13.6, 0, 4.4));
		Vec3 from = caught.position();
		Vec3 chest = chest(caught);
		look(chest);
		double flight = Math.round(chest.distanceTo(player().getEyePosition()) / 46 * 20) / 20.0;
		Vec3 ahead = chest.subtract(player().position()).multiply(1, 0, 1).normalize();
		Vec3 to = player().position().add(ahead.scale(2.3));
		Vec3 wall = at(4, 5.6, 0);
		double far = wall.distanceTo(at(9.5, 1.62, 15));
		double wallFlight = Math.round(far / 46 * 20) / 20.0;
		double move = .2 + far * .035;
		Vec3 goal = at(4, 4.1, .9);
		Vec3 start = at(9.5, 0, 15);
		return play(new Film(6.5)
				.from(.9, t -> once(t, () -> say("chain_hook", "aim", 1, List.of(), List.of(), null)))
				.from(1.8, t -> once(t, () -> say("chain_hook", "throw", 1, List.of(0.0, chest.x, chest.y, chest.z, 0.0, 0.0, 0.0, flight, .35),
						List.of(caught.getId()), null)))
				.from(1.8 + flight, t -> once(t, () -> {
					RelicPlays.strike(caught, Vec3.ZERO);
					say("chain_hook", "hit", 1, List.of(chest.x, chest.y, chest.z), List.of(caught.getId()), null);
				}))
				.from(1.9 + flight, t -> RelicPlays.put(caught, along(from, to, t / .35, 1.1)))
				.from(2.25 + flight, t -> once(t, () -> say("chain_hook", "land", 1, List.of(to.x, to.y, to.z), List.of(caught.getId()), null)))
				.from(2.9, t -> look(Maths.mix(chest, wall, Maths.ease(t / .5))))
				.from(3.6, t -> once(t, () -> say("chain_hook", "aim", 2, List.of(), List.of(), null)))
				.from(4.5, t -> once(t, () -> say("chain_hook", "throw", 2, List.of(1.0, wall.x, wall.y, wall.z, 0.0, 0.0, 1.0, wallFlight, move), List.of(), null)))
				.from(4.5 + wallFlight, t -> once(t, () -> say("chain_hook", "hit", 2, List.of(wall.x, wall.y, wall.z), List.of(), null)))
				.from(4.6 + wallFlight, t -> put(along(start, goal, t / move, .5)))
				.from(4.6 + wallFlight + move, t -> {
					once(t, () -> say("chain_hook", "land", 2, List.of(goal.x, goal.y, goal.z), List.of(), null));
					put(new Vec3(goal.x, Math.max(ORIGIN.y, goal.y - 14 * t * t), goal.z));
					double round = Maths.ease((t - .15) / .6);
					turn((float) (180 + Math.toDegrees(Math.atan2(4 - 9.5, 15)) + 165 * round), (float) Maths.lerp(-14, 5, round));
				}));
	}

	/** Throws the star between six mobs, which it whirls about and flings away. */
	static String star() {
		put(at(9.5, 0, 15.6));
		List<Mob> mobs = mobs();
		List<Integer> ids = mobs.stream().map(Entity::getId).toList();
		Vec3 look = Maths.look(0, .10);
		Vec3 start = at(9.5, 1.42, 15.6).add(look.scale(.5));
		Vec3 speed = look.scale(20.7).add(0, 2.7, 0);
		Vec3 end = start;
		int flight = 0;
		for (Vec3 next = start; next.y >= ORIGIN.y + .5; flight++) {
			end = next;
			double t = (flight + 1) / 20.0;
			next = start.add(speed.scale(t)).add(0, -29.16 * t * t / 2, 0);
		}
		Vec3 last = end;
		Vec3 star = new Vec3(end.x, Math.max(end.y, ORIGIN.y + 1.9), end.z);
		double seconds = (flight - 1) / 20.0;
		double open = 1.7 + seconds + .05;
		double[] before = {0};
		return play(new Film(6.6)
				.from(0, t -> turn(180 - 6, -2))
				.from(.7, t -> once(t, () -> say("black_star", "aim", 1, List.of(), List.of(), null)))
				.from(1, t -> turn(180, -6))
				.from(1.7, t -> once(t, () -> say("black_star", "throw", 1,
						List.of(start.x, start.y, start.z, speed.x, speed.y, speed.z, 29.16, last.x, last.y, last.z, seconds), List.of(), null)))
				.from(open, t -> {
					once(t, () -> {
						turn(180, 0);
						say("black_star", "open", 1, List.of(star.x, star.y, star.z, 3.0, 7.0), List.of(), null);
						say("black_star", "pull", 1, List.of(), ids, null);
					});
					double dt = t - before[0];
					if (Math.floor(t - .05) > Math.floor(before[0] - .05)) {
						PluginSounds.play(star, SoundEvents.BEACON_AMBIENT, 1.2, .5 + t / 4);
					}
					before[0] = t;
					for (int i = 0; i < mobs.size(); i++) {
						whirl(mobs.get(i), star, t, dt, i);
					}
				})
				.from(open + 3.05, t -> once(t, () -> {
					mobs.forEach(mob -> RelicPlays.strike(mob, Vec3.ZERO));
					say("black_star", "burst", 1, List.of(star.x, star.y, star.z, 7.0), ids, null);
				})));
	}

	private static void whirl(Mob mob, Vec3 star, double t, double dt, int i) {
		double dx = star.x - mob.getX();
		double dz = star.z - mob.getZ();
		double far = Math.hypot(dx, dz);
		double u = dt * (1 + t * .5);
		double pull = far > .95 ? 2.4 : 0;
		double round = 3.6 / Math.max(.8, far);
		double y = Maths.lerp(mob.getY(), ORIGIN.y + 1 + Math.sin(i * 2 + t * 2) * .5, Math.min(1, dt * 1.6));
		RelicPlays.put(mob, new Vec3(mob.getX() + (dx / far * pull - dz / far * round) * u, y, mob.getZ() + (dz / far * pull + dx / far * round) * u));
	}

	/** Walks backwards for five seconds, is hurt on the way, and winds back. Wants a Hud message that puts the relic on. */
	static String glass() {
		put(at(9.5, 0, 7.4));
		turn(180, 3);
		player().setHealth(20);
		List<Vec3> way = new ArrayList<>();
		double[] before = {0};
		return play(new Film(7)
				.from(0, t -> {
					double dt = t - before[0];
					before[0] = t;
					if (t < 4.6) {
						put(player().position().add(Math.sin(t * 1.6) * .12 * 4.3 * dt, 0, .44 * 4.3 * dt));
					}
					if (t > 1.3) {
						way.add(player().position());
					}
					if (t > 3) {
						player().setHealth(9);
					}
				})
				.from(5.3, t -> once(t, () -> {
					List<Double> n = new ArrayList<>(List.of(.95, .5, 9.0, 20.0));
					for (int i = 0; i < 20; i++) {
						Vec3 at = way.get((way.size() - 1) * (19 - i) / 19);
						n.addAll(List.of(at.x, at.y, at.z, 180.0, 3.0));
					}
					say("rewind_glass", "use", 1, n, List.of(), null);
				}))
				.from(5.8, t -> once(t, () -> put(way.getFirst())))
				.from(6.25, t -> once(t, () -> say("rewind_glass", "land", 1, List.of(way.getFirst().x, way.getFirst().y, way.getFirst().z, 20.0), List.of(), null))));
	}

	/** Looks into the room north of this one, then finds the secret one in the west. */
	static String eye() {
		put(at(9.5, 0, 11));
		turn(180, 1);
		List<Double> room = List.of(0.0, 1.0, 99.0, -61.0, 78.0, 104.6, -60.0, 92.0, 107.2, -60.0, 91.0, 111.0, -60.0, 91.4, 109.0, -60.0, 88.6, 113.4, -60.0, 89.6);
		return play(new Film(8.2)
				.from(.9, t -> once(t, () -> say("piercing_eye", "aim", 1, List.of(), List.of(), null)))
				.from(1.1, t -> once(t, () -> say("piercing_eye", "see", 1, room, List.of(),
						"전투 방 · 몹 5\nskeleton\nzombie\nzombie*\nwither_skeleton\nskeleton")))
				.from(1.15, t -> sweep(164, 3))
				.from(2.2, t -> sweep(192, 3))
				.from(3.6, t -> sweep(91, 3))
				.from(4, t -> once(t, () -> {
					say("piercing_eye", "see", 1, List.of(3.0, 2.0, 78.0, -61.0, 99.0), List.of(), "숨은 비밀 방");
					say("piercing_eye", "found", 1, List.of(3.0), List.of(), null);
				}))
				.from(4.05, t -> sweep(91, 3))
				.from(6.8, t -> sweep(128, 0))
				.from(7, t -> once(t, () -> say("piercing_eye", "end", 1, List.of(), List.of(), null))));
	}

	/** Turns the look a little further towards there. */
	private static void sweep(float yaw, float pitch) {
		LocalPlayer player = player();
		turn(player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot()) * .1f, player.getXRot() + (pitch - player.getXRot()) * .1f);
	}

	private static void once(double t, Runnable what) {
		if (t == 0) {
			what.run();
		}
	}

	private static Vec3 along(Vec3 from, Vec3 to, double done, double hop) {
		double e = Maths.ease(done);
		return Maths.mix(from, to, e).add(0, Math.sin(e * Math.PI) * hop, 0);
	}
}
