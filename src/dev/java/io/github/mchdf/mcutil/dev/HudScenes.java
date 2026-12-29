package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.hud.HudArt;
import io.github.mchdf.mcutil.client.hud.HudModel;
import io.github.mchdf.mcutil.client.hud.Look;
import io.github.mchdf.mcutil.client.hud.Note;
import io.github.mchdf.mcutil.client.hud.Vessel;
import io.github.mchdf.mcutil.client.hud.WaveLine;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/** The HUD in the states of the design, in screen pixels at GUI scale 3 (draw them with {@code --scale 1}). */
public final class HudScenes {
	private static final int SCALE = 3;
	private static final int ABOVE = 16;
	private static final Wire.Relic CLOCK = new Wire.Relic("stopped_clock", "멈춘 시계", 0, 40, false, 0, 0);

	private HudScenes() {
	}

	private static Wire.Slot slot(String id, int count) {
		return count == 0 ? null : new Wire.Slot(id, id, count, 5);
	}

	private static Wire.Hud hud(int heal, int bomb, int frost, int lantern, double shared, Wire.Relic relic, int silver) {
		return new Wire.Hud(Arrays.asList(slot("heal", heal), slot("bomb", bomb), slot("frost_orb", frost), slot("revive_lantern", lantern)),
				shared, 1, relic, silver);
	}

	private static void scene(Preview preview, String name, BiConsumer<HudModel, Double> setup) {
		preview.scene("hud-" + name, HudArt.WIDTH * SCALE, (HudArt.HEIGHT + ABOVE) * SCALE, (on, t) -> {
			HudModel model = new HudModel();
			model.health(18, 26, 0, 0);
			model.take(hud(3, 2, 4, 1, 0, CLOCK, 186), 0);
			setup.accept(model, t);
			on.translate(0, ABOVE * SCALE);
			draw(on, model, t);
		});
	}

	private static void draw(Pixels on, HudModel model, double now) {
		Look look = model.look(List.of("1", "2", "3", "4", "F"), now);
		Pixels around = new Pixels(Vessel.AROUND_WIDTH, Vessel.AROUND_HEIGHT);
		Vessel.paintAround(around, model.low(), now);
		lay(on, around, Vessel.X - Vessel.MARGIN, Vessel.Y - Vessel.MARGIN);
		Pixels plates = new Pixels(HudArt.WIDTH, HudArt.HEIGHT);
		HudArt.paintPlates(plates, look);
		lay(on, plates, 0, 0);
		Pixels inside = new Pixels(Vessel.INSIDE, Vessel.INSIDE);
		Vessel.paintInside(inside, model, HudArt.strip(look), now);
		lay(on, inside, Vessel.X + 1, Vessel.Y + 1);
		Pixels fine = new Pixels(HudArt.WIDTH * SCALE, HudArt.HEIGHT * SCALE);
		HudArt.paintFine(fine, look, SCALE);
		on.draw(fine, 0, 0);
	}

	private static void lay(Pixels on, Pixels part, int x, int y) {
		on.image(new Image(part.width, part.height, part.argb), 0, 0, part.width, part.height, x * SCALE, y * SCALE,
				part.width * SCALE, part.height * SCALE);
	}

	public static void add(Preview preview) {
		scene(preview, "full", (model, t) -> {
		});
		scene(preview, "hurt", (model, t) -> model.health(13, 26, 0, t));
		scene(preview, "low", (model, t) -> {
			model.health(6, 26, 0, 0);
			model.health(6, 26, 0, t);
		});
		scene(preview, "shield", (model, t) -> {
			model.health(16, 26, 4, 0);
		});
		scene(preview, "lock", (model, t) -> {
			model.take(hud(2, 2, 4, 1, 1, CLOCK, 186), t);
			model.press(0, t);
		});
		scene(preview, "cd", (model, t) -> model.take(hud(2, 0, 4, 0, 0, new Wire.Relic("stopped_clock", "멈춘 시계", 27, 40, false, 0, 0), 186), t));
		scene(preview, "gain", (model, t) -> {
			model.take(hud(3, 2, 4, 1, 0, CLOCK, 1192), 0);
			model.take(hud(3, 2, 4, 1, 0, CLOCK, 1204), t);
		});
		scene(preview, "none", (model, t) -> model.take(hud(0, 0, 0, 0, 0, null, 186), 0));
		preview.scene("hud-gap", HudArt.WIDTH * SCALE, (HudArt.HEIGHT + ABOVE) * SCALE, (on, t) -> {
			HudModel model = new HudModel();
			model.health(18, 26, 0, 0);
			model.take(hud(3, 2, 4, 1, 0, new Wire.Relic("stopped_clock", "멈춘 시계", 12, 40, false, 0, 0), 186), t);
			on.translate(0, ABOVE * SCALE);
			draw(on, model, t);
			line(on, new Wire.Wave("GAP", 2, 3, 0), t);
			Note note = new Note(List.of(new Note.Part("멈춘 시계: 12초 남았어요.", 0xFFFFFFFF)));
			Pixels words = new Pixels(note.width(SCALE) * SCALE, Note.HEIGHT * SCALE);
			note.paint(words, SCALE);
			on.draw(words, HudArt.WIDTH * SCALE / 2 - words.width / 2, -14 * SCALE);
		});
		preview.scene("hud-wave", HudArt.WIDTH * SCALE, (HudArt.HEIGHT + ABOVE) * SCALE, (on, t) -> {
			HudModel model = new HudModel();
			model.health(18, 26, 0, 0);
			model.take(hud(3, 2, 4, 1, 0, CLOCK, 186), 0);
			on.translate(0, ABOVE * SCALE);
			draw(on, model, t);
			line(on, new Wire.Wave("ACTIVE", 2, 3, 3), t);
		});
	}

	private static void line(Pixels on, Wire.Wave wave, double t) {
		WaveLine line = new WaveLine();
		line.take(wave, 0);
		Pixels words = new Pixels(WaveLine.WIDTH * SCALE, WaveLine.HEIGHT * SCALE);
		WaveLine.paint(words, line.frame(t), SCALE);
		on.alpha = line.alpha(t);
		on.draw(words, (HudArt.WIDTH - WaveLine.WIDTH) / 2 * SCALE, -5 * SCALE);
		on.alpha = 1;
	}
}
