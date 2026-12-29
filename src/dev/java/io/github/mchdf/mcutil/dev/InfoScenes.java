package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.info.CardLine;
import io.github.mchdf.mcutil.client.info.FloorCard;
import io.github.mchdf.mcutil.client.info.RoomName;
import io.github.mchdf.mcutil.client.info.RunInfo;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;

/** The lines under the minimap in every zone and the cards of floors, in pixels of the screen at GUI scale 3. */
public final class InfoScenes {
	private InfoScenes() {
	}

	public static void add(Preview preview) {
		info(preview, "info-shallow", new Wire.Info(1, 1, 4, 1, null, null, 0, false));
		info(preview, "info-middle", new Wire.Info(1, 4, 4, 4, null, null, 0, false));
		info(preview, "info-deep", new Wire.Info(2, 3, 4, 7, "사냥꾼의 가호 · 방 2개", null, 0, false));
		info(preview, "info-abyss", new Wire.Info(3, 2, 5, 10, "피의 가호 · 방 1개", "회복량 −50%", 2, false));
		info(preview, "info-down", new Wire.Info(1, 2, 3, 2, null, null, 0, true));
		String seek = "보스 방을 찾아 처치하세요";
		card(preview, "card-floor", new Wire.Card("floor", 2, 3, 4, 7, false, seek), 6, false);
		card(preview, "card-first", new Wire.Card("floor", 1, 1, 4, 1, false, "이번 회차는 4층이에요 · " + seek), 0, false);
		card(preview, "card-zone", new Wire.Card("floor", 2, 1, 4, 5, false, "이번 회차는 4층이에요 · " + seek), 4, false);
		card(preview, "card-awakened", new Wire.Card("floor", 3, 1, 5, 9, true, "이번 회차부터 모든 보스가 각성한 채로 나타나요"), 8, false);
		card(preview, "card-clear", new Wire.Card("clear", 2, 3, 4, 7, false, "방 가운데 자석석을 우클릭하면 다음 층으로 가요"), 7, false);
		card(preview, "card-run", new Wire.Card("run", 2, 4, 4, 8, false, "보상이 확정됐어요. 자석석을 우클릭해 귀환하거나 계속하세요"), 8, false);
		card(preview, "card-calm", new Wire.Card("floor", 3, 1, 5, 9, true, "이번 회차부터 모든 보스가 각성한 채로 나타나요"), 8, true);
		name(preview, "name-start", "시작 방");
		name(preview, "name-shop", "상점");
	}

	private static void card(Preview preview, String name, Wire.Card card, int lastDepth, boolean calm) {
		FloorCard shown = new FloorCard(card, lastDepth, calm);
		preview.scene(name, 1440, 810, (on, t) -> card(on, shown, t));
	}

	/** The card on a whole screen, as the game puts its parts together. */
	private static void card(Pixels on, FloorCard card, double t) {
		if (t > card.length()) {
			return;
		}
		Pixels glow = new Pixels(240, 135);
		card.paintGlow(glow);
		on.alpha = card.glow(t);
		enlarged(on, glow, 0, 0, 6);
		on.alpha = 1;
		Pixels panel = new Pixels(FloorCard.PANEL_WIDTH, FloorCard.PANEL_HEIGHT);
		card.paintPanel(panel, t);
		enlarged(on, panel, 720 - FloorCard.PANEL_WIDTH / 2 * 3, FloorCard.PANEL_TOP * 3, 3);
		for (CardLine line : card.lines()) {
			Pixels letters = new Pixels(line.width(3), line.height(3));
			line.paint(letters, 3);
			on.alpha = card.alpha(line, t);
			on.draw(letters, 720 - line.width(3) / 2, line.middle() * 3 - line.height(3) / 2);
			on.alpha = 1;
		}
		int x = (int) Math.floor(card.stairX(t, 160)) - FloorCard.STAIR_LEFT;
		int y = (int) Math.floor(card.stairY(t, 100)) - FloorCard.STAIR_TOP;
		Pixels stair = new Pixels(FloorCard.STAIR_WIDTH, FloorCard.STAIR_HEIGHT);
		stair.translate(-x, -y);
		card.paintStair(stair, t, 160, 100);
		enlarged(on, stair, 720 + x * 3, y * 3, 3);
	}

	private static void enlarged(Pixels on, Pixels small, int x, int y, int by) {
		on.image(new Image(small.width, small.height, small.argb), 0, 0, small.width, small.height, x, y, small.width * by, small.height * by);
	}

	private static void name(Preview preview, String name, String text) {
		RoomName plate = new RoomName(text, 3);
		preview.scene(name, plate.width(), plate.height(), (on, t) -> plate.paint(on));
	}

	private static void info(Preview preview, String name, Wire.Info info) {
		RunInfo lines = new RunInfo(info, 3, 270);
		preview.scene(name, lines.width(), lines.height(), (on, t) -> lines.paint(on, 1));
	}
}
