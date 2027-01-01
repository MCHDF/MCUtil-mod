package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.net.Wire;
import java.util.List;

/**
 * What the equipment window shows at the moment: what the plugin said last, which list is open and what is picked,
 * and where all of it is. {@link GearPaint} draws it.
 */
final class GearView {
	/** The lists the right side can show. */
	enum Side {
		STATS, POWERS, BAG
	}

	static final int ROWS = 8;
	static final int TABS = 3;
	/** The left upper corners of the two plates and their size. */
	static final int LEFT = 12;
	static final int RIGHT = 318;
	static final int TOP = 36;
	static final int WIDE = 150;
	static final int TALL = 184;
	/** The line between a list and the notes under it. */
	static final int SPLIT = 157;
	static final Area NOTES_LEFT = new Area(LEFT + 6, SPLIT + 4, WIDE - 12, TOP + TALL - SPLIT - 6);
	static final Area NOTES_RIGHT = new Area(RIGHT + 6, SPLIT + 4, WIDE - 12, TOP + TALL - SPLIT - 6);
	static final Area LIST = new Area(RIGHT + 3, TOP + 5, WIDE - 6, ROWS * 14);
	/** The arrow back to the creative inventory. */
	static final Area CREATIVE = new Area(LEFT, 5, 16, 16);
	static final Area STAY = new Area(162, 147, 76, 18);
	static final Area QUIT = new Area(242, 147, 76, 18);

	private static final int PIECE_GAP = 28;
	private static final int ROW_GAP = 14;
	/** The row picked at first: what the damage taken is made of. */
	private static final int FIRST_STAT = 3;

	/** Null until the plugin has answered. */
	Wire.Gear gear;
	Side side = Side.STATS;
	/** The question whether to give up is open. */
	boolean asking;
	/** The player is in creative mode, so there is another inventory to go back to. */
	boolean creative;
	/** The cursor or the keyboard is on the arrow there. */
	boolean overCreative;
	/** The spot the keyboard is on, or null. */
	Area focus;
	/** How the keys that matter here are called. */
	String closeKey = "E";
	String relicKey = "F";

	final Scroll rows = new Scroll();
	final Scroll notesLeft = new Scroll();
	final Scroll notesRight = new Scroll();

	private int piece;
	private int row = FIRST_STAT;
	/** What the cursor or the keyboard is on; it is shown instead of what is picked. -1 for nothing. */
	private int overPiece = -1;
	private int overRow = -1;

	// ---- where things are ---------------------------------------------------------------------------------

	static Area piece(int i) {
		return new Area(LEFT + 3, TOP + 5 + i * PIECE_GAP, WIDE - 6, 26);
	}

	/** The place of the row that is {@code i} below the first one showing. */
	static Area row(int i) {
		return new Area(LIST.x(), LIST.y() + i * ROW_GAP, LIST.w(), 13);
	}

	static Area tab(int i) {
		return new Area(109 + i * 90, 236, 82, 22);
	}

	// ---- what there is ------------------------------------------------------------------------------------

	void show(Wire.Gear gear) {
		this.gear = gear;
		rows.fit(list().size(), ROWS);
	}

	List<Wire.GearPiece> pieces() {
		return gear == null ? List.of() : gear.pieces();
	}

	List<Wire.GearRow> list() {
		return gear == null ? List.of() : switch (side) {
			case STATS -> gear.stats();
			case POWERS -> gear.powers();
			case BAG -> gear.bag();
		};
	}

	static boolean heading(Wire.GearRow row) {
		return row.value() == null && row.notes() == null;
	}

	/** Whether the row can be picked, {@code i} counted from the start of the list. */
	boolean pickable(int i) {
		return side != Side.BAG && i >= 0 && i < list().size() && !heading(list().get(i));
	}

	/** The piece whose notes show, -1 for none. */
	int piecePicked() {
		int shown = overPiece >= 0 ? overPiece : piece;
		return shown < pieces().size() ? shown : -1;
	}

	/** The row whose notes show, -1 for none. */
	int rowPicked() {
		int shown = overRow >= 0 ? overRow : row;
		return pickable(shown) ? shown : -1;
	}

	/** What is written under the list. */
	List<Wire.GearNote> rowNotes() {
		if (side == Side.BAG) {
			return gear == null ? List.of() : gear.bagNotes();
		}
		return rowPicked() < 0 ? List.of() : list().get(rowPicked()).notes();
	}

	// ---- what the player does -----------------------------------------------------------------------------

	void pickPiece(int i) {
		piece = i;
		notesLeft.reset();
	}

	void pickRow(int i) {
		row = i;
		notesRight.reset();
	}

	/** Shows this list, or the stats again if it is the one already open. */
	void open(Side wanted) {
		side = side == wanted ? Side.STATS : wanted;
		row = side == Side.STATS ? FIRST_STAT : 0;
		overRow = -1;
		rows.reset();
		rows.fit(list().size(), ROWS);
		notesRight.reset();
	}

	/** The cursor or the keyboard is on this piece and this row, -1 for none. Returns whether that is new. */
	boolean over(int piece, int row) {
		int shownRow = pickable(row) ? row : -1;
		if (piece == overPiece && shownRow == overRow) {
			return false;
		}
		if (piece != overPiece) {
			notesLeft.reset();
		}
		if (shownRow != overRow) {
			notesRight.reset();
		}
		overPiece = piece;
		overRow = shownRow;
		return true;
	}
}
