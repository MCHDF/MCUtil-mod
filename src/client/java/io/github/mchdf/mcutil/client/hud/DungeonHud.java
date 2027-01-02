package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.mixin.OverlayMessageAccessor;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Puts the HUD at the bottom of the screen in place of the vanilla hotbar, bars and action bar. A player who is down
 * has no use for slots and HP, so only the wave line and the notices stay. In the practice room in creative mode the
 * vanilla parts are back ({@link Session#dungeonHotbar}).
 */
public final class DungeonHud {
	private static final List<Identifier> REPLACED = List.of(VanillaHudElements.HOTBAR, VanillaHudElements.HEALTH_BAR,
			VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR,
			VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP,
			VanillaHudElements.OVERLAY_MESSAGE);
	/** How far the vanilla chat and air bubbles have to move up to be clear of the HUD and its lines. */
	private static final int UP = 40;

	/** The gap to the bottom of the screen. */
	private static final int GAP = 2;
	/** The tops of the wave line and the notice, seen from the HUD's. */
	private static final int WAVE_TOP = -5;
	private static final int NOTE_TOP = -14;
	/** How often a second the blood and the heartbeat are painted anew. */
	private static final int PAINTINGS = 50;

	private final HudModel model = new HudModel();
	private final WaveLine waves = new WaveLine();
	private final SlotKeys keys = new SlotKeys(model);
	private final Heartbeat heartbeat = new Heartbeat();

	private final Canvas around = new Canvas("hud/around", Vessel.AROUND_WIDTH, Vessel.AROUND_HEIGHT);
	private final Canvas plates = new Canvas("hud/plates", HudArt.WIDTH, HudArt.HEIGHT);
	private final Canvas inside = new Canvas("hud/inside", Vessel.INSIDE, Vessel.INSIDE);
	private final Canvas fine = new Canvas("hud/fine", 1, 1);
	private final Canvas wave = new Canvas("hud/wave", 1, 1);
	private final Canvas note = new Canvas("hud/note", 1, 1);

	/** What the canvases show, to paint them only when it changes. */
	private @Nullable Look look;
	private long painting = -1;
	private WaveLine.@Nullable Frame waveFrame;
	private @Nullable Component message;
	private @Nullable Note shownNote;
	private int scale;

	private DungeonHud() {
	}

	public static void init() {
		DungeonHud hud = new DungeonHud();
		Session.on(Wire.Hud.class, message -> hud.model.take(message, Hud.now()));
		Session.on(Wire.Wave.class, message -> hud.waves.take(message, Hud.now()));
		Session.onLeave(() -> {
			hud.model.clear();
			hud.waves.clear();
		});
		REPLACED.forEach(part -> Hud.hide(part, Session::dungeonHotbar));
		Hud.raise(VanillaHudElements.CHAT, UP, Session::dungeonHotbar);
		Hud.raise(VanillaHudElements.AIR_BAR, UP, Session::dungeonHotbar);
		Hud.add(hud::draw);
	}

	private void draw(GuiGraphicsExtractor graphics, View view) {
		if (!Session.dungeonHotbar()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (scale != client.getWindow().getGuiScale()) {
			scale = client.getWindow().getGuiScale();
			look = null;
			waveFrame = null;
			message = null;
			shownNote = null;
			fine.resize(HudArt.WIDTH * scale, HudArt.HEIGHT * scale);
			wave.resize(WaveLine.WIDTH * scale, WaveLine.HEIGHT * scale);
		}
		int x = (view.width() - HudArt.WIDTH) / 2;
		int y = view.height() - GAP - HudArt.HEIGHT;
		LocalPlayer player = client.player;
		if (player != null && !player.isSpectator()) {
			model.health(player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(), view.now());
			heartbeat.step(model, view.now());
			drawSlots(graphics, x, y, view.now());
		}
		drawWaves(graphics, view.width() / 2, y, view.now());
		drawNote(graphics, view.width() / 2, y, client);
	}

	private void drawSlots(GuiGraphicsExtractor graphics, int x, int y, double now) {
		Look next = model.look(keys.names(), now);
		boolean changed = !next.equals(look);
		if (changed) {
			look = next;
			plates.paint(on -> HudArt.paintPlates(on, next));
			fine.paint(on -> HudArt.paintFine(on, next, scale));
		}
		if (changed || painting != (long) (now * PAINTINGS)) {
			painting = (long) (now * PAINTINGS);
			around.paint(on -> Vessel.paintAround(on, model.low(), now));
			inside.paint(on -> Vessel.paintInside(on, model, HudArt.strip(next), now));
		}
		around.draw(graphics, x + Vessel.X - Vessel.MARGIN, y + Vessel.Y - Vessel.MARGIN);
		plates.draw(graphics, x, y);
		inside.draw(graphics, x + Vessel.X + 1, y + Vessel.Y + 1);
		fine.draw(graphics, x, y, 1.0 / scale, 1);
	}

	private void drawWaves(GuiGraphicsExtractor graphics, int middle, int y, double now) {
		double alpha = waves.alpha(now);
		if (alpha <= 0) {
			return;
		}
		WaveLine.Frame frame = waves.frame(now);
		if (!frame.equals(waveFrame)) {
			waveFrame = frame;
			wave.paint(on -> WaveLine.paint(on, frame, scale));
		}
		wave.draw(graphics, middle - WaveLine.WIDTH / 2, y + WAVE_TOP, 1.0 / scale, alpha);
	}

	/** The server's action bar, as long as vanilla would show it. */
	private void drawNote(GuiGraphicsExtractor graphics, int middle, int y, Minecraft client) {
		OverlayMessageAccessor bar = (OverlayMessageAccessor) client.gui.hud;
		Component text = bar.mcutil$message();
		if (text == null || bar.mcutil$ticksLeft() <= 0) {
			return;
		}
		if (text != message) {
			message = text;
			Note next = note(text);
			if (!next.equals(shownNote)) {
				shownNote = next;
				note.resize(next.width(scale) * scale, Note.HEIGHT * scale);
				note.paint(on -> next.paint(on, scale));
			}
		}
		note.draw(graphics, middle - (double) (note.width() / 2) / scale, y + NOTE_TOP, 1.0 / scale, bar.mcutil$ticksLeft() / 20.0);
	}

	private static Note note(Component text) {
		List<Note.Part> parts = new ArrayList<>();
		text.visit((style, part) -> {
			parts.add(new Note.Part(part, style.getColor() == null ? 0xFFFFFFFF : 0xFF000000 | style.getColor().getValue()));
			return Optional.empty();
		}, Style.EMPTY);
		return new Note(parts);
	}
}
