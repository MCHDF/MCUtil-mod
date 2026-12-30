package io.github.mchdf.mcutil.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.relic.Reins;
import io.github.mchdf.mcutil.net.Wire;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the server's part of whole relics on the game's clock, and the player's with them, to film them in the rooms of
 * {@code tools/relic-room}: {@code tools/play do freeze 'call io.github.mchdf.mcutil.dev.RelicPlays#heart' 'film heart 9 30'
 * thaw}. The mobs are those that stand there, the nearest first; every play moves them, so they are summoned anew for the next.
 */
final class RelicPlays {
	/** From one stroke of the brush to the next. */
	private static final double STROKE = 3.2;
	private static final double FALL = 20;

	private record Cue(double at, Runnable what) {
	}

	private RelicPlays() {
	}

	// ---- 뛰는 심장 ----

	/** Wears the heart, strikes the nearest mob on the beats after 2 seconds, and bursts the heart at 7. */
	static String heart() {
		Effects.clear();
		wear("beating_heart", "뛰는 심장", 0);
		List<Cue> cues = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			int cells = i;
			cues.add(new Cue(1.05 * (i + 1), () -> {
				Mob mob = mobs().getFirst();
				swing();
				strike(mob, Vec3.ZERO);
				wear("beating_heart", "뛰는 심장", cells);
				say("beating_heart", "beat", List.of((double) cells, 5.0), List.of(mob));
			}));
		}
		cues.add(new Cue(7, () -> {
			Vec3 at = player().position();
			wear("beating_heart", "뛰는 심장", 0);
			say("beating_heart", "use", List.of(at.x, at.y, at.z, 7.0, .045), mobs());
		}));
		for (Mob mob : mobs()) {
			double away = mob.distanceTo(player());
			cues.add(new Cue(7 + .045 * away, () -> strike(mob, away(player().position(), mob).scale(5).add(0, 6.5, 0))));
		}
		return play(cues);
	}

	// ---- 피의 붓 ----

	/** A figure painted from the crosshair on, where the look has to be for it to go round or through the mobs. */
	private enum Figure {
		RING(19) {
			@Override
			double[] at(double done) {
				double h = (done - .25) * Maths.TAU;
				return new double[] {-Math.cos(h) * .47, (Math.sin(h) + 1) * .24};
			}
		},
		CUT(5) {
			@Override
			double[] at(double done) {
				double along = along(done, 0, 0, .35, -1, 1, 1);
				return new double[] {along * .7, along * .09};
			}
		},
		BOLT(19) {
			@Override
			double[] at(double done) {
				return new double[] {along(done, 0, 0, .3, .38, .65, -.36, 1, .09), along(done, 0, 0, .3, .18, .65, .26, 1, .52)};
			}
		};

		private final double pitch;

		Figure(double pitch) {
			this.pitch = pitch;
		}

		/** To the right and upwards, one block away from the eyes. */
		abstract double[] at(double done);
	}

	static String ring() {
		return paint(Figure.RING);
	}

	static String cut() {
		return paint(Figure.CUT);
	}

	static String bolt() {
		return paint(Figure.BOLT);
	}

	/** All three figures, one after another. */
	static String paint() {
		return paint(Figure.values());
	}

	/** Holds the relic's key and paints with the mouse for a second; each stroke strikes all mobs at 1.6 of its own time. */
	private static String paint(Figure... figures) {
		Effects.clear();
		wear("blood_brush", "피의 붓", 0);
		List<Cue> cues = new ArrayList<>();
		double[] looks = new double[figures.length * 4];
		for (int i = 0; i < figures.length; i++) {
			Figure figure = figures[i];
			double from = i * STROKE;
			looks[i * 4] = from - .5;
			looks[i * 4 + 2] = from + .3;
			looks[i * 4 + 1] = figures[Math.max(0, i - 1)].pitch;
			looks[i * 4 + 3] = figure.pitch;
			cues.add(new Cue(from + .4, () -> key(true)));
			cues.add(new Cue(from + 1.5, () -> key(false)));
			cues.add(new Cue(from + 1.6, () -> stroke(figure)));
			if (figure != Figure.RING) {
				Vec3 push = figure == Figure.CUT ? player().getLookAngle().multiply(1, 0, 1).normalize().scale(3).add(0, 3, 0) : Vec3.ZERO;
				cues.add(new Cue(from + 1.7, () -> mobs().forEach(mob -> strike(mob, push))));
			}
		}
		int[] granted = {0};
		double[] pen = {0, 0};
		return play(cues, t -> {
			player().setXRot((float) along(t, looks));
			player().setOldPosAndRot();
			Reins reins = Reins.held();
			if (reins == null) {
				return;
			}
			int i = (int) (t / STROKE);
			if (granted[0] == i) {
				granted[0]++;
				say("blood_brush", "aim", List.of(), List.of());
				pen[0] = 0;
				pen[1] = 0;
			}
			// A mouse says where it is more often than there are pictures.
			double done = Maths.clamp(t - i * STROKE - .5);
			for (int part = 1; part <= 4; part++) {
				double[] at = figures[i].at(Math.max(0, done - (4 - part) / 120.0));
				reins.turn((at[0] - pen[0]) / Maths.RAD, -(at[1] - pen[1]) / Maths.RAD);
				pen[0] = at[0];
				pen[1] = at[1];
			}
		});
	}

	private static void stroke(Figure figure) {
		LocalPlayer player = player();
		Vec3 look = player.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = right.cross(look);
		Vec3 eye = player.getEyePosition();
		List<Double> n = new ArrayList<>(List.of((double) figure.ordinal(), eye.x, eye.y, eye.z));
		for (int i = 0; i < 40; i++) {
			double[] at = figure.at(i / 39.0);
			Vec3 way = look.add(right.scale(at[0])).add(up.scale(at[1])).normalize();
			n.addAll(List.of(way.x, way.y, way.z));
		}
		if (figure == Figure.RING) {
			mobs().forEach(mob -> strike(mob, Vec3.ZERO));
		}
		say("blood_brush", "draw", n, mobs());
	}

	/** Presses or lets go of the relic's key. */
	private static void key(boolean down) {
		InputConstants.Key key = Minecraft.getInstance().options.keySwapOffhand.getDefaultKey();
		KeyMapping.set(key, down);
		if (down) {
			KeyMapping.click(key);
		}
	}

	// ---- 뒤집는 추 ----

	/** Flicks the weight up, and everybody falls against the ceiling and down again. */
	static String weigh() {
		return weigh(0, .24, 0, -21);
	}

	static String weighDown() {
		return weigh(0, -.24, 0, 9);
	}

	static String weighLeft() {
		return weigh(-.24, .02, -32, -2);
	}

	static String weighRight() {
		return weigh(.24, .02, 32, -2);
	}

	/** Up, but the wither skeletons are bosses that do not fall. */
	static String weighBoss() {
		heavy = mob -> mob instanceof WitherSkeleton;
		return weigh();
	}

	/** Moves the mouse a little to every side and lets go. */
	static String weighNot() {
		return weigh(0, 0, 0, 2);
	}

	private static Predicate<Mob> heavy = mob -> false;

	/** Holds the relic's key from .8 on, flicks the mouse this far at 1.5, in heights of the view, and looks that way afterwards. */
	private static String weigh(double x, double y, double yaw, double pitch) {
		Effects.clear();
		wear("tumbling_weight", "뒤집는 추", 0);
		float ahead = player().getYRot();
		Falling[] falling = {null};
		Predicate<Mob> bosses = heavy;
		heavy = mob -> false;
		double[] pen = {0, 0};
		boolean[] granted = {false};
		boolean flicks = x != 0 || y != 0;
		double view = 2 * Math.tan(Minecraft.getInstance().options.fov().get() * Maths.RAD / 2);
		List<Cue> cues = List.of(new Cue(.8, () -> key(true)), new Cue(2.3, () -> key(false)),
				new Cue(2.35, () -> {
					if (!flicks) {
						say("tumbling_weight", "end", List.of(), List.of());
					}
				}), new Cue(6.5, () -> {
				}));
		return play(cues, t -> {
			player().setYRot(ahead + (float) along(t, 1.9, 0, 2.5, yaw));
			player().setXRot((float) along(t, 0, 2, 1.9, 2, 2.5, pitch, 3.9, pitch, 4.5, 6));
			player().setOldPosAndRot();
			if (falling[0] != null) {
				falling[0].at(t);
			}
			Reins reins = Reins.held();
			if (reins == null) {
				return;
			}
			if (!granted[0]) {
				granted[0] = true;
				say("tumbling_weight", "aim", List.of(), List.of());
				say("tumbling_weight", "heavy", List.of(), mobs().stream().filter(bosses).toList());
			}
			double done = Maths.ease((t - 1.35) / .5);
			double[] to = flicks ? new double[] {x * done, y * done}
					: new double[] {along(t, 1, 0, 1.2, -.08, 1.5, .08, 1.8, 0), along(t, 1.5, 0, 1.8, .09, 2.1, -.09)};
			reins.turn((to[0] - pen[0]) * view / Maths.RAD, -(to[1] - pen[1]) * view / Maths.RAD);
			pen[0] = to[0];
			pen[1] = to[1];
			if (falling[0] == null && Math.hypot(to[0], to[1]) > .14) {
				Vec3 side = player().getLookAngle().cross(Maths.UP);
				Vec3 way = y * y > x * x ? new Vec3(0, Math.signum(y), 0) : Math.abs(side.x) > Math.abs(side.z)
						? new Vec3(Math.signum(side.x * x), 0, 0) : new Vec3(0, 0, Math.signum(side.z * x));
				falling[0] = new Falling(way, t + .05, bosses);
			}
		});
	}

	/** Lets every mob near fall as the plugin does, in ticks, and says so. */
	private static final class Falling {
		private static final double SECONDS = 2;

		private final Vec3 pull;
		private final double began;
		private final List<Mob> bosses;
		private final List<Mob> mobs;
		private final List<Vec3> from;
		private final List<Vec3> places;
		private final List<Double> flights = new ArrayList<>();
		private final List<Mob> flying;
		private final List<Mob> dropping = new ArrayList<>();
		private boolean told;
		private boolean over;

		private Falling(Vec3 pull, double began, Predicate<Mob> heavy) {
			this.pull = pull;
			this.began = began;
			List<Mob> near = mobs().stream().filter(mob -> mob.distanceTo(player()) < 9).toList();
			bosses = near.stream().filter(heavy).toList();
			mobs = near.stream().filter(heavy.negate()).toList();
			from = mobs.stream().map(Entity::position).toList();
			flying = new ArrayList<>(mobs);
			places = mobs.stream().map(this::place).toList();
			for (int i = 0; i < mobs.size(); i++) {
				double way = Math.abs(feet(i).subtract(from.get(i)).dot(pull));
				flights.add(pull.y < 0 ? .1 : Math.sqrt(2 * way / (25 * (.86 + .26 * (i * .618034 % 1)))));
			}
		}

		/** Where its soles hit. */
		private Vec3 place(Mob mob) {
			Vec3 middle = mob.position().add(0, mob.getBbHeight() / 2, 0);
			Vec3 met = Maths.add(middle, pull, Ground.wall(middle, pull, 24));
			double part = mob.getId() * .618034;
			return pull.y != 0 ? met : new Vec3(met.x, mob.getY() + .6 + 2.9 * (part - Math.floor(part)), met.z);
		}

		/** Where that mob stands meanwhile, upright, as the server knows no other way. */
		private Vec3 feet(int i) {
			Mob mob = mobs.get(i);
			Vec3 place = places.get(i);
			return pull.y != 0 ? place.subtract(0, pull.y > 0 ? mob.getBbHeight() : 0, 0)
					: place.subtract(pull.scale(mob.getBbWidth() / 2)).add(0, -Math.min(place.y - from.get(i).y, mob.getBbHeight() / 2), 0);
		}

		private void at(double t) {
			double age = Math.floor((t - began) * 20) / 20;
			if (age < 0) {
				return;
			}
			if (!told) {
				told = true;
				Vec3 me = player().position();
				List<Double> n = new ArrayList<>(List.of(me.x, me.y, me.z, 9.0, pull.x, pull.y, pull.z, SECONDS));
				for (int i = 0; i < mobs.size(); i++) {
					n.addAll(List.of(places.get(i).x, places.get(i).y, places.get(i).z, flights.get(i)));
				}
				say("tumbling_weight", "fall", n, mobs);
				if (!bosses.isEmpty()) {
					bosses.forEach(mob -> strike(mob, Vec3.ZERO));
					say("tumbling_weight", "tug", List.of(), bosses);
				}
			}
			if (age < SECONDS) {
				fall(age);
			} else {
				back(age - SECONDS);
			}
		}

		private void fall(double age) {
			List<Mob> hit = new ArrayList<>();
			for (int i = 0; i < mobs.size(); i++) {
				double u = Maths.clamp(Math.pow((age - .05) / flights.get(i), 2));
				Vec3 way = feet(i).subtract(from.get(i));
				double along = way.dot(pull);
				put(mobs.get(i), from.get(i).add(pull.scale(along * u)).add(way.subtract(pull.scale(along)).scale(Maths.out3(u * 1.6))));
				if (age >= flights.get(i) && flying.remove(mobs.get(i))) {
					hit.add(mobs.get(i));
				}
			}
			if (!hit.isEmpty()) {
				hit.forEach(mob -> strike(mob, Vec3.ZERO));
				say("tumbling_weight", "crash", List.of(), hit);
			}
		}

		private void back(double age) {
			if (!over) {
				over = true;
				List<Double> n = new ArrayList<>();
				for (int i = 0; i < mobs.size(); i++) {
					n.add(Math.sqrt(2 * (feet(i).y - from.get(i).y) / 25));
				}
				say("tumbling_weight", "back", n, mobs);
				dropping.addAll(mobs);
			}
			for (int i = 0; i < mobs.size(); i++) {
				Mob mob = mobs.get(i);
				double y = feet(i).y - 12.5 * age * age;
				if (y > from.get(i).y) {
					put(mob, new Vec3(feet(i).x, y, feet(i).z));
				} else if (dropping.remove(mob)) {
					put(mob, new Vec3(feet(i).x, from.get(i).y, feet(i).z));
					if (pull.y > 0) {
						strike(mob, Vec3.ZERO);
					}
				}
			}
		}
	}

	// ---- 꼭두각시 실 ----

	/** Ties the nearest mob, walks it to the two next ones to strike them, looks back at the player, and lets it burst. */
	static String string() {
		Effects.clear();
		wear("puppet_string", "꼭두각시 실", 0);
		List<Mob> mobs = mobs();
		Mob puppet = mobs.getFirst();
		Mob first = mobs.stream().skip(1).min(Comparator.comparingDouble(mob -> Math.abs(mob.getX() - puppet.getX()))).orElseThrow();
		Mob second = mobs.stream().filter(mob -> mob != puppet && mob != first).max(Comparator.comparingDouble(Entity::getX)).orElseThrow();
		Vec3 start = puppet.position();
		Vec3 one = first.position().add(away(first.position(), puppet).scale(2.4));
		Vec3 two = second.position().add(unit(one.subtract(second.position())).scale(2.4));
		double yaw = player().getYRot();
		double north = yaw(first.position().subtract(one), yaw);
		double east = yaw(second.position().subtract(two), north);
		double back = yaw(player().position().subtract(two), east);
		double[] looks = {1.1, yaw, 1.5, north, 2.75, north, 3.25, east, 4.45, east, 5.3, back};
		double[] before = {yaw};
		return play(List.of(
				new Cue(0, () -> say("puppet_string", "use", List.of(.75, 5.0, .45, 3.1), List.of(puppet))),
				new Cue(.75, () -> say("puppet_string", "tie", List.of(), List.of(puppet))),
				new Cue(2.4, () -> Reins.held().attack()),
				new Cue(2.5, () -> swing(puppet, first)),
				new Cue(4, () -> Reins.held().attack()),
				new Cue(4.1, () -> swing(puppet, second)),
				new Cue(5.75, () -> say("puppet_string", "out", List.of(.45, .55), List.of(puppet))),
				new Cue(6.3, () -> burst(puppet))), t -> {
					if (puppet.isRemoved()) {
						return;
					}
					double now = along(t, looks);
					Reins reins = Reins.held();
					if (reins != null) {
						reins.turn(now - before[0], 0);
					}
					before[0] = now;
					put(puppet, t < 2.5 ? Maths.mix(start, one, along(t, 1.2, 0, 2.2, 1)) : Maths.mix(one, two, along(t, 3.1, 0, 3.8, 1)));
					if (t > .75) {
						face(puppet, now);
						mobs.stream().skip(1).forEach(mob -> face(mob, yaw(puppet.position().subtract(mob.position()), mob.getYRot())));
					}
				});
	}

	private static void swing(Mob puppet, Mob struck) {
		say("puppet_string", "swing", List.of(), List.of(struck));
		strike(struck, away(puppet.position(), struck).scale(2).add(0, 3, 0));
	}

	private static void burst(Mob puppet) {
		Vec3 at = puppet.position().add(0, puppet.getBbHeight() * .6, 0);
		List<Mob> near = mobs().stream().filter(mob -> mob.distanceTo(puppet) < 3.4).toList();
		say("puppet_string", "burst", List.of(at.x, at.y, at.z, 3.4), near);
		near.forEach(mob -> strike(mob, away(at, mob).scale(5).add(0, 6, 0)));
		puppet.discard();
	}

	// ---- 찢어진 지도 ----

	/** Opens a map of the design's rooms, to pick one with the mouse. */
	static String map() {
		wear("torn_map", "찢어진 지도", 0);
		floor(2);
		say("torn_map", "open", List.of(), List.of());
		return "open";
	}

	/** The design's floor, with the party in this one of its rooms. */
	private static void floor(int here) {
		String[][] rooms = {{"0,1", "TREASURE"}, {"1,1", "COMBAT"}, {"2,1", "COMBAT"}, {"3,1", "SHOP"}, {"2,2", "START"}, {"3,2", "COMBAT"}, {"1,0", "SECRET"},
				{"4,1", null}, {"4,0", "BOSS"}};
		String[] doors = {"E", "WEN", "WES", "WES", "N", "N", "S", "WN", "S"};
		List<Wire.Room> list = new ArrayList<>();
		for (int i = 0; i < rooms.length; i++) {
			String[] at = rooms[i][0].split(",");
			list.add(new Wire.Room(Integer.parseInt(at[0]), Integer.parseInt(at[1]), rooms[i][1], i < 7, true, doors[i], ""));
		}
		Session.accept(new Wire.Floor(1, 0, 0, 5, 3, list, here, List.of()));
	}

	/** Tears the view and turns the player round behind it. */
	static String tear() {
		LocalPlayer player = player();
		double yaw = player.getYRot() + 180;
		return play(tear(0, player.position().add(Maths.look(yaw * Maths.RAD, 0).scale(-6)), yaw));
	}

	private static List<Cue> tear(double from, Vec3 to, double yaw) {
		return List.of(
				new Cue(from, () -> {
					Vec3 at = player().position();
					say("torn_map", "tear", List.of(1.25, at.x, at.y, at.z, to.x, to.y, to.z, yaw), List.of());
				}),
				new Cue(from + 1.25, () -> {
					go(to, yaw);
					say("torn_map", "arrive", List.of(to.x, to.y, to.z, yaw), List.of());
				}));
	}

	/**
	 * Opens the map, leads the mouse over the start, a fight, the treasure and the secret room, picks that one, and goes
	 * there: the room in the west.
	 */
	static String travel() {
		Effects.clear();
		wear("torn_map", "찢어진 지도", 0);
		floor(2);
		List<Cue> cues = new ArrayList<>();
		cues.add(new Cue(.4, () -> say("torn_map", "open", List.of(), List.of())));
		cues.add(new Cue(2.6, () -> {
			click(1);
			click(0);
		}));
		cues.addAll(tear(2.7, new Vec3(95.5, -60, 109), 90));
		cues.add(new Cue(4, () -> floor(6)));
		return play(cues, t -> {
			if (t > .4 && t < 2.6) {
				double column = along(t, .5, 2, .85, 2, 1, 2, 1.3, 1, 1.45, 1, 1.75, 0, 1.9, 0, 2.2, 1);
				double row = along(t, .5, 1.6, .85, 2, 1, 2, 1.3, 1, 1.75, 1, 1.9, 1, 2.2, 0);
				// Where MapSheet has them.
				point((column - 2) * .128, .095 - (row - 1) * .152);
			}
		});
	}

	/** Moves the mouse to a place on the view, counted from its middle to the right and upwards, the view being 1 high. */
	private static void point(double x, double y) {
		Minecraft client = Minecraft.getInstance();
		Window window = client.getWindow();
		client.mouseHandler.setIgnoreFirstMove();
		client.mouseHandler.onMove(window.handle(), window.getScreenWidth() / 2.0 + x * window.getScreenHeight(), (.5 - y) * window.getScreenHeight(), 0, 0);
	}

	private static void click(int action) {
		Minecraft client = Minecraft.getInstance();
		client.mouseHandler.onButton(client.getWindow().handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0), action);
	}

	// ---- the server's part ----

	/** Shows a relic in its place on the HUD, with empty slots and some silver beside it. */
	private static void wear(String relic, String name, int charge) {
		boolean heart = relic.equals("beating_heart");
		Session.accept(new Wire.Hud(Arrays.asList(null, null, null, null), 0, 0, new Wire.Relic(relic, name, 0, 0, false, charge, heart ? 5 : 0), 120));
	}

	private static void say(String relic, String act, List<Double> n, List<Mob> mobs) {
		Session.accept(new Wire.RelicFx(relic, act, 1, player().getId(), n, mobs.stream().map(Entity::getId).toList(), ""));
	}

	/** Puts the player somewhere else, on the server too, which would bring them back otherwise. */
	private static void go(Vec3 to, double yaw) {
		LocalPlayer player = player();
		player.setPos(to);
		player.setYRot((float) yaw);
		player.setXRot(0);
		player.setOldPosAndRot();
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		server.execute(() -> server.getPlayerList().getPlayer(player.getUUID()).connection.teleport(to.x, to.y, to.z, (float) yaw, 0));
	}

	/** Turns a mob red for a moment and throws it with this speed, in blocks a second. */
	static void strike(Mob mob, Vec3 speed) {
		double floor = mob.getY();
		mob.hurtTime = 1;
		Effects.start(new Hand() {
			private Vec3 flies = speed;

			@Override
			public boolean step(Scene scene, double dt) {
				boolean red = scene.t < .45;
				// Ticks count it down in real time, however slowly a film goes on.
				mob.hurtTime = red ? 9 : 0;
				if (flies.lengthSqr() > 0) {
					flies = flies.add(0, -FALL * dt, 0);
					Vec3 to = mob.position().add(flies.scale(dt));
					put(mob, new Vec3(to.x, Math.max(floor, to.y), to.z));
					if (to.y <= floor) {
						flies = Vec3.ZERO;
					}
				}
				return !mob.isRemoved() && (red || flies.lengthSqr() > 0);
			}
		}, player().getId());
	}

	/** Swings the player's arm on the HUD's clock: the game's own swing goes by ticks, many of which pass between two pictures. */
	static void swing() {
		Effects.start(new Hand() {
			@Override
			public boolean step(Scene scene, double dt) {
				double done = scene.t / .3;
				player().swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
				try {
					Field swing = LivingEntity.class.getDeclaredField("swingState");
					swing.setAccessible(true);
					Object state = swing.get(player());
					for (String name : List.of("animation", "oldAnimation")) {
						Field animation = state.getClass().getDeclaredField(name);
						animation.setAccessible(true);
						animation.setFloat(state, done < 1 ? (float) done : 0);
					}
					if (done >= 1) {
						Field current = state.getClass().getDeclaredField("currentSwing");
						current.setAccessible(true);
						current.set(state, null);
					}
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
				return done < 1;
			}
		}, player().getId());
	}

	// ---- the stage ----

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	/** All mobs, the nearest first. */
	private static List<Mob> mobs() {
		List<Mob> mobs = new ArrayList<>();
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof Mob mob) {
				mobs.add(mob);
			}
		}
		mobs.sort(Comparator.comparingDouble(player()::distanceToSqr));
		return mobs;
	}

	/** Moves a mob here and in the world's own server, which would soon call it back otherwise. */
	static void put(Mob mob, Vec3 feet) {
		mob.setPos(feet);
		mob.setOldPosAndRot();
		MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
		server.execute(() -> {
			Entity there = server.overworld().getEntity(mob.getUUID());
			if (there != null) {
				there.setPos(feet);
			}
		});
	}

	private static void face(Mob mob, double yaw) {
		mob.setYRot((float) yaw);
		mob.setYHeadRot((float) yaw);
		mob.setYBodyRot((float) yaw);
		mob.setOldPosAndRot();
		mob.yHeadRotO = mob.yHeadRot;
		mob.yBodyRotO = mob.yBodyRot;
	}

	/** Which way the mob is from there, along the ground. */
	private static Vec3 away(Vec3 from, Entity mob) {
		return unit(mob.position().subtract(from));
	}

	private static Vec3 unit(Vec3 way) {
		return way.multiply(1, 0, 1).normalize();
	}

	/** The yaw that looks this way, counted on from another so that the shorter turn leads there. */
	private static double yaw(Vec3 way, double from) {
		return from + Math.IEEEremainder(Math.atan2(-way.x, way.z) / Maths.RAD - from, 360);
	}

	/** A value that goes softly from one key to the next; the keys are times, each followed by what the value is then. */
	private static double along(double t, double... keys) {
		int i = 0;
		while (i + 2 < keys.length && t >= keys[i + 2]) {
			i += 2;
		}
		return i + 2 >= keys.length || t <= keys[i] ? keys[i + 1]
				: Maths.lerp(keys[i + 1], keys[i + 3], Maths.ease((t - keys[i]) / (keys[i + 2] - keys[i])));
	}

	/** Moves things on the clock of the effects, without anything to see of its own. */
	private abstract static class Hand implements Effect {
		@Override
		public void draw(Scene scene, Draw d, Post post) {
		}
	}

	private interface Meanwhile {
		void at(double t);
	}

	private static String play(List<Cue> cues) {
		return play(cues, t -> {
		});
	}

	/** Says by the HUD's clock when it began, to find the sounds of the play in what {@code heard} answers. */
	private static String play(List<Cue> cues, Meanwhile meanwhile) {
		List<Cue> left = new ArrayList<>(cues);
		left.sort(Comparator.comparingDouble(Cue::at));
		Effects.start(new Hand() {
			@Override
			public boolean step(Scene scene, double dt) {
				while (!left.isEmpty() && left.getFirst().at <= scene.t + 1e-6) {
					left.removeFirst().what.run();
				}
				meanwhile.at(scene.t);
				return !left.isEmpty();
			}
		}, player().getId());
		return String.format(Locale.ROOT, "playing from %.3f", Hud.now());
	}
}
