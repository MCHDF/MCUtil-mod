package io.github.mchdf.mcutil.client.gear;

import static io.github.mchdf.mcutil.client.gear.GearView.LEFT;
import static io.github.mchdf.mcutil.client.gear.GearView.RIGHT;
import static io.github.mchdf.mcutil.client.gear.GearView.SPLIT;
import static io.github.mchdf.mcutil.client.gear.GearView.TALL;
import static io.github.mchdf.mcutil.client.gear.GearView.TOP;
import static io.github.mchdf.mcutil.client.gear.GearView.WIDE;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Icons;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import java.util.function.Consumer;

/**
 * Draws the equipment window as {@link GearView} describes it: the shapes on one canvas, a pixel for a unit, and the
 * letters on a finer one above it ({@link Sheet}). The character stands between the two and is not drawn here.
 */
final class GearPaint {
	/** The question before giving up, with its outline and what drips from it. */
	static final Area QUESTION = new Area(154, 90, 172, 86);

	/** The two answers. */
	static final String STAY = "계속하기";
	static final String LEAVE = "포기하고 나가기";
	/** What lies over the rest of the window behind the question. */
	static final int DIMMED = 0x9E080406;

	private static final int FIELD = 0xFF3B242C;
	private static final int LIFT = 0xFF2E1A21;
	private static final int EMPTY = 0xFF1C0F14;
	private static final int RELIC_FIELD = 0xFF40275A;
	private static final int OFF = 0xFF4A363C;
	private static final int RELIC_OFF = 0xFF54407A;
	private static final int ALARM = 0xFFFF4A4F;
	private static final int QUIT_FIELD = 0xFF5A1A22;
	private static final int QUIT_TEXT = 0xFFFFD9D4;
	/** A weapon's colour by its tier. */
	private static final int[] TIERS = {Colors.SOFT, Colors.BLUE, Colors.GOLD, 0xFFFFA51F, 0xFFFF6A63, 0xFFFF7FE8};

	/** What drips from the lower edge of a plate: how far in, how wide, how long. */
	private static final int[][] DRIPS_LEFT = {{9, 1, 2}, {21, 2, 3}, {44, 1, 1}, {63, 2, 2}, {88, 1, 3}, {110, 1, 1}, {127, 2, 4}, {141, 1, 2}};
	private static final int[][] DRIPS_RIGHT = {{7, 1, 2}, {18, 2, 4}, {39, 1, 1}, {58, 1, 3}, {80, 2, 2}, {103, 1, 1}, {122, 2, 3}, {138, 1, 2}};
	private static final int[][] DRIPS_QUESTION = {{12, 1, 2}, {31, 2, 3}, {70, 1, 1}, {104, 2, 2}, {139, 1, 3}, {156, 1, 1}};
	/** The four corners that mark an empty place: where, and which way they open. */
	private static final int[][] CORNERS = {{4, 5, 1, 1}, {17, 5, -1, 1}, {4, 17, 1, -1}, {17, 17, -1, -1}};

	private final GearView view;

	GearPaint(GearView view) {
		this.view = view;
	}

	// ---- shapes -------------------------------------------------------------------------------------------

	void shapes(Pixels on) {
		plate(on, LEFT, DRIPS_LEFT);
		plate(on, RIGHT, DRIPS_RIGHT);
		for (int i = 0; i < view.pieces().size(); i++) {
			piece(on, view.pieces().get(i), GearView.piece(i), i == view.piecePicked());
		}
		list(on);
		scrollBar(on, view.notesLeft, GearView.NOTES_LEFT, LEFT + WIDE - 2);
		scrollBar(on, view.notesRight, GearView.NOTES_RIGHT, RIGHT + WIDE - 2);
		for (int i = 0; i < GearView.TABS; i++) {
			tab(on, i);
		}
		key(on);
		if (view.creative) {
			arrow(on, GearView.CREATIVE, 9, false, view.overCreative);
		}
		if (!view.asking) {
			focus(on);
		}
	}

	/** Draws {@code shape}, with a line of {@code rim} around it, into a part of the window. */
	private static void rimmed(Pixels on, Area part, int thick, int rim, Consumer<Pixels> shape) {
		Pixels drawn = new Pixels(part.w(), part.h());
		drawn.save();
		drawn.translate(-part.x(), -part.y());
		shape.accept(drawn);
		drawn.restore();
		drawn.outline(thick, rim);
		on.draw(drawn, part.x(), part.y());
	}

	private static void drips(Pixels on, int x, int y, int[][] drips) {
		for (int[] drip : drips) {
			on.fill(x + drip[0], y, drip[1], drip[2], Colors.INK);
		}
	}

	private static void plate(Pixels on, int x, int[][] drips) {
		rimmed(on, new Area(x - 2, TOP - 12, WIDE + 4, TALL + 18), 2, Colors.BONE, shape -> {
			shape.cut(x, TOP, WIDE, TALL, Colors.INK);
			shape.cut(x + 8, TOP - 10, 46, 11, Colors.INK);
			drips(shape, x, TOP + TALL, drips);
		});
		on.fill(x + 6, SPLIT, WIDE - 12, 1, FIELD);
	}

	private static void piece(Pixels on, Wire.GearPiece piece, Area at, boolean picked) {
		int x = LEFT + 6;
		int y = at.y() + 2;
		boolean relic = piece.kind().equals("RELIC");
		if (picked) {
			on.cut(at.x(), at.y(), at.w(), at.h(), LIFT);
			on.cut(x, y, 22, 22, Colors.TEXT);
		}
		on.cut(x + 1, y + 1, 20, 20, piece.icon() == null ? EMPTY : relic ? RELIC_FIELD : FIELD);
		if (piece.icon() == null) {
			for (int[] corner : CORNERS) {
				int color = relic ? RELIC_OFF : OFF;
				on.dot(x + corner[0], y + corner[1], color);
				on.dot(x + corner[0] + corner[2], y + corner[1], color);
				on.dot(x + corner[0], y + corner[1] + corner[3], color);
			}
		} else if (piece.kind().equals("BOON")) {
			GearArt.boon(piece.icon()).draw(on, x + 3, y + 3);
		} else if (!relic) {
			GearArt.item(on, piece.icon(), x + 3, y + 3);
		}
		for (int i = 0; i < piece.tiers(); i++) {
			on.fill(LEFT + WIDE - 8 - (piece.tiers() - i) * 5, y + 4, 4, 4, i < piece.tier() ? color(piece) : OFF);
		}
	}

	private void list(Pixels on) {
		for (int i = 0; i < GearView.ROWS && i + view.rows.at() < view.list().size(); i++) {
			Area at = GearView.row(i);
			int row = i + view.rows.at();
			if (row == view.rowPicked()) {
				on.cut(at.x(), at.y(), at.w(), at.h(), LIFT);
			}
			if (i > 0 && GearView.heading(view.list().get(row))) {
				on.fill(RIGHT + 6, at.y() - 1, WIDE - 12, 1, FIELD);
			}
		}
		if (view.rows.max() > 0) {
			Area at = GearView.LIST;
			bar(on, RIGHT + WIDE - 2, at.y(), at.h(), view.rows.at(), GearView.ROWS, view.list().size());
		}
	}

	private static void scrollBar(Pixels on, Scroll scroll, Area at, int x) {
		if (scroll.max() > 0) {
			bar(on, x, at.y(), at.h(), scroll.at(), at.h(), at.h() + scroll.max());
		}
	}

	/** A thin bar at the edge that says which part of the whole is showing. */
	private static void bar(Pixels on, int x, int y, int h, int from, int shown, int whole) {
		int length = Math.max(6, h * shown / whole);
		on.fill(x, y, 1, h, FIELD);
		on.fill(x, y + (h - length) * from / (whole - shown), 1, length, Colors.SOFT);
	}

	/** What a button lies on. Its rim is outside of {@code at}, 2 units wide. */
	private static void box(Pixels on, Area at, boolean lit) {
		rimmed(on, new Area(at.x() - 2, at.y() - 2, at.w() + 4, at.h() + 4), 2, lit ? Colors.GOLD : Colors.BONE,
				shape -> shape.cut(at.x(), at.y(), at.w(), at.h(), lit ? LIFT : Colors.INK));
	}

	/** A button with nothing but an arrow in its middle, {@code tall} units high (odd), to the right or to the left. */
	static void arrow(Pixels on, Area at, int tall, boolean right, boolean lit) {
		box(on, at, lit);
		int wide = tall / 2 + 1;
		int x = at.x() + (at.w() - wide) / 2;
		int y = at.y() + (at.h() - tall) / 2;
		for (int i = 0; i < wide; i++) {
			on.fill(right ? x + i : x + wide - 1 - i, y + i, 1, tall - 2 * i, lit ? Colors.GOLD : Colors.TEXT);
		}
	}

	private void tab(Pixels on, int i) {
		Area at = GearView.tab(i);
		boolean lit = i == 0 && view.side == GearView.Side.POWERS || i == 1 && view.side == GearView.Side.BAG || i == 2 && view.asking;
		box(on, at, lit);
		switch (i) {
			case 0 -> GearArt.POWERS.draw(on, at.x() + 4, at.y() + 3);
			case 1 -> {
				if (practice()) {
					GearArt.item(on, "nether_star", at.x() + 4, at.y() + 3);
				} else {
					GearArt.BAG.draw(on, at.x() + 4, at.y() + 3);
				}
			}
			default -> GearArt.FLAG.draw(on, at.x() + 4, at.y() + 3);
		}
	}

	private boolean practice() {
		return view.gear != null && view.gear.practice();
	}

	/** The cap of the key that closes the window. It ends at 443, wider for a key with a longer name. */
	private void key(Pixels on) {
		int w = keyWidth();
		rimmed(on, new Area(442 - w, 9, w + 2, 14), 1, Colors.BONE, shape -> shape.cut(443 - w, 10, w, 12, Colors.INK));
	}

	private int keyWidth() {
		return Math.max(12, PixelFont.BOLD.width(view.closeKey) * 2 / 3 + 6);
	}

	/** Where the keyboard is. */
	private void focus(Pixels on) {
		if (view.focus != null) {
			on.frame(view.focus.x(), view.focus.y(), view.focus.w(), view.focus.h(), Colors.GOLD);
		}
	}

	// ---- letters ------------------------------------------------------------------------------------------

	void words(Sheet on) {
		on.centered(PixelFont.BOLD, "던전 장비", 241, 7, 2, Colors.INK);
		on.centered(PixelFont.BOLD, "던전 장비", 240, 6, 2, Colors.TEXT);
		on.right(PixelFont.BOLD, view.closeKey, 443 - (keyWidth() - on.width(PixelFont.BOLD, view.closeKey)) / 2, 11, Colors.TEXT);
		on.text(PixelFont.NORMAL, "닫기", 447, 11, Colors.TEXT);
		on.centered(PixelFont.BOLD, "장비", LEFT + 31, TOP - 9, Colors.TEXT);
		on.centered(PixelFont.BOLD, sideName(), RIGHT + 31, TOP - 9, Colors.TEXT);
		tabWords(on);
		if (view.gear == null) {
			return;
		}
		on.centered(PixelFont.NORMAL, view.gear.place(), 240, 27, Colors.SOFT);
		for (int i = 0; i < view.pieces().size(); i++) {
			pieceWords(on, view.pieces().get(i), GearView.piece(i));
		}
		if (view.piecePicked() >= 0) {
			notes(on, view.pieces().get(view.piecePicked()).notes(), GearView.NOTES_LEFT, view.notesLeft, null, 2);
		}
		listWords(on);
	}

	private String sideName() {
		return switch (view.side) {
			case STATS -> "능력치";
			case POWERS -> "강화 " + (view.gear == null ? 0 : view.gear.held());
			case BAG -> "보상";
		};
	}

	/** What the button at the bottom says. */
	String tabName(int i) {
		return switch (i) {
			case 0 -> "강화 목록";
			case 1 -> practice() ? "연습 메뉴" : "보상 가방";
			default -> practice() ? "나가기" : "던전 포기";
		};
	}

	private void tabWords(Sheet on) {
		for (int i = 0; i < GearView.TABS; i++) {
			Area at = GearView.tab(i);
			on.text(PixelFont.NORMAL, tabName(i), at.x() + 23, at.y() + 6, i == 2 ? Colors.RED : Colors.TEXT);
		}
		if (view.gear != null) {
			Area at = GearView.tab(0);
			on.right(PixelFont.BOLD, String.valueOf(view.gear.held()), at.x() + at.w() - 5, at.y() + 6, Colors.GOLD);
		}
	}

	private void pieceWords(Sheet on, Wire.GearPiece piece, Area at) {
		int x = LEFT + 32;
		int end = LEFT + WIDE - 8;
		double top = at.y() + 3.5;
		int nameEnd = end - (piece.tiers() > 0 ? piece.tiers() * 5 + 2 : 0);
		if (piece.kind().equals("RELIC")) {
			on.right(PixelFont.BOLD, view.relicKey, end, top, Colors.VIOLET);
			nameEnd -= (int) on.width(PixelFont.BOLD, view.relicKey) + 2;
			if (piece.icon() != null) {
				on.image(Icons.relic(piece.icon()), LEFT + 9, at.y() + 5, 16);
			}
		}
		on.text(PixelFont.BOLD, on.cut(PixelFont.BOLD, piece.name(), nameEnd - x), x, top, color(piece));
		on.text(PixelFont.NORMAL, on.cut(PixelFont.NORMAL, piece.line(), LEFT + WIDE - 4 - x), x, top + 11, Colors.SOFT);
	}

	private void listWords(Sheet on) {
		List<Wire.GearRow> rows = view.list();
		int x = RIGHT + 6;
		int end = RIGHT + WIDE - 6;
		if (rows.isEmpty()) {
			on.centered(PixelFont.NORMAL, "아직 얻은 강화가 없어요", RIGHT + WIDE / 2.0, 90, Colors.DIM);
		}
		for (int i = 0; i < GearView.ROWS && i + view.rows.at() < rows.size(); i++) {
			Wire.GearRow row = rows.get(i + view.rows.at());
			int top = GearView.row(i).y() + 1;
			boolean stat = view.side == GearView.Side.STATS;
			boolean picked = i + view.rows.at() == view.rowPicked();
			int usual = GearView.heading(row) ? Colors.DIM : picked ? Colors.TEXT : Colors.SOFT;
			double room = end - x;
			if (row.value() != null) {
				on.right(PixelFont.BOLD, row.value(), end, top, stat ? tone(row.tone(), Colors.TEXT) : Colors.TEXT);
				room -= on.width(PixelFont.BOLD, row.value()) + 3;
			}
			on.text(PixelFont.NORMAL, on.cut(PixelFont.NORMAL, row.name(), room), x, top, stat ? usual : tone(row.tone(), usual));
		}
		Wire.GearRow picked = view.rowPicked() < 0 ? null : rows.get(view.rowPicked());
		notes(on, view.rowNotes(), GearView.NOTES_RIGHT, view.notesRight, picked, 0);
	}

	/** The notes, under the name of the row they belong to if there is one, moved up by {@code scroll}. */
	private void notes(Sheet on, List<Wire.GearNote> notes, Area at, Scroll scroll, Wire.GearRow row, int gap) {
		double length = row == null ? 0 : Sheet.LINE + 1;
		for (Wire.GearNote note : notes) {
			length += lines(on, note, at).size() * Sheet.LINE + gap;
		}
		scroll.fit((int) Math.ceil(length) - gap, at.h());
		double y = at.y() - scroll.at();
		if (row != null) {
			int color = view.side == GearView.Side.STATS ? Colors.TEXT : tone(row.tone(), Colors.TEXT);
			if (shows(at, y)) {
				on.text(PixelFont.BOLD, row.name(), at.x(), y, color);
			}
			y += Sheet.LINE + 1;
		}
		for (Wire.GearNote note : notes) {
			y = note(on, note, at, y) + gap;
		}
	}

	/** Whether a line that begins here fits in as a whole; there are no half lines at the ends. */
	private static boolean shows(Area at, double y) {
		return y >= at.y() && y + Sheet.LINE <= at.y() + at.h();
	}

	/** Draws one note from {@code y} on and returns where it ends. */
	private static double note(Sheet on, Wire.GearNote note, Area at, double y) {
		double indent = indent(on, note);
		int color = note.head() == null ? tone(note.tone(), Colors.SOFT) : Colors.SOFT;
		if (note.head() != null && shows(at, y)) {
			on.text(PixelFont.BOLD, note.head(), at.x(), y, tone(note.tone(), Colors.SOFT));
		}
		if (note.value() != null && shows(at, y)) {
			on.right(PixelFont.NORMAL, note.value(), at.x() + at.w(), y, color);
		}
		for (String line : lines(on, note, at)) {
			if (shows(at, y)) {
				on.text(PixelFont.NORMAL, line, at.x() + indent, y, color);
			}
			indent = 0;
			y += Sheet.LINE;
		}
		return y;
	}

	/** The note's text in lines: the first begins after its head, all end before its value. */
	private static List<String> lines(Sheet on, Wire.GearNote note, Area at) {
		double value = note.value() == null ? 0 : on.width(PixelFont.NORMAL, note.value()) + 4;
		return on.wrap(PixelFont.NORMAL, note.text(), indent(on, note), at.w() - value);
	}

	private static double indent(Sheet on, Wire.GearNote note) {
		return note.head() == null ? 0 : on.width(PixelFont.BOLD, note.head() + "  ");
	}

	private static int color(Wire.GearPiece piece) {
		return piece.kind().equals("WEAPON") ? TIERS[Math.clamp(piece.tier(), 1, TIERS.length) - 1] : tone(piece.tone(), Colors.TEXT);
	}

	private static int tone(String name, int usual) {
		return switch (name) {
			case "TEXT" -> Colors.TEXT;
			case "SOFT" -> Colors.SOFT;
			case "DIM" -> Colors.DIM;
			case "RED" -> Colors.RED;
			case "GOLD" -> Colors.GOLD;
			case "VIOLET" -> Colors.VIOLET;
			case "BLUE" -> Colors.BLUE;
			case "GREEN" -> Colors.GREEN;
			case null, default -> usual;
		};
	}

	// ---- the question -------------------------------------------------------------------------------------

	/** Draws the question's plate. The canvas covers {@link #QUESTION}. */
	void questionShapes(Pixels on) {
		on.translate(-QUESTION.x(), -QUESTION.y());
		rimmed(on, QUESTION, 2, ALARM, shape -> {
			shape.cut(156, 92, 168, 78, Colors.INK);
			drips(shape, 156, 170, DRIPS_QUESTION);
		});
		on.fill(GearView.STAY.x(), GearView.STAY.y(), GearView.STAY.w(), GearView.STAY.h(), Colors.TEXT);
		on.fill(GearView.QUIT.x(), GearView.QUIT.y(), GearView.QUIT.w(), GearView.QUIT.h(), QUIT_FIELD);
		focus(on);
	}

	void questionWords(Sheet on) {
		double left = -QUESTION.x();
		double top = -QUESTION.y();
		on.centered(PixelFont.BOLD, "던전을 포기할까요?", left + 240, top + 97, Colors.TEXT);
		List<String> lines = view.gear == null ? List.of() : on.wrap(PixelFont.NORMAL, view.gear.quit(), 0, 156);
		double y = top + 97 + (68 + 10 - 18 - lines.size() * Sheet.LINE) / 2.0;
		for (String line : lines) {
			on.centered(PixelFont.NORMAL, line, left + 240, y, Colors.SOFT);
			y += Sheet.LINE;
		}
		button(on, STAY, PixelFont.BOLD, GearView.STAY, Colors.INK);
		button(on, LEAVE, PixelFont.NORMAL, GearView.QUIT, QUIT_TEXT);
	}

	private static void button(Sheet on, String text, PixelFont font, Area at, int color) {
		on.centered(font, text, at.x() + at.w() / 2.0 - QUESTION.x(), at.y() + 4 - QUESTION.y(), color);
	}
}
