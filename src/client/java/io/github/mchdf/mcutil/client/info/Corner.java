package io.github.mchdf.mcutil.client.info;

import static io.github.mchdf.mcutil.client.info.Motion.lerp;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.map.MiniMap;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/**
 * The upper right corner: the map, the name of the room and the lines about the run, centred under each other. While
 * the card of a new floor is on screen the lines stand back and still tell the old floor; they change when the
 * card's stair has arrived.
 */
final class Corner implements Hud.Layer {
	/** GUI pixels between the edges of the screen and what there is to see in the corner. */
	static final int EDGE = 8;
	private static final int RIGHT = EDGE;
	private static final int TOP = EDGE - MiniMap.RIM;
	private static final double RESTING = .86;
	private static final double HOLDING = .3;
	private static final double FLASH = 1.4;

	private final MiniMap map = new MiniMap();
	private final Canvas mapCanvas = new Canvas("map", 1, 1);
	private final Canvas nameCanvas = new Canvas("map_room", 1, 1);
	private final Canvas linesCanvas = new Canvas("run_info", 1, 1);

	private Wire.@Nullable Info latest;
	/** The floor the lines still tell while {@link #holding}, null if there was none before. */
	private Wire.@Nullable Info old;
	private boolean holding;
	private double flashed = Double.NEGATIVE_INFINITY;

	/** What is on the canvases; anything else means painting again. All sizes are in pixels of the screen. */
	private @Nullable RoomName name;
	private @Nullable RunInfo lines;
	private @Nullable RunInfo next;
	private int scale;
	private int column;
	private boolean changed;
	private boolean mapMoves;
	private boolean linesFlash;

	void show(Wire.Floor floor) {
		map.show(floor, Hud.now());
		changed = true;
	}

	void show(Wire.Info info) {
		if (latest != null && !holding && (latest.depth() != info.depth() || latest.run() != info.run() || latest.floor() != info.floor())) {
			flashed = Hud.now();
		}
		latest = info;
		changed = true;
	}

	/** The card of a new floor begins: the lines stay with the floor they tell now. */
	void hold() {
		old = latest;
		holding = true;
		changed = true;
	}

	/** The card's stair has arrived, or there is no card any more. */
	void release() {
		if (holding) {
			old = null;
			holding = false;
			flashed = Hud.now();
			changed = true;
		}
	}

	void clear() {
		map.clear();
		latest = null;
		old = null;
		holding = false;
		flashed = Double.NEGATIVE_INFINITY;
		name = null;
		lines = null;
		next = null;
		mapCanvas.close();
		nameCanvas.close();
		linesCanvas.close();
	}

	/** The depth the lines tell now, 0 for none: where a new floor's party comes from. */
	int depth() {
		return latest == null ? 0 : latest.depth();
	}

	/** How much of the screen's right side is taken, in GUI pixels. */
	int width() {
		return lines == null ? 0 : (lines.width() + scale - 1) / scale + RIGHT;
	}

	/** Down to where the corner reaches, in GUI pixels. */
	int height() {
		return lines == null ? 0 : (int) Math.ceil(linesTop() + (double) lines.height() / scale);
	}

	/** Where the first step of the stair is going to stand, in GUI pixels from the left. */
	double stairX(View view) {
		return next == null ? view.width() : view.width() - RIGHT - (double) (next.width() - next.stairX()) / scale;
	}

	double stairY() {
		return next == null ? 0 : linesTop() + (double) next.stairY() / scale;
	}

	private double linesTop() {
		return TOP + map.height() + (name == null ? 0 : (double) name.height() / scale) + 1;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, View view) {
		if (latest == null || map.empty()) {
			return;
		}
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		boolean all = changed || guiScale != scale;
		if (all) {
			scale = guiScale;
			arrange();
			changed = false;
		}
		boolean moves = map.moving(view.now());
		if (all || moves || mapMoves) {
			mapCanvas.paint(on -> map.paint(on, view.now()));
			mapMoves = moves;
		}
		double flash = (view.now() - flashed) / FLASH;
		boolean flashes = flash < .7;
		if (all || flashes || linesFlash) {
			linesCanvas.paint(on -> lines.paint(on, brightness(flash)));
			linesFlash = flashes;
		}

		double pixel = 1.0 / scale;
		double right = view.width() - RIGHT;
		double middle = right - column * pixel / 2;
		mapCanvas.draw(graphics, onPixel(middle - map.width() / 2.0), TOP, 1, 1);
		if (name != null) {
			nameCanvas.draw(graphics, onPixel(middle - name.width() * pixel / 2), TOP + map.height(), pixel, 1);
		}
		linesCanvas.draw(graphics, right - lines.width() * pixel, linesTop(), pixel, holding ? HOLDING : opacity(flash));
	}

	/** Rounds to whole pixels of the screen, so that no pixel of a picture is thicker than the next. */
	private double onPixel(double at) {
		return Math.floor(at * scale) / scale;
	}

	/** Works out what is written and how large everything is, and paints what stands still. */
	private void arrange() {
		Wire.Dungeon dungeon = Session.get(Wire.Dungeon.class);
		String place = map.place(dungeon != null && dungeon.practice());
		RoomName before = name;
		name = place == null ? null : new RoomName(place, scale);
		Wire.Info shown = old == null ? latest : new Wire.Info(old.run(), old.floor(), old.floors(), old.depth(), latest.boon(), latest.curse(),
				latest.tokens(), latest.down());
		int wide = Math.max(map.width() * scale, name == null ? 0 : name.width());
		column = Math.max(wide, RunInfo.headWidth(shown, scale));
		lines = new RunInfo(shown, scale, wide);
		next = old == null ? lines : new RunInfo(latest, scale, wide);
		mapCanvas.resize(map.width(), map.height());
		linesCanvas.resize(lines.width(), lines.height());
		if (name != null && !Objects.equals(before, name)) {
			nameCanvas.resize(name.width(), name.height());
			nameCanvas.paint(name::paint);
		}
	}

	// ---- the flash of new lines, as a share of its time ------------------------------------------------------

	private static double brightness(double flash) {
		return flash >= .7 ? 1 : flash >= .18 ? lerp(1.5, 1, slowing((flash - .18) / .52)) : lerp(2.2, 1.5, slowing(flash / .18));
	}

	private static double opacity(double flash) {
		return flash < .7 ? 1 : flash >= 1 ? RESTING : lerp(1, RESTING, slowing((flash - .7) / .3));
	}

	private static double slowing(double u) {
		return 1 - (1 - u) * (1 - u);
	}
}
