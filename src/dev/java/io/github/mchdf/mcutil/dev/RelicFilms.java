package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * The plugin's old relics played without a server, to be filmed beside the design: {@code tools/play do freeze 'call
 * io.github.mchdf.mcutil.dev.RelicFilms#gust' 'film gust 2 20' thaw}. Each begins with the key, at 0 s, and strikes the
 * mobs that stand around the player; only the server's part is played here.
 */
final class RelicFilms {
	private static final Map<Entity, Vec3> THROWN = new HashMap<>();
	private static String relic;

	/** Something the server does so many seconds after the key. */
	private record Cue(double at, Runnable what) {
	}

	private RelicFilms() {
	}

	static String gust() {
		Vec3 from = player().position();
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(0, () -> say("use", List.of(), from.x, from.y, from.z, 5, 1)));
		for (Mob mob : mobs()) {
			double away = mob.position().subtract(from).horizontalDistance();
			if (away < 5) {
				cues.add(new Cue(1 - Math.cbrt(1 - away / 5), () -> {
					say("hit", List.of(mob));
					Vec3 out = Maths.unit(mob.position().subtract(from).multiply(1, 0, 1));
					mob.hurtTime = 8;
					THROWN.put(mob, out.scale(9).add(0, 11, 0));
				}));
			}
		}
		return play("gust_rod", cues);
	}

	static String echo() {
		Vec3 from = player().position().add(0, .8, 0);
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(0, () -> say("use", List.of(), from.x, from.y, from.z, 13, 8, 2, 5)));
		for (Mob mob : mobs()) {
			cues.add(new Cue(mob.position().distanceTo(from) / 13, () -> say("heard", List.of(mob))));
		}
		for (int i = 1; i <= 5; i++) {
			int count = i;
			cues.add(new Cue(i * 2, () -> say("ring", mobs(), count, 5)));
		}
		return play("echo_shard", cues);
	}

	static String thorns() {
		return play("thorn_shell", List.of(new Cue(0, () -> say("use", List.of(), 3)),
				new Cue(1.65, () -> say("block", List.of(mobs().get(0)), 3)),
				new Cue(2.1, () -> say("block", List.of(mobs().get(1)), 3)),
				new Cue(2.5, () -> say("block", List.of(), 3))));
	}

	static String tear() {
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(0, () -> say("use", List.of(), 5)));
		for (double at : new double[] {.7, 1.2, 1.7, 2.3, 2.9, 3.5}) {
			cues.add(new Cue(at, () -> {
				swing();
				for (Mob mob : mobs().subList(0, 2)) {
					Vec3 chest = mob.position().add(0, mob.getBbHeight() * .55, 0);
					mob.hurtTime = 8;
					say("flow", List.of(mob), 1, chest.x, chest.y, chest.z);
				}
			}));
		}
		return play("blood_tear", cues);
	}

	static String idol() {
		Vec3 at = player().position().add(Maths.look((player().getYRot() + 180) * Maths.RAD, 0).scale(5.4));
		return play("greed_idol", List.of(new Cue(0, () -> say("use", List.of(), at.x, at.y, at.z, 30, 2.7)), new Cue(2.7, () -> say("heal", List.of(), 12))));
	}

	/** Cuts short whatever is playing, as the plugin does when the player goes down. */
	static String cut() {
		for (String id : List.of("charge_horn", "gust_rod", "echo_shard", "thorn_shell", "blood_tear", "greed_idol", "stopped_clock", "lightning_rod",
				"chain_hook", "tumbling_weight", "blood_brush", "rewind_glass", "puppet_string", "beating_heart", "torn_map", "black_star")) {
			relic = id;
			say("end", List.of());
		}
		return "cut";
	}

	static String clock() {
		Vec3 at = player().position();
		List<Mob> still = mobs();
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(0, () -> say("use", List.of(), at.x, at.y, at.z, 8, .55, 3, 1)));
		cues.add(new Cue(.55, () -> say("stop", still, still.stream().mapToDouble(mob -> 3).toArray())));
		for (double when : new double[] {1.7, 2.15, 2.6, 3.05}) {
			cues.add(new Cue(when, () -> {
				swing();
				say("cut", List.of(still.get(0)), 8);
				say("cut", List.of(still.get(1)), 8);
			}));
		}
		cues.add(new Cue(3.55, () -> say("go", still.subList(0, 2))));
		return play("stopped_clock", cues);
	}

	/** Aims for 1.4 seconds, then the sky comes down where the player looks. */
	static String rod() {
		return play("lightning_rod", List.of(new Cue(0, () -> say("aim", List.of())), new Cue(1.4, () -> {
			Mob mob = mobs().getFirst();
			say("fall", List.of(), mob.getX(), mob.getY(), mob.getZ(), .3, .4, 3, 2);
		}), new Cue(1.7, () -> strike(0)), new Cue(2.1, () -> strike(1)), new Cue(2.5, () -> strike(2))));
	}

	private static void strike(int number) {
		Mob mark = mobs().getFirst();
		List<Mob> hit = mobs().stream().filter(mob -> mob.distanceTo(mark) < 2).toList();
		hit.forEach(mob -> mob.hurtTime = 8);
		say("strike", hit, number, mark.getX(), mark.getY(), mark.getZ());
	}

	// ---- the stage ----

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	private static void swing() {
		player().swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
	}

	/** Those around the player, the nearest first. */
	private static List<Mob> mobs() {
		return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
				.filter(Mob.class::isInstance).map(Mob.class::cast).filter(LivingEntity::isAlive)
				.sorted(Comparator.comparingDouble(mob -> mob.distanceToSqr(player()))).toList();
	}

	private static void say(String act, List<Mob> mobs, double... n) {
		List<Double> numbers = new ArrayList<>();
		for (double number : n) {
			numbers.add(number);
		}
		Session.accept(new Wire.RelicFx(relic, act, 1, player().getId(), numbers, mobs.stream().map(Entity::getId).toList(), null));
	}

	private static String play(String id, List<Cue> cues) {
		relic = id;
		THROWN.clear();
		List<Cue> left = new ArrayList<>(cues);
		Consumer<Double> pass = dt -> THROWN.entrySet().removeIf(entry -> fly(entry.getKey(), entry, dt));
		Effects.start(new Effect() {
			@Override
			public boolean step(Scene scene, double dt) {
				for (Cue cue : List.copyOf(left)) {
					if (cue.at <= scene.t) {
						left.remove(cue);
						cue.what.run();
					}
				}
				pass.accept(dt);
				return !left.isEmpty() || !THROWN.isEmpty();
			}

			@Override
			public void draw(Scene scene, Draw d, Post post) {
			}
		}, player().getId());
		return "playing";
	}

	/** Moves a thrown mob as the design does, and says whether it is down again. */
	private static boolean fly(Entity mob, Map.Entry<Entity, Vec3> speed, double dt) {
		Vec3 v = speed.getValue().add(0, -20 * dt, 0);
		Vec3 to = mob.position().add(v.scale(dt));
		double floor = -60;
		mob.setPos(to.x, Math.max(floor, to.y), to.z);
		mob.setOldPosAndRot();
		// Every three seconds the server repeats where a mob is, as a step from here: without this it would be put back.
		mob.getPositionCodec().setBase(mob.position());
		speed.setValue(v);
		return to.y <= floor;
	}
}
