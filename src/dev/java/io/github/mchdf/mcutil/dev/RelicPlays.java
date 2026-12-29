package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.relic.Reins;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the server's part of whole relics on the game's clock, to film them in a world of one's own:
 * {@code tools/play do world 'call io.github.mchdf.mcutil.dev.RelicPlays#heart' 'film heart 9 10'}.
 */
final class RelicPlays {
	private record Cue(double at, Runnable what) {
	}

	private RelicPlays() {
	}

	// ---- 뛰는 심장 ----

	/** Wears the heart, strikes the nearest mob on the beats after 2 seconds, and bursts the heart at 7. */
	static String heart() {
		wear("beating_heart", 0);
		List<Cue> cues = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			int cells = i;
			cues.add(new Cue(1.05 * (i + 1), () -> say("beating_heart", "beat", List.of((double) cells, 5.0), mobs().subList(0, 1))));
		}
		cues.add(new Cue(7, () -> {
			Vec3 at = player().position();
			say("beating_heart", "use", List.of(at.x, at.y, at.z, 7.0, .045), mobs());
		}));
		return play(cues);
	}

	// ---- 피의 붓 ----

	static String ring() {
		return brush(0, 20, at -> new double[] {Math.cos(at * 2 * Math.PI) * .3, Math.sin(at * 2 * Math.PI) * .3});
	}

	static String cut() {
		return brush(1, 12, at -> new double[] {at * 1.2 - .6, 0});
	}

	static String bolt() {
		return brush(2, 12, at -> new double[] {at < .35 ? -at : at > .65 ? 1 - at : at * 2 - 1, .6 - at * 1.2});
	}

	private interface Line {
		double[] at(double done);
	}

	/** Paints for a second with the key held down, {@code down f} beforehand; then the stroke strikes all mobs. */
	private static String brush(int shape, int points, Line line) {
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(0, () -> say("blood_brush", "aim", List.of(), List.of())));
		cues.add(new Cue(1.6, () -> {
			LocalPlayer player = player();
			Vec3 look = player.getLookAngle();
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 up = right.cross(look);
			Vec3 eye = player.getEyePosition();
			List<Double> n = new ArrayList<>(List.of((double) shape, eye.x, eye.y, eye.z));
			for (int i = 0; i < points; i++) {
				double[] at = line.at((double) i / (points - 1));
				Vec3 way = look.add(right.scale(at[0])).add(up.scale(at[1])).normalize();
				n.addAll(List.of(way.x, way.y, way.z));
			}
			say("blood_brush", "draw", n, mobs());
		}));
		double[] pen = {0, 0};
		return play(cues, t -> {
			Reins reins = Reins.held();
			if (reins != null && t > .5 && t < 1.5) {
				double[] at = line.at(t - .5);
				double degrees = 1 / Maths.RAD;
				reins.turn((at[0] - pen[0]) * degrees, -(at[1] - pen[1]) * degrees);
				pen[0] = at[0];
				pen[1] = at[1];
			}
		});
	}

	// ---- 꼭두각시 실 ----

	/** Ties the nearest mob, which stands still here, strikes twice and lets it burst. */
	static String string() {
		List<Integer> puppet = mobs().subList(0, 1);
		return play(List.of(
				new Cue(0, () -> say("puppet_string", "use", List.of(.75, 5.0, .45, 3.1), puppet)),
				new Cue(.75, () -> say("puppet_string", "tie", List.of(), puppet)),
				new Cue(5.75, () -> say("puppet_string", "out", List.of(.45, .55), puppet)),
				new Cue(6.3, () -> {
					Entity mob = Minecraft.getInstance().level.getEntity(puppet.getFirst());
					Vec3 at = mob.position().add(0, mob.getBbHeight() * .6, 0);
					say("puppet_string", "burst", List.of(at.x, at.y, at.z, 3.4), mobs());
				})));
	}

	// ---- 찢어진 지도 ----

	/** Opens a map of the design's rooms, to pick one with the mouse. */
	static String map() {
		wear("torn_map", 0);
		String[][] rooms = {{"0,1", "TREASURE"}, {"1,1", "COMBAT"}, {"2,1", "COMBAT"}, {"3,1", "SHOP"}, {"2,2", "START"}, {"3,2", "COMBAT"}, {"1,0", "SECRET"},
				{"4,1", null}, {"4,0", "BOSS"}};
		String[] doors = {"E", "WEN", "WES", "WES", "N", "N", "S", "WN", "S"};
		List<Wire.Room> list = new ArrayList<>();
		for (int i = 0; i < rooms.length; i++) {
			String[] at = rooms[i][0].split(",");
			list.add(new Wire.Room(Integer.parseInt(at[0]), Integer.parseInt(at[1]), rooms[i][1], i < 7, true, doors[i], ""));
		}
		Session.accept(new Wire.Floor(1, 0, 0, 5, 3, list, 2, List.of()));
		say("torn_map", "open", List.of(), List.of());
		return "open";
	}

	/** Tears the view and turns the player round behind it. */
	static String tear() {
		LocalPlayer player = player();
		Vec3 at = player.position();
		Vec3 to = at.add(Maths.look((player.getYRot() + 180) * Maths.RAD, 0).scale(-6));
		float yaw = player.getYRot() + 180;
		return play(List.of(
				new Cue(0, () -> say("torn_map", "tear", List.of(1.25, at.x, at.y, at.z, to.x, to.y, to.z, (double) yaw), List.of())),
				new Cue(1.25, () -> {
					player.setPos(to);
					player.setYRot(yaw);
					player.setOldPosAndRot();
					say("torn_map", "arrive", List.of(to.x, to.y, to.z, (double) yaw), List.of());
				})));
	}

	// ---- the server's part ----

	private static void wear(String relic, int charge) {
		boolean heart = relic.equals("beating_heart");
		Session.accept(new Wire.Hud(List.of(), 0, 0, new Wire.Relic(relic, "유물", 0, 0, false, charge, heart ? 5 : 0), 0));
	}

	private static void say(String relic, String act, List<Double> n, List<Integer> mobs) {
		Session.accept(new Wire.RelicFx(relic, act, 1, player().getId(), n, mobs, ""));
	}

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	/** All mobs, the nearest first. */
	private static List<Integer> mobs() {
		List<Entity> mobs = new ArrayList<>();
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof Mob) {
				mobs.add(entity);
			}
		}
		mobs.sort(Comparator.comparingDouble(player()::distanceToSqr));
		return mobs.stream().map(Entity::getId).toList();
	}

	private interface Meanwhile {
		void at(double t);
	}

	private static String play(List<Cue> cues) {
		return play(cues, t -> {
		});
	}

	private static String play(List<Cue> cues, Meanwhile meanwhile) {
		List<Cue> left = new ArrayList<>(cues);
		Effects.start(new Effect() {
			@Override
			public boolean step(Scene scene, double dt) {
				while (!left.isEmpty() && left.getFirst().at <= scene.t + 1e-6) {
					left.removeFirst().what.run();
				}
				meanwhile.at(scene.t);
				return !left.isEmpty();
			}

			@Override
			public void draw(Scene scene, Draw d, Post post) {
			}
		}, player().getId());
		return "playing";
	}
}
