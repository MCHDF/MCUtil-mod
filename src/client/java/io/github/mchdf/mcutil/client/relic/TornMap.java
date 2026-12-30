package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;

import com.mojang.blaze3d.platform.Window;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Placed;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 찢어진 지도: a map of the floor opens before the player ({@link MapSheet}, with {@link MapScreen} for the mouse). The
 * room they pick tears the view like paper, and they step through into it.
 *
 * <p>There is only one world to draw, so the room behind cannot be seen before the player is there. Until then the
 * tear stays a slit full of light; the picture from before is held on to, and torn apart once they have arrived.
 */
final class TornMap implements Placed {
	private static final String RELIC = "torn_map";

	static final Handling HANDLING = Handling.once(RELIC);

	private static final Light RIFT = Light.of(0xA060FF, 3);
	/** How far the view is torn before the player is through, and how long the rest takes. */
	private static final double SLIT = .07;
	private static final double OPENING = .75;
	/** The picture is held on to from this long before the player is expected to be through. */
	private static final double HELD = .15;
	/** How long to wait for the plugin beyond its own time, and for the game to have built the new room. */
	private static final double PATIENCE = 1.5;
	private static final double BUILDING = .5;
	private static final double CLOSING = .25;
	/** Seconds the others do not see the traveller, who would slide past them from one place to the other. */
	private static final double PASSING = .35;
	/** How long the rift stays behind whoever came through. */
	private static final double FADING = 4;

	private static final Canvas PAPER = new Canvas("relic/map_paper", 1, 1);
	private static final Canvas ROOMS = new Canvas("relic/map_rooms", 1, 1);
	private static final Canvas WORDS = new Canvas("relic/map_words", 1, 1);
	/** The line of text, in GUI pixels. */
	private static final int WORDS_WIDE = 120;
	private static final int WORDS_TALL = 20;

	// What is heard: one big old sheet of paper, and the wind behind it.
	/** As many rooms at most are penned in as the map opens, the first after so many seconds and then so far apart. */
	private static final int MOST_PENNED = 7;
	private static final double PENNED = .13;
	private static final double PEN = .065;
	/** The pen scratches this many seconds apart at least, however fast the mouse runs over the rooms. */
	private static final double SOONEST = .1;
	/** When the paper rips further, the whole tear being 1, and how many of its fibres snap each time. */
	private static final double[] RIPS = {0, .32, .56, .74, .86};
	private static final int[] SNAPPING = {3, 3, 4, 5, 6};
	private static final Clip[] FIBRES = {Clip.STRIP, Clip.UNLEASH, Clip.WEB, Clip.LEAF_LITTER};
	/** The deep pull takes this long at its own pitch and then breaks off. */
	private static final double PULLING = 1.2;
	/** When the feet touch the ground and when the scraps of paper do, in seconds after the player is through. */
	private static final double LANDED = OPENING * .55;
	private static final double[] SCRAPS = {.66, .83, 1.09, 1.38, 1.80, 2.25};

	private @Nullable MapSheet sheet;
	private Wire.@Nullable Floor floor;
	private Wire.@Nullable Room picked;
	/** What the canvases show, to paint them only when that changes. */
	private @Nullable Object painted;
	/** How far the map is open, 0 to 1. */
	private double open;
	/** Whether the map was in the player's hands in the last step, and whether they have picked a room on it. */
	private boolean shown;
	private boolean chosen;
	/** Where the mouse is between the window's edges, -1 to 1, the last room the pen scratched, and when. */
	private double side;
	private Wire.@Nullable Room heard;
	private double heardAt;
	/** Counts what has begun to sound, map, tear and arrival: each breaks off what the one before still wanted to play. */
	private int part;

	private @Nullable Vec3 from;
	private double wait;
	/** Seconds since the tear began, since the player is through, and since it closes again; less than 0 before. */
	private double torn = -1;
	private double through = -1;
	private double closing = -1;
	private boolean built;
	private double unbuilt;
	private @Nullable Vec3 to;
	private double yaw;

	static void init() {
		Hud.hide(VanillaHudElements.CROSSHAIR, () -> {
			Minecraft client = Minecraft.getInstance();
			TornMap map = client.player == null ? null : Effects.find(TornMap.class, client.player.getId());
			return map != null && map.open > .3;
		});
	}

	static void hear(Wire.RelicFx message) {
		TornMap map = Effects.find(TornMap.class, message.who());
		switch (message.act()) {
			case "open" -> {
				if (Minecraft.getInstance().gui.screen() == null && Session.get(Wire.Floor.class) != null) {
					Minecraft.getInstance().gui.setScreen(new MapScreen(Effects.start(new TornMap(), message.who())));
				}
			}
			case "tear" -> {
				if (map == null || map.torn >= 0) {
					map = Effects.start(new TornMap(), message.who());
				}
				map.wait = message.n().getFirst();
				map.from = place(message.n(), 1);
				map.torn = 0;
			}
			case "arrive" -> {
				if (map != null && map.torn >= 0 && map.closing < 0) {
					map.to = place(message.n(), 0);
					map.yaw = (message.n().get(3) + 180) * RAD;
					map.through = 0;
				}
			}
			case "end" -> {
				if (map != null) {
					map.close();
				}
			}
			default -> {
			}
		}
	}

	private static Vec3 place(List<Double> n, int at) {
		return new Vec3(n.get(at), n.get(at + 1), n.get(at + 2));
	}

	private void close() {
		if (closing < 0) {
			closing = 0;
		}
	}

	// ---- the map ----

	/** Whether the player can still pick a room on it. */
	boolean usable() {
		Minecraft client = Minecraft.getInstance();
		return torn < 0 && Relics.worn(RELIC) && client.player != null && !client.player.isSpectator()
				&& Effects.find(TornMap.class, client.player.getId()) == this;
	}

	/** Goes to the room under the mouse, if there is one to go to. */
	boolean pick() {
		if (picked == null) {
			return false;
		}
		Say.what(RELIC, "go", picked.x(), picked.z());
		chosen = true;
		return true;
	}

	private void hold(Scene scene, double dt) {
		boolean held = MapScreen.shows(this);
		open = clamp(open + dt * (held ? 3.4 : -6));
		Wire.Floor now = Session.get(Wire.Floor.class);
		if (now != null && now != floor) {
			floor = now;
			sheet = new MapSheet(now);
		}
		if (held != shown) {
			shown = held;
			soundMap(scene);
		}
		if (held && sheet != null) {
			Minecraft client = Minecraft.getInstance();
			Window window = client.getWindow();
			MouseHandler mouse = client.mouseHandler;
			double tall = window.getGuiScaledHeight();
			double middle = window.getGuiScaledWidth() / 2.0;
			double right = mouse.getScaledXPos(window) - middle;
			side = right / middle;
			picked = open > .8 ? sheet.at(right / tall, .5 - mouse.getScaledYPos(window) / tall) : null;
			soundRoom(scene);
		}
	}

	// ---- the tear ----

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.own()) {
			if (scene.t <= dt && torn < 0) {
				scene.call(RELIC, RIFT);
			}
			hold(scene, dt);
		}
		if (torn < 0) {
			return closing < 0 && (open > 0 || MapScreen.shows(this));
		}
		if (torn == 0) {
			scene.shake(.6);
			soundTear(scene);
		}
		torn += dt;
		if (closing >= 0) {
			scene.mute();
			closing += dt;
			return closing < CLOSING;
		}
		if (through < 0) {
			if (torn > wait + PATIENCE) {
				close();
			}
			return true;
		}
		if (through == 0) {
			scene.burst(add(to.add(0, 1.5, 0), Maths.look(yaw, 0), 2.5), 40, Burst.of(RIFT).speed(3).life(.9));
		}
		if (through < PASSING) {
			scene.vanish();
		}
		if (built || !scene.own()) {
			if (through == 0) {
				soundArrival(scene);
			}
			through += dt;
		} else {
			unbuilt += dt;
			built = unbuilt > BUILDING || Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(to.add(0, 1, 0)), 0);
		}
		return through < FADING;
	}

	private double width() {
		double slit = SLIT * ease(torn / wait);
		if (closing >= 0) {
			return slit * (1 - closing / CLOSING);
		}
		return through < 0 ? slit : slit + (1 - slit) * ease(through / OPENING);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (open > 0) {
			post.tint(.62, .52, .72, .8 * open);
			post.vignette(Light.rgb(.05, .01, .10), .7 * open);
		}
		if (torn < 0) {
			return;
		}
		if (through < OPENING) {
			post.tear(width(), 4.2, RIFT.times(.8));
			if (closing < 0 && torn > wait - HELD) {
				post.keep();
			}
		}
		if (!scene.own()) {
			double there = clamp(torn / wait) * (closing >= 0 ? 1 - closing / CLOSING : 1 - clamp(through / .5));
			drawRift(d, from, d.right(), there);
		}
		if (through >= 0) {
			drawRift(d, add(to, Maths.look(yaw, 0), -2.1), new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), 1 - through / FADING);
		}
	}

	/** A crooked gap in the air as high as a door. */
	private static void drawRift(Draw d, Vec3 at, Vec3 side, double there) {
		if (there <= 0) {
			return;
		}
		List<Vec3> points = new ArrayList<>(15);
		for (int i = 0; i <= 14; i++) {
			points.add(add(at, side, (hash(i * 3) - .5) * .5).add(0, i / 14.0 * 3.4, 0));
		}
		d.ribbon(points, u -> .55 * Math.sin(u * Math.PI) * there, u -> RIFT.fade(there), Style.ENERGY, 5, 3, 0, side);
		d.lamp(at.add(0, 1.6, 0), 6, RIFT.times(.6 * there));
	}

	// ---- what it sounds like ----

	/** The map has come into the player's hands or left them. Only they hear it, out of its window. */
	private void soundMap(Scene scene) {
		if (shown) {
			soundUnfolding(scene);
		} else if (chosen) {
			soundChosen(scene);
		} else if (torn < 0) {
			part++;
			Sounds.window(0, Clip.LEATHER, 1, 1.1);
			later(scene, .05, () -> Sounds.window(0, Clip.LEAF_LITTER, .8, 1.2));
			later(scene, .12, () -> Sounds.window(0, Clip.CLOTH_EQUIP, .7, .8));
		}
	}

	/** A big old sheet unfolds to both sides after the plugin's page, is pulled taut, and a pen scratches the rooms onto it. */
	private void soundUnfolding(Scene scene) {
		part++;
		Sounds.window(0, Clip.SAIL, .5, 1.3);
		Sounds.window(0, Clip.LEATHER, 1, .8);
		Sounds.window(0, Clip.LEAF_LITTER, 1, .7);
		later(scene, .09, () -> Sounds.window(-.6, Clip.LEAF_LITTER, .9, .9));
		later(scene, .10, () -> Sounds.window(0, Clip.QUILL, .8, 1));
		later(scene, .16, () -> Sounds.window(.6, Clip.LEATHER, .9, 1.1));
		later(scene, .27, () -> Sounds.window(0, Clip.CLOTH_EQUIP, 1, .9));
		if (floor == null) {
			return;
		}
		double when = PENNED;
		for (int i = 0; i < Math.min(MOST_PENNED, floor.rooms().size()); i++) {
			double at = (floor.rooms().get(i).x() - floor.x() + .5) / floor.columns() - .5;
			later(scene, when, () -> scratch(at));
			when += PEN * Maths.rnd(.75, 1.25);
		}
	}

	/** The pen marks the room under the mouse. */
	private void soundRoom(Scene scene) {
		if (picked == null) {
			heard = null;
		} else if (!picked.equals(heard) && scene.t - heardAt >= SOONEST) {
			heard = picked;
			heardAt = scene.t;
			scratch(side);
		}
	}

	/** One short stroke of a pen on parchment, the same for every room. */
	private static void scratch(double side) {
		Sounds.window(side, Clip.STRIP, .55 * Maths.rnd(.8, 1.2), 1.6 * Maths.rnd(.92, 1.08));
	}

	/** A finger taps on the room, dry and short, and the sheet is folded away. */
	private void soundChosen(Scene scene) {
		part++;
		Sounds.window(side, Clip.WOOD_CLICK, .5, .7);
		Sounds.window(side, Clip.PUT, .7, .75);
		later(scene, .09, () -> Sounds.window(0, Clip.LEAF_LITTER, .6, 1.2));
	}

	/**
	 * The sheet strains and rips, a little at first and with long pauses, then more and more often. Wind is sucked through the gap and
	 * something deep pulls, until the player should be through.
	 */
	private void soundTear(Scene scene) {
		part++;
		Vec3 at = from.add(0, 1.5, 0);
		scene.sound(at, Clip.SAIL, .6, .6);
		scene.sound(at, Clip.SHEAR, .7, .55);
		scene.sound(at, Clip.OMEN, .7, clamp(PULLING / wait, .5, 2));
		for (int i = 0; i < RIPS.length; i++) {
			double wild = i / (RIPS.length - 1.0);
			rip(scene, at, at, wait * RIPS[i], SNAPPING[i], lerp(.045, .022, wild), lerp(.6, 1, wild), .8);
		}
		later(scene, wait * .12, () -> scene.sound(at, Clip.BREEZE, .9, .7));
		later(scene, wait * .36, () -> scene.sound(at, Clip.RIPTIDE, .35, .6));
		later(scene, wait * RIPS[3], () -> scene.sound(at, Clip.SHEAR, .8, .9));
	}

	/** The paper gives way from one place to another: so many fibres snap one after the other, about {@code gap} seconds apart. */
	private void rip(Scene scene, Vec3 begin, Vec3 end, double seconds, int fibres, double gap, double volume, double pitch) {
		double when = seconds;
		for (int i = 0; i < fibres; i++) {
			Clip clip = FIBRES[i % FIBRES.length];
			Vec3 at = mix(begin, end, i / (fibres - 1.0));
			later(scene, when, () -> scene.sound(at, clip, volume * Maths.rnd(.8, 1), pitch * Maths.rnd(.92, 1.08)));
			when += gap * Maths.rnd(.75, 1.25);
		}
	}

	/**
	 * All the rest rips at once, from the left to the right, and throws the player out with a gust. Their feet land in dust, wind still
	 * blows through the rift behind them, and scraps of paper flutter down.
	 */
	private void soundArrival(Scene scene) {
		part++;
		scene.mute();
		if (!scene.own()) {
			// Whoever stays behind hears the gap clap shut.
			Vec3 gap = from.add(0, 1.5, 0);
			scene.sound(gap, Clip.SAIL, .6, 1);
			later(scene, .42, () -> scene.sound(gap, Clip.SHULKER_CLOSE, .8, .8));
		}
		scene.sound(beside(0), Clip.SHOT, .8, .7);
		scene.sound(beside(0), Clip.CUT, 1, .7);
		scene.sound(beside(-1), Clip.SHEAR, 1, .75);
		scene.sound(beside(1), Clip.SAIL, .7, .6);
		rip(scene, beside(-3), beside(3), 0, 9, .04, 1, .7);
		later(scene, LANDED, () -> {
			scene.sound(to, Clip.FALL, 1, .7);
			scene.sound(to, Clip.STRONG_HIT, .6, .65);
			scene.sound(to, Clip.GRAVEL, .35, .75);
		});
		later(scene, LANDED + .09, () -> {
			scene.sound(to, Clip.FALL, .5, .8);
			scene.sound(to, Clip.SOUL_SAND, .7, .7);
		});
		later(scene, OPENING * .7, () -> scene.sound(add(to.add(0, 1.6, 0), Maths.look(yaw, 0), -2.1), Clip.BREEZE, .9, .6));
		for (int i = 0; i < SCRAPS.length; i++) {
			double volume = lerp(1, .45, i / (SCRAPS.length - 1.0));
			Vec3 at = beside(Maths.rnd(-2.5, 2.5));
			later(scene, SCRAPS[i] * Maths.rnd(.94, 1.06), () -> scene.sound(at, Clip.LEAF_LITTER, volume, 1.4 * Maths.rnd(.92, 1.08)));
		}
	}

	/** A place before whoever has arrived, so far to their right. */
	private Vec3 beside(double right) {
		return add(add(to.add(0, 1.6, 0), Maths.look(yaw, 0), 2), new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), right);
	}

	/** After so many seconds, unless something else has begun by then or it is over. */
	private void later(Scene scene, double seconds, Runnable sound) {
		int begun = part;
		scene.cue(seconds, () -> {
			if (part == begun && closing < 0) {
				sound.run();
			}
		});
	}

	// ---- the map on the HUD ----

	@Override
	public void place(Scene scene, View view, GuiGraphicsExtractor graphics) {
		if (open <= 0 || sheet == null) {
			return;
		}
		Window window = Minecraft.getInstance().getWindow();
		paint(window);
		double fine = 1.0 / window.getGuiScale();
		double middle = view.height() * (.5 - MapSheet.UP);
		graphics.pose().pushMatrix();
		graphics.pose().translate(view.width() / 2F, (float) middle).scale((float) ease(open), 1);
		for (Canvas canvas : List.of(PAPER, ROOMS)) {
			canvas.draw(graphics, -canvas.width() * fine / 2, -canvas.height() * fine / 2, fine, open * 1.6);
		}
		graphics.pose().popMatrix();
		if (open > .7) {
			WORDS.draw(graphics, (view.width() - WORDS_WIDE) / 2.0, middle + MapSheet.wordsDown() * view.height() - WORDS_TALL / 2.0, fine, 1);
		}
	}

	private void paint(Window window) {
		record Shown(MapSheet sheet, Wire.@Nullable Room picked, int unit, int dot) {
		}
		int unit = window.getHeight();
		int dot = window.getGuiScale();
		int wide = (int) (MapSheet.WIDTH * unit);
		int tall = (int) (MapSheet.HEIGHT * unit);
		if (PAPER.width() != wide || PAPER.height() != tall) {
			PAPER.resize(wide, tall);
			PAPER.paint(on -> MapSheet.paintPaper(on, unit, dot));
		}
		Shown shown = new Shown(sheet, picked, unit, dot);
		if (!shown.equals(painted)) {
			painted = shown;
			ROOMS.resize(wide, tall);
			ROOMS.paint(on -> sheet.paintRooms(on, unit, dot, picked));
			WORDS.resize(WORDS_WIDE * dot, WORDS_TALL * dot);
			WORDS.paint(on -> MapSheet.paintWords(on, dot, picked));
		}
	}
}
