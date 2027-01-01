package io.github.mchdf.mcutil.client.gear;

import com.mojang.blaze3d.platform.Window;
import io.github.mchdf.mcutil.client.Link;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.FullScreen;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The equipment window (던전 장비창), which takes the place of the inventory in the dungeon. The game goes on behind it. */
public final class GearScreen extends Screen implements FullScreen {
	private static final Area WINDOW = new Area(0, 0, Fit.WIDTH, Fit.HEIGHT);
	private static final int BACKDROP = 0xCC0C0509;
	/** How often a second the flames are drawn anew. */
	private static final int FLAMES_RATE = 30;
	/** How far the notes move with one step of the mouse wheel, in units. */
	private static final int NOTE_STEP = Sheet.LINE;

	private final GearView view = new GearView();
	private final GearPaint paint = new GearPaint(view);
	private final List<GearSpot> pieces = new ArrayList<>();
	private final List<GearSpot> rows = new ArrayList<>();
	private final List<GearSpot> tabs = new ArrayList<>();
	private final GearSpot creative = new GearSpot(GearView.CREATIVE, this::creative);
	private final GearSpot stay = new GearSpot(GearView.STAY, () -> ask(false));
	private final GearSpot quit = new GearSpot(GearView.QUIT, this::quit);

	private final Canvas floor = canvas("floor", GearScene.FLOOR);
	private final Canvas flames = canvas("flames", GearScene.FLAMES);
	private final Canvas shapes = canvas("shapes", WINDOW);
	private final Canvas question = canvas("question", GearPaint.QUESTION);
	private final Canvas words = new Canvas("gear/words", 1, 1);
	private final Canvas questionWords = new Canvas("gear/question_words", 1, 1);

	private Fit fit = new Fit(1, 1, 0, 0);
	private double guiScale = 1;
	private boolean changed;
	private long flamesAt = -1;

	public GearScreen() {
		super(Component.literal("던전 장비"));
		for (int i = 0; i < 4; i++) {
			int piece = i;
			pieces.add(new GearSpot(GearView.piece(i), () -> view.pickPiece(piece)));
		}
		for (int i = 0; i < GearView.ROWS; i++) {
			int row = i;
			rows.add(new GearSpot(GearView.row(i), () -> view.pickRow(row + view.rows.at())));
		}
		tabs.add(new GearSpot(GearView.tab(0), () -> view.open(GearView.Side.POWERS)));
		tabs.add(new GearSpot(GearView.tab(1), this::bag));
		tabs.add(new GearSpot(GearView.tab(2), this::giveUp));
		floor.paint(GearScene::floor);
	}

	private static Canvas canvas(String name, Area part) {
		return new Canvas("gear/" + name, part.w(), part.h());
	}

	public static void listen() {
		Session.on(Wire.Gear.class, gear -> {
			if (Minecraft.getInstance().gui.screen() instanceof GearScreen open) {
				open.show(gear);
			}
		});
		CreativeArrow.listen();
	}

	private void show(Wire.Gear gear) {
		view.show(gear);
		update();
	}

	// ---- opening and closing ------------------------------------------------------------------------------

	@Override
	public void added() {
		super.added();
		Link.send(new Wire.GearOpen());
		// What the plugin said when the window was open last, until it answers.
		Wire.Gear known = Session.get(Wire.Gear.class);
		if (known != null) {
			show(known);
		}
	}

	@Override
	public void removed() {
		super.removed();
		Link.send(new Wire.GearClose());
		for (Canvas canvas : List.of(floor, flames, shapes, question, words, questionWords)) {
			canvas.close();
		}
	}

	@Override
	protected void init() {
		Window window = minecraft.getWindow();
		guiScale = window.getGuiScale();
		fit = Fit.of(window.getWidth(), window.getHeight(), (int) guiScale);
		resize(words, WINDOW);
		resize(questionWords, GearPaint.QUESTION);
		for (List<GearSpot> spots : List.of(pieces, rows, tabs, List.of(creative, stay, quit))) {
			for (GearSpot spot : spots) {
				spot.place(fit, guiScale);
				addRenderableWidget(spot);
			}
		}
		view.closeKey = minecraft.options.keyInventory.getTranslatedKeyMessage().getString().toUpperCase();
		view.relicKey = minecraft.options.keySwapOffhand.getTranslatedKeyMessage().getString().toUpperCase();
		update();
	}

	private void resize(Canvas canvas, Area part) {
		canvas.resize((int) Math.ceil(part.w() * fit.dotsPerUnit()), (int) Math.ceil(part.h() * fit.dotsPerUnit()));
	}

	@Override
	public void tick() {
		if (!Session.playing()) {
			super.onClose();
		} else if (view.creative != minecraft.player.hasInfiniteMaterials()) {
			update();
		}
	}

	/** Escape and the inventory key take back the question first. */
	@Override
	public void onClose() {
		if (view.asking) {
			ask(false);
		} else {
			super.onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	// ---- what the player does -----------------------------------------------------------------------------

	private boolean practice() {
		return view.gear != null && view.gear.practice();
	}

	/** In practice nothing is won, so the bag's place leads to the plugin's menu for practising. */
	private void bag() {
		if (practice()) {
			Link.send(new Wire.GearAction("practice"));
		} else {
			view.open(GearView.Side.BAG);
		}
	}

	private void giveUp() {
		if (practice()) {
			quit();
		} else {
			ask(true);
		}
	}

	private void ask(boolean asking) {
		view.asking = asking;
		update();
		setFocused(asking ? stay : tabs.get(2));
	}

	/** Opens the inventory as its key does; in creative mode the game makes the list of all items of it. */
	private void creative() {
		minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
	}

	private void quit() {
		Link.send(new Wire.GearAction("quit"));
		super.onClose();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		// At the end of what shows of a list, the arrows move the list on instead of leaving it.
		if (event.isDown() && getFocused() == rows.getLast() && view.rows.by(1) || event.isUp() && getFocused() == rows.getFirst() && view.rows.by(-1)) {
			update();
			return true;
		}
		boolean used = super.keyPressed(event);
		update();
		return used;
	}

	/** Minecraft counts only clicks as using the mouse; here pointing at something does as well. */
	@Override
	public void mouseMoved(double x, double y) {
		minecraft.setLastInputType(InputType.MOUSE);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		boolean used = super.mouseClicked(event, doubleClick);
		update();
		return used;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		int steps = (int) -Math.signum(scrollY);
		boolean moved = false;
		if (!view.asking) {
			if (over(GearView.NOTES_LEFT, x, y)) {
				moved = view.notesLeft.by(steps * NOTE_STEP);
			} else if (over(GearView.NOTES_RIGHT, x, y)) {
				moved = view.notesRight.by(steps * NOTE_STEP);
			} else if (over(GearView.LIST, x, y)) {
				moved = view.rows.by(steps);
			}
		}
		if (moved) {
			update();
		}
		return moved;
	}

	private boolean over(Area area, double x, double y) {
		return area.has((x * guiScale - fit.left()) / fit.unit(), (y * guiScale - fit.top()) / fit.unit());
	}

	/** Brings the spots in line with what the window shows now, and has it drawn anew. */
	private void update() {
		for (int i = 0; i < pieces.size(); i++) {
			boolean there = i < view.pieces().size();
			pieces.get(i).set(there && !view.asking, there ? view.pieces().get(i).name() + ", " + view.pieces().get(i).line() : "");
		}
		for (int i = 0; i < rows.size(); i++) {
			int row = i + view.rows.at();
			boolean there = view.pickable(row);
			rows.get(i).set(there && !view.asking, there ? view.list().get(row).name() + ' ' + view.list().get(row).value() : "");
		}
		for (int i = 0; i < tabs.size(); i++) {
			tabs.get(i).set(view.gear != null && !view.asking, paint.tabName(i));
		}
		view.creative = minecraft.player.hasInfiniteMaterials();
		creative.set(view.creative && !view.asking, "크리에이티브 인벤토리");
		stay.set(view.asking, GearPaint.STAY);
		quit.set(view.asking, GearPaint.LEAVE);
		changed = true;
	}

	/** Shows what the cursor or, if that was used last, the keyboard is on. */
	private void look(int mouseX, int mouseY) {
		GuiEventListener at = minecraft.getLastInputType().isKeyboard() ? getFocused() : null;
		Area focus = at instanceof GearSpot spot && spot.isActive() ? spot.area : null;
		int piece = -1;
		int row = -1;
		for (int i = 0; i < pieces.size(); i++) {
			if (focus == null ? pieces.get(i).isMouseOver(mouseX, mouseY) : pieces.get(i) == at) {
				piece = i;
			}
		}
		for (int i = 0; i < rows.size(); i++) {
			if (focus == null ? rows.get(i).isMouseOver(mouseX, mouseY) : rows.get(i) == at) {
				row = i + view.rows.at();
			}
		}
		boolean overCreative = focus == null ? creative.isMouseOver(mouseX, mouseY) : creative == at;
		if (view.over(piece, row) || focus != view.focus || overCreative != view.overCreative) {
			view.focus = focus;
			view.overCreative = overCreative;
			changed = true;
		}
	}

	// ---- drawing ------------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.fill(0, 0, width, height, BACKDROP);
		minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		look(mouseX, mouseY);
		paint();
		double t = Hud.now();
		draw(graphics, floor, GearScene.FLOOR, fit.unit(), GearScene.breath(t));
		draw(graphics, flames, GearScene.FLAMES, fit.unit(), 1);
		draw(graphics, shapes, WINDOW, fit.unit(), 1);
		graphics.nextStratum();
		GearFigure.draw(graphics, fit, guiScale, mouseX, mouseY);
		graphics.nextStratum();
		draw(graphics, words, WINDOW, fit.dot(), 1);
		if (view.asking) {
			graphics.nextStratum();
			graphics.fill(0, 0, width, height, GearPaint.DIMMED);
			draw(graphics, question, GearPaint.QUESTION, fit.unit(), 1);
			draw(graphics, questionWords, GearPaint.QUESTION, fit.dot(), 1);
		}
	}

	private void paint() {
		long now = (long) (Hud.now() * FLAMES_RATE);
		if (now != flamesAt) {
			flamesAt = now;
			flames.paint(on -> GearScene.flames(on, (double) now / FLAMES_RATE));
		}
		if (!changed) {
			return;
		}
		changed = false;
		// The words first: only they tell how far the notes can be scrolled.
		words.paint(on -> paint.words(new Sheet(on, fit.dotsPerUnit())));
		shapes.paint(paint::shapes);
		if (view.asking) {
			question.paint(paint::questionShapes);
			questionWords.paint(on -> paint.questionWords(new Sheet(on, fit.dotsPerUnit())));
		}
	}

	/** Places a canvas on its part of the window, each of its pixels {@code size} screen pixels large. */
	private void draw(GuiGraphicsExtractor graphics, Canvas canvas, Area part, double size, double alpha) {
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) (fit.x(part) / guiScale), (float) (fit.y(part) / guiScale));
		graphics.pose().scale((float) (size / guiScale));
		canvas.draw(graphics, 0, 0, alpha);
		graphics.pose().popMatrix();
	}
}
