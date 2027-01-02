package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.shop.Frame;
import io.github.mchdf.mcutil.client.shop.ShopWindow;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** The merchant's window as on the design's boards; the time is the one since the right click. Look at them with {@code --scale 1}. */
public final class ShopScenes {
	private static final Wire.Weapon SWORD = weapon("sword", 3, "명장의 검", 9, 1.6, trait("bleed", "출혈", 1, "적중 시 3초 동안 초당 피해 1 (최대 3중첩)"));
	private static final Wire.Weapon AXE = weapon("axe", 3, "명장의 도끼", 15, .9, trait("knockback", "넉백", 1, "밀치기 1단계만큼 밀어내요"));
	private static final Wire.Weapon DAGGER = weapon("dagger", 3, "명장의 비도", 9.5, .3, trait("bleed", "출혈", 1, "적중 시 3초 동안 초당 피해 1 (최대 3중첩)"));

	private ShopScenes() {
	}

	public static void add(Preview preview) {
		scene(preview, "shop-main", 1440, 810, shop -> shop, window -> {
		});
		scene(preview, "shop-poor", 1440, 810, shop -> with(shop, 186, 0, SWORD), window -> move(window, 5));
		scene(preview, "shop-sale", 1440, 810, shop -> shop, window -> {
			move(window, 2);
			window.toggleToken();
		});
		scene(preview, "shop-sold", 1440, 810, shop -> sold(with(shop, 140, 0, AXE)), window -> move(window, 1));
		scene(preview, "shop-reroll", 1440, 810, shop -> shop, window -> move(window, 7));
		scene(preview, "shop-heal", 1440, 810, shop -> shop, window -> move(window, 3));
		scene(preview, "shop-power", 1440, 810, shop -> shop, window -> move(window, 6));
		scene(preview, "shop-dagger", 1440, 810, shop -> ownPowers(with(shop, 520, 1, DAGGER)), window -> move(window, 6));
		scene(preview, "shop-1080", 1920, 1080, shop -> shop, window -> move(window, 2));
		scene(preview, "shop-720", 1280, 720, shop -> shop, window -> move(window, 2));
		scene(preview, "shop-small", 854, 480, shop -> shop, window -> move(window, 2));
		scene(preview, "shop-wide", 2560, 1080, shop -> shop, window -> {
		});
		scene(preview, "shop-high", 1280, 1024, shop -> shop, window -> {
		});
		preview.scene("shop-bought", 1440, 810, (on, t) -> {
			Wire.Shop shop = shop();
			ShopWindow window = open(shop, 1440, 810);
			run(window, 0, 2.5);
			window.buy();
			window.result(new Wire.ShopResult(true, 0, null));
			window.update(sold(shop));
			run(window, 2.5, 2.5 + t);
			window.draw(new PixelStage(on));
		});
		preview.scene("shop-renewed", 1440, 810, (on, t) -> {
			Wire.Shop shop = shop();
			ShopWindow window = open(shop, 1440, 810);
			run(window, 0, 2.5);
			move(window, 7);
			run(window, 2.5, 3);
			window.result(new Wire.ShopResult(true, -1, null));
			window.update(new Wire.Shop(true, 1, 1, 50, 75, 495, 1, shop.goods(), shop.worn(), shop.wornArmor()));
			run(window, 3, 3 + t);
			window.draw(new PixelStage(on));
		});
	}

	private static void scene(Preview preview, String name, int width, int height, UnaryOperator<Wire.Shop> change, Consumer<ShopWindow> player) {
		preview.scene(name, width, height, (on, t) -> {
			ShopWindow window = open(change.apply(shop()), width, height);
			if (t > 2) {
				run(window, 0, 2);
				player.accept(window);
				run(window, 2, t);
			} else {
				run(window, 0, t);
			}
			window.draw(new PixelStage(on));
		});
	}

	private static ShopWindow open(Wire.Shop shop, int width, int height) {
		return new ShopWindow(shop, Frame.fit(width, height), false, "E", message -> {
		});
	}

	private static void run(ShopWindow window, double from, double to) {
		for (double t = from; t < to; t += 1 / 60.) {
			window.step(t, false);
		}
		window.step(to, false);
	}

	private static void move(ShopWindow window, int steps) {
		for (int i = 0; i < steps; i++) {
			window.move(1);
		}
	}

	// ---- the design's goods -------------------------------------------------------------------------------

	static Wire.Shop shop() {
		return new Wire.Shop(true, 1, 0, 25, 50, 520, 1, List.of(
				new Wire.Good(0, "WEAPON", "전승의 검", 1, false, 345, 345, 35, 310, 205, null,
						weapon("sword", 4, "전승의 검", 11, 1.6, trait("fire", "화염", 2, "5초 동안 불붙음. 불타는 적에게 피해 +15%")), null, null),
				new Wire.Good(1, "WEAPON", "명장의 도끼", 1, false, 210, 210, 35, 175, 110, null,
						weapon("axe", 3, "명장의 도끼", 15, .9, trait("knockback", "넉백", 1, "맞은 적을 밀어내요")), null, null),
				new Wire.Good(2, "WEAPON", "전승의 비도", 1, true, 345, 240, 35, 205, 135, null,
						weapon("dagger", 4, "전승의 비도", 13, .3, trait("pierce", "관통", 2, "적 2명을 더 뚫어요"), trait("frost", "냉기", 2, "3초 동안 크게 느려져요")), null, null),
				new Wire.Good(3, "HEAL", "회복 물약", 3, false, 15, 15, 0, 15, -1, null, null, null,
						new Wire.Supply("heal", 0, "흔함", "마시면 최대 체력의 30%를 바로 회복해요", 3, 5, null, null, null)),
				new Wire.Good(4, "CONSUMABLE", "폭탄", 2, false, 35, 35, 0, 35, -1, null, null, null,
						new Wire.Supply("bomb", 0, "흔함", "던지면 2초 뒤 터져요. 둘레 3블록 적에게 무기 공격력의 3배 피해", 2, 5, null, null, null)),
				new Wire.Good(6, "ARMOR", "다이아몬드 갑옷", 1, false, 395, 395, 0, 395, 275, null, null, new Wire.Armor(3, "다이아몬드 갑옷", .55), null),
				new Wire.Good(5, "POWER", "처형자", 1, false, 280, 280, 0, 280, 195, null, null, null,
						new Wire.Supply("blaze_powder", 1, "귀함", "체력 25% 이하인 적에게 피해가 늘어요. 보스에게는 절반이에요", 1, 2, "추가 피해", "+30%", "+60%"))),
				SWORD, new Wire.Armor(2, "철 갑옷", .45));
	}

	private static Wire.Shop with(Wire.Shop shop, int silver, int tokens, Wire.Weapon worn) {
		return new Wire.Shop(true, shop.id(), shop.rerolls(), shop.rerollPrice(), shop.rerollNext(), silver, tokens, shop.goods(), worn, shop.wornArmor());
	}

	/** The axe and the power-up are gone. */
	private static Wire.Shop sold(Wire.Shop shop) {
		List<Wire.Good> goods = new ArrayList<>(shop.goods());
		for (int place : new int[] {1, 6}) {
			Wire.Good good = goods.get(place);
			goods.set(place, new Wire.Good(good.entry(), good.kind(), good.name(), 0, false, 0, 0, 0, 0, -1, null, good.weapon(), null, good.supply()));
		}
		return new Wire.Shop(true, shop.id(), shop.rerolls(), shop.rerollPrice(), shop.rerollNext(), shop.silver(), shop.tokens(), goods, shop.worn(), shop.wornArmor());
	}

	/** One of the power-ups of 비도 lies on the counter, and two more where the potions are. */
	private static Wire.Shop ownPowers(Wire.Shop shop) {
		List<Wire.Good> goods = new ArrayList<>(shop.goods());
		goods.set(6, power(5, "깊이 박기", "deep_stab", 0, "보통", "한 몹에 꽂힌 비도 한 자루마다, 부를 때 그 몹이 받는 피해가 늘어요", "한 자루마다", "+3%", "+6%"));
		goods.set(3, power(3, "멀티 샷", "multi_shot", 1, "귀함", "던질 때 두 자루가 날아가기도 해요. 더 나온 비도도 꽂혔다가, 부를 때 한 번 더 베요", "확률", "+25%", "+50%"));
		goods.set(4, power(4, "칼바람", "whirl", 1, "귀함", "네 자루 이상 부르면 2초 동안 비도가 둘레를 돌며 가까운 몹을 0.5초마다 베요", null, null, null));
		return new Wire.Shop(true, shop.id(), shop.rerolls(), shop.rerollPrice(), shop.rerollNext(), shop.silver(), shop.tokens(), goods, shop.worn(), shop.wornArmor());
	}

	private static Wire.Good power(int entry, String name, String icon, int rarity, String tag, String text, String value, String now, String next) {
		return new Wire.Good(entry, "POWER", name, 1, false, 280, 280, 0, 280, 195, null, null, null,
				new Wire.Supply("mcutil:icon/power/" + icon, rarity, tag, text, 1, 2, value, now, next));
	}

	private static Wire.Weapon weapon(String family, int tier, String name, double damage, double speed, Wire.Trait... traits) {
		return new Wire.Weapon(family, tier, name, damage, speed, List.of(traits));
	}

	private static Wire.Trait trait(String id, String name, int level, String text) {
		return new Wire.Trait(id, name, level, text);
	}
}
