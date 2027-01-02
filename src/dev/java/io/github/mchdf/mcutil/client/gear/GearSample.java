package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import io.github.mchdf.mcutil.net.Wire.GearNote;
import io.github.mchdf.mcutil.net.Wire.GearPiece;
import io.github.mchdf.mcutil.net.Wire.GearRow;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** The equipment window with the design's examples in it, put together without the game; only the character is missing. */
public final class GearSample {
	private GearSample() {
	}

	/** Draws a screen of this size, in screen pixels: {@code on} has to be as large. */
	public static void draw(Pixels on, int guiScale, String state, double t) {
		Fit fit = Fit.of(on.width, on.height, guiScale);
		GearView view = new GearView();
		view.show(switch (state) {
			case "novice" -> novice();
			case "long" -> longest();
			case "dagger" -> dagger();
			default -> hero();
		});
		switch (state) {
			case "powers" -> {
				view.open(GearView.Side.POWERS);
				view.pickPiece(1);
				view.pickRow(6);
			}
			case "bag" -> {
				view.open(GearView.Side.BAG);
				view.pickPiece(2);
			}
			case "quit" -> view.asking = true;
			case "creative" -> view.creative = true;
			default -> {
			}
		}
		GearPaint paint = new GearPaint(view);
		on.fill(0, 0, on.width, on.height, 0xCC0C0509);
		Area window = new Area(0, 0, Fit.WIDTH, Fit.HEIGHT);
		on.alpha = GearScene.breath(t);
		shapes(on, fit, GearScene.FLOOR, GearScene::floor);
		on.alpha = 1;
		shapes(on, fit, GearScene.FLAMES, flames -> GearScene.flames(flames, t));
		words(new Pixels(1, 1), fit, window, paint::words);
		shapes(on, fit, window, paint::shapes);
		words(on, fit, window, paint::words);
		if (view.asking) {
			on.fill(0, 0, on.width, on.height, GearPaint.DIMMED);
			shapes(on, fit, GearPaint.QUESTION, paint::questionShapes);
			words(on, fit, GearPaint.QUESTION, paint::questionWords);
		}
	}

	private static void shapes(Pixels on, Fit fit, Area part, Consumer<Pixels> painter) {
		Pixels drawn = new Pixels(part.w(), part.h());
		painter.accept(drawn);
		lay(on, drawn, fit, part, fit.unit());
	}

	private static void words(Pixels on, Fit fit, Area part, Consumer<Sheet> painter) {
		Pixels drawn = new Pixels((int) Math.ceil(part.w() * fit.dotsPerUnit()), (int) Math.ceil(part.h() * fit.dotsPerUnit()));
		painter.accept(new Sheet(drawn, fit.dotsPerUnit()));
		lay(on, drawn, fit, part, fit.dot());
	}

	private static void lay(Pixels on, Pixels drawn, Fit fit, Area part, double size) {
		for (int y = 0; y < drawn.height * size; y++) {
			for (int x = 0; x < drawn.width * size; x++) {
				on.dot(fit.x(part) + x, fit.y(part) + y, drawn.argb[(int) (y / size) * drawn.width + (int) (x / size)]);
			}
		}
	}

	private static List<GearNote> parts(String... namesAndValues) {
		GearNote[] notes = new GearNote[namesAndValues.length / 2];
		Arrays.setAll(notes, i -> new GearNote(null, null, namesAndValues[i * 2], namesAndValues[i * 2 + 1]));
		return List.of(notes);
	}

	private static GearRow power(String name, String value, String tone, String text) {
		return new GearRow(name, value, tone == null ? "TEXT" : tone, List.of(new GearNote(null, null, text, null)));
	}

	private static Wire.Gear hero() {
		return new Wire.Gear("2회차 · 3/4층 · 깊은 곳 D7", List.of(
				new GearPiece("WEAPON", "diamond_sword", "명장의 검", null, 3, 6, "피해 9 · 출혈 I", List.of(
						new GearNote("RED", "출혈 I", "적중 시 3초 동안 초당 피해 1 (최대 3중첩)", null),
						new GearNote("GREEN", "근접 태세", "받는 피해 −20%, 근접 피해 +15%, 근접 적중 시 피해의 3% 회복", null))),
				new GearPiece("ARMOR", "iron_chestplate", "철 갑옷", null, 3, 4, "받는 피해 −45%", List.of(
						new GearNote("TEXT", "네 부위가 한 벌이에요", "상점에서 한 단계씩 올려요", null),
						new GearNote("SOFT", "다음 단계", "다이아몬드 갑옷 −55%", null))),
				new GearPiece("RELIC", "stopped_clock", "멈춘 시계", "VIOLET", 0, 0, "유물 · 쿨다운 40초", List.of(
						new GearNote("VIOLET", "F를 누르면", "반경 8블록 몹이 3초 동안 멈춰요. 보스는 1초예요", null),
						new GearNote(null, null, "유물은 하나만 지닐 수 있어요", null))),
				new GearPiece("BOON", "hunter", "사냥꾼의 가호", "GREEN", 0, 0, "남은 방 2개", List.of())),
				List.of(
						new GearRow("체력", "18/26", null, parts("기본", "20", "단단한 피부 2개", "+4", "회차 가호", "+2")),
						new GearRow("주는 피해", "×1.61", "RED", parts("날카로운 칼날 3개", "+24%", "회차 가호", "×1.3")),
						new GearRow("한 방 피해", "14.5", null, parts("명장의 검", "9", "주는 피해", "×1.61")),
						new GearRow("받는 피해", "×0.33", "BLUE", parts("철 갑옷", "−45%", "근접 태세", "−20%", "철갑 2개", "−14%", "회차 가호", "−13%")),
						new GearRow("치명타 확률", "12%", null, parts("급소 노리기 2개", "12%", "치명타 피해", "×1.5")),
						new GearRow("공격 속도", "1.6", null, parts("검, 1초에 휘두르는 횟수", "1.6")),
						new GearRow("이동 속도", "+14%", null, parts("가벼운 발 2개", "+14%", "올릴 수 있는 최대", "+30%")),
						new GearRow("은화", "186", null, parts("사냥꾼의 가호", "몹 은화 ×1.5"))),
				List.of(
						power("날카로운 칼날", "3/5", null, "모든 무기 피해 +24%"),
						power("급소 노리기", "2/5", null, "치명타 확률 12%. 치명타는 피해 ×1.5"),
						power("단단한 피부", "2/5", null, "최대 체력 +4"),
						power("철갑", "2/4", null, "받는 피해 −14%"),
						power("가벼운 발", "2/4", null, "이동 속도 +14%"),
						power("흡혈", "1/5", null, "준 피해의 3%만큼 체력 회복"),
						power("처형자", "1/2", "BLUE", "체력 25% 이하인 적에게 피해 +30%. 보스에게는 절반"),
						power("검기", "1/1", "BLUE", "공격 게이지가 다 찬 채로 휘두르면 검기가 7블록 날아가요")),
				14,
				List.of(new GearRow("확정된 보상", null, null, null), new GearRow("일반 인장", "6", null, null),
						new GearRow("상위 인장", "1", null, null), new GearRow("귀환의 깃털", "2", null, null),
						new GearRow("2회차를 깨면", null, null, null), new GearRow("일반 인장", "+6", null, null),
						new GearRow("상위 인장", "+3", null, null), new GearRow("귀환의 깃털", "+2", null, null)),
				List.of(new GearNote(null, null, "보상은 던전에서 나갈 때 받아요", null)),
				"끝낸 1회차 보상은 지켜요. 이번 회차는 일반 인장 2개만 받아요.", false);
	}

	/** The same with 비도 and its power-ups. */
	private static Wire.Gear dagger() {
		Wire.Gear hero = hero();
		List<GearPiece> pieces = new ArrayList<>(hero.pieces());
		pieces.set(0, new GearPiece("WEAPON", "mcutil:item/dagger", "명장의 비도", null, 3, 6, "피해 9.5 · 출혈 I", List.of(
				new GearNote("RED", "출혈 I", "적중 시 3초 동안 초당 피해 1 (최대 3중첩)", null),
				new GearNote("SOFT", "던지기", "우클릭을 누르고 있으면 0.3초마다 한 자루씩 던져요", null),
				new GearNote("SOFT", "부르기", "좌클릭하면 모두 돌아오며 한 번 더 베요", null))));
		List<GearRow> powers = List.of(
				power("멀티 샷", "1/2", "BLUE", "던질 때 25% 확률로 두 자루가 날아가요. 더 나온 비도도 꽂혔다가, 부를 때 한 번 더 베요"),
				power("깊이 박기", "2/4", null, "한 몹에 꽂힌 비도 한 자루마다, 부를 때 그 몹이 받는 피해가 6% 늘어요"),
				power("칼바람", "1/1", "BLUE", "네 자루 이상 부르면 2초 동안 비도가 둘레를 돌며 가까운 몹을 0.5초마다 베요"));
		return new Wire.Gear(hero.place(), pieces, hero.stats(), powers, 4, hero.bag(), hero.bagNotes(), hero.quit(), hero.practice());
	}

	private static Wire.Gear novice() {
		return new Wire.Gear("1회차 · 1/3층 · 얕은 곳 D1", List.of(
				new GearPiece("WEAPON", "stone_sword", "낡은 검", null, 1, 6, "피해 5.5", List.of(
						new GearNote("GREEN", "근접 태세", "받는 피해 −20%, 근접 피해 +15%", null),
						new GearNote("SOFT", "특성", "3단계 무기부터 붙어요", null))),
				new GearPiece("ARMOR", "leather_chestplate", "가죽 갑옷", null, 1, 4, "받는 피해 −25%", List.of()),
				new GearPiece("RELIC", null, "유물 없음", "DIM", 0, 0, "하나만 지닐 수 있어요", List.of()),
				new GearPiece("BOON", null, "가호 없음", "DIM", 0, 0, "방 3개 동안 이어져요", List.of())),
				List.of(
						new GearRow("체력", "20/20", null, parts("기본", "20")),
						new GearRow("주는 피해", "×1", "RED", parts("아직 오른 것이 없어요", "")),
						new GearRow("한 방 피해", "5.5", null, parts("낡은 검", "5.5")),
						new GearRow("받는 피해", "×0.6", "BLUE", parts("가죽 갑옷", "−25%", "근접 태세", "−20%")),
						new GearRow("치명타 확률", "0%", null, parts("아직 오른 것이 없어요", "")),
						new GearRow("공격 속도", "1.6", null, parts("검, 1초에 휘두르는 횟수", "1.6")),
						new GearRow("이동 속도", "+0%", null, parts("아직 오른 것이 없어요", "")),
						new GearRow("은화", "0", null, parts("몹과 상자에서 얻어요", ""))),
				List.of(), 0, List.of(), List.of(), "아직 확정된 보상이 없어요. 지금 나가면 빈손이에요.", false);
	}

	/** The longest names and lines the plugin has, and more rows than there is room for. */
	private static Wire.Gear longest() {
		return new Wire.Gear("12회차 · 4/4층 · 깊은 곳 D48", List.of(
				new GearPiece("WEAPON", "echo_shard", "태초의 공명포", null, 6, 6, "피해 26.5 · 연쇄 번개·출혈 III", List.of(
						new GearNote("RED", "연쇄 번개 III", "적중 시 30% 확률로 5칸 안 적 최대 4명에게 번개 피해 9", null),
						new GearNote("RED", "출혈 III", "적중 시 3초 동안 초당 피해 2.25 (최대 6중첩)", null),
						new GearNote("VIOLET", "잔향", "0.6초 뒤 같은 자리에 50% 음파가 한 번 더", null),
						new GearNote(null, null, "음파 피해 26.5 · 충전 1초 · 사거리 9", null))),
				new GearPiece("ARMOR", "diamond_chestplate", "다이아몬드 갑옷", null, 4, 4, "받는 피해 −55%", List.of()),
				new GearPiece("RELIC", "lightning_rod", "벼락 피뢰침", "VIOLET", 0, 0, "유물 · 쿨다운 35초", List.of()),
				new GearPiece("BOON", "curse", "들끓는 무리의 저주", "RED", 0, 0, "이 층 보스를 잡으면 풀려요", List.of())),
				List.of(
						new GearRow("체력", "112/112", null, List.of()),
						new GearRow("주는 피해", "×12.61", "RED", List.of()),
						new GearRow("한 방 피해", "1114.5", null, List.of()),
						new GearRow("받는 피해", "×0.33", "BLUE", parts("다이아몬드 갑옷", "−55%", "수호 결속", "−10%", "철갑 4개", "−28%",
								"파워업으로 줄일 수 있는 최대", "−40%", "회차 가호", "−13%", "돌가죽 물약", "−30%")),
						new GearRow("치명타 확률", "30%", null, List.of()),
						new GearRow("충전 시간", "0.8초", null, List.of()),
						new GearRow("이동 속도", "+30%", null, List.of()),
						new GearRow("은화", "12186", null, List.of()),
						new GearRow("음파 사거리", "21블록", null, List.of()),
						new GearRow("과충전 최대", "+100%", null, List.of())),
				List.of(), 120, List.of(), List.of(), "끝낸 11회차 보상은 지켜요. 이번 회차는 일반 인장 3개만 받아요.", false);
	}
}
