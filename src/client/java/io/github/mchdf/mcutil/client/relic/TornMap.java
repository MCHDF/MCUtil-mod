package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;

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

	private @Nullable MapSheet sheet;
	private Wire.@Nullable Floor floor;
	private Wire.@Nullable Room picked;
	/** What the canvases show, to paint them only when that changes. */
	private @Nullable Object painted;
	/** How far the map is open, 0 to 1. */
	private double open;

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
		return true;
	}

	private void hold(double dt) {
		boolean held = MapScreen.shows(this);
		open = clamp(open + dt * (held ? 3.4 : -6));
		Wire.Floor now = Session.get(Wire.Floor.class);
		if (now != null && now != floor) {
			floor = now;
			sheet = new MapSheet(now);
		}
		if (held && sheet != null) {
			Minecraft client = Minecraft.getInstance();
			Window window = client.getWindow();
			MouseHandler mouse = client.mouseHandler;
			double tall = window.getGuiScaledHeight();
			picked = open > .8 ? sheet.at((mouse.getScaledXPos(window) - window.getGuiScaledWidth() / 2.0) / tall,
					.5 - mouse.getScaledYPos(window) / tall) : null;
		}
	}

	// ---- the tear ----

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.own()) {
			if (scene.t <= dt && torn < 0) {
				scene.call(RELIC, RIFT);
			}
			hold(dt);
		}
		if (torn < 0) {
			return closing < 0 && (open > 0 || MapScreen.shows(this));
		}
		if (torn == 0) {
			scene.shake(.6);
		}
		torn += dt;
		if (closing >= 0) {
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
