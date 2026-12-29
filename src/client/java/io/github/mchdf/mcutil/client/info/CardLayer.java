package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.boss.BossHud;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** Plays the {@link FloorCard} the server sends, and tells the {@link Corner} when its stair has arrived there. */
final class CardLayer implements Hud.Layer {
	/** Seconds a card may wait until it can be seen, such as while the dungeon still loads. */
	private static final double PATIENCE = 30;
	/** GUI pixels to one pixel of the soft light at the edges. */
	private static final int GLOW_SIZE = 2;

	/** A line of the card and its canvas. */
	private record Written(CardLine line, Canvas canvas) {
	}

	private final Corner corner;
	private final Canvas glow = new Canvas("card_glow", 1, 1);
	private final Canvas panel = new Canvas("card", FloorCard.PANEL_WIDTH, FloorCard.PANEL_HEIGHT);
	private final Canvas stair = new Canvas("card_stair", FloorCard.STAIR_WIDTH, FloorCard.STAIR_HEIGHT);
	private final Canvas[] letters = {new Canvas("card_head", 1, 1), new Canvas("card_sub", 1, 1)};
	private final List<Written> lines = new ArrayList<>();

	private @Nullable FloorCard card;
	private double sent;
	/** When the card was first seen, or NaN. */
	private double began;
	private int scale;

	CardLayer(Corner corner) {
		this.corner = corner;
	}

	void show(Wire.Card message) {
		card = new FloorCard(message, corner.depth(), Settings.calm());
		sent = Hud.now();
		began = Double.NaN;
		scale = 0;
		if (card.arrives()) {
			corner.hold();
		} else {
			corner.release();
		}
	}

	void clear() {
		card = null;
		glow.close();
		panel.close();
		stair.close();
		for (Canvas canvas : letters) {
			canvas.close();
		}
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, View view) {
		if (card == null) {
			return;
		}
		if (Double.isNaN(began)) {
			// The bar of the boss just beaten crumbles in the same place first.
			if (BossHud.shown()) {
				return;
			}
			began = view.now();
		}
		double t = view.now() - began;
		if (t >= card.landing()) {
			corner.release();
		}
		if (t >= card.length() || began - sent > PATIENCE) {
			corner.release();
			clear();
			return;
		}
		prepare(view);
		int middle = view.width() / 2;
		glow.draw(graphics, 0, 0, GLOW_SIZE, card.glow(t));
		panel.paint(on -> card.paintPanel(on, t));
		panel.draw(graphics, middle - FloorCard.PANEL_WIDTH / 2, FloorCard.PANEL_TOP);
		for (Written written : lines) {
			CardLine line = written.line;
			written.canvas.draw(graphics, middle - (double) (line.width(scale) / 2) / scale,
					line.middle() - (double) (line.height(scale) / 2) / scale, 1.0 / scale, card.alpha(line, t));
		}
		double targetX = corner.stairX(view) - middle;
		double targetY = corner.stairY();
		int left = (int) Math.floor(card.stairX(t, targetX)) - FloorCard.STAIR_LEFT;
		int top = (int) Math.floor(card.stairY(t, targetY)) - FloorCard.STAIR_TOP;
		stair.paint(on -> {
			on.translate(-left, -top);
			card.paintStair(on, t, targetX, targetY);
		});
		stair.draw(graphics, middle + left, top);
	}

	/** Paints what does not move, once and again when the window changes. */
	private void prepare(View view) {
		int width = Math.ceilDiv(view.width(), GLOW_SIZE);
		int height = Math.ceilDiv(view.height(), GLOW_SIZE);
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		if (guiScale == scale && width == glow.width() && height == glow.height()) {
			return;
		}
		scale = guiScale;
		glow.resize(width, height);
		glow.paint(card::paintGlow);
		lines.clear();
		for (CardLine line : card.lines()) {
			Canvas canvas = letters[lines.size()];
			canvas.resize(line.width(scale), line.height(scale));
			canvas.paint(on -> line.paint(on, scale));
			lines.add(new Written(line, canvas));
		}
	}
}
