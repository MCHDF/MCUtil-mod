package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * What the window says about one place on the counter: a thing for sale, or the die that brings new ones.
 *
 * @param left   how many there are, 0 once sold out, -1 for a place that stays empty
 * @param tier   of a weapon, 0 for everything else
 * @param tag    the word for how rare it is, or nothing
 * @param bill   the lines on the right, down to what is paid
 * @param saving what a discount token takes off, 0 where none can be used
 */
record Offer(int left, String kind, String name, int color, int tier, String tag, List<Text> texts, String versus, List<Row> rows,
		List<Bill> bill, int cost, int saving, boolean sale, String blocked, String verb) {
	/** A paragraph; {@code head} stands in front in its own colour. */
	record Text(String head, String text) {
	}

	/** A line of the comparison: what it is now and what it would be. */
	record Row(String name, String was, String now, int color) {
	}

	/** A line of the price; {@code before} is struck out. */
	record Bill(String name, String before, String amount, int color) {
	}

	static final int AQUA = 0xFF7FE3E0;
	private static final int[] TIERS = {0xFFC6CAD4, 0xFF8EA4FF, 0xFFFFE24F, 0xFFFFA51F, 0xFFFF6A63, 0xFFFF7FE8};
	private static final int[] ARMOR = {Colors.SOFT, 0xFFC6CAD4, 0xFFF4F4F4, 0xFF8FF3E6};
	private static final int[] CONSUMABLE = {Colors.TEXT, AQUA, 0xFFFFA6FF};
	/** 보통, 귀함, 신비 and 거래. */
	private static final int[] POWER = {Colors.TEXT, Colors.BLUE, Colors.GOLD, Colors.RED};
	private static final String[] ROMAN = {"", "I", "II", "III"};

	static final Offer NOTHING = new Offer(-1, "", "", Colors.TEXT, 0, "", List.of(), "", List.of(), List.of(), 0, 0, false, null, "");

	/** The offer at a place of the counter, {@code token} if a discount token is to be used for it. */
	static Offer at(Wire.Shop shop, int place, boolean token) {
		if (place == Places.REROLL) {
			return reroll(shop);
		}
		if (place >= shop.goods().size() || shop.goods().get(place).left() < 0) {
			return NOTHING;
		}
		Wire.Good good = shop.goods().get(place);
		Offer offer = switch (good.kind()) {
			case "WEAPON" -> weapon(shop, good);
			case "ARMOR" -> armor(shop, good);
			default -> supply(good);
		};
		if (good.left() == 0) {
			boolean again = good.kind().equals("WEAPON") || good.kind().equals("CONSUMABLE");
			return offer.sold(again ? "다 팔렸어요. 다시 뽑으면 새 물건이 들어와요" : "다 팔렸어요. 이 층에서는 더 팔지 않아요");
		}
		boolean usable = shop.tokens() > 0 && good.tokenCost() >= 0;
		return offer.priced(good, usable ? good.cost() - good.tokenCost() : 0, usable && token);
	}

	static int tierColor(int tier) {
		return TIERS[Math.clamp(tier, 1, TIERS.length) - 1];
	}

	static int supplyColor(Wire.Good good) {
		int[] colors = good.kind().equals("POWER") ? POWER : CONSUMABLE;
		return colors[Math.clamp(good.supply().rarity(), 0, colors.length - 1)];
	}

	/** Whether the player has the room and the silver for it. */
	boolean affordable(int silver) {
		return blocked == null && silver >= cost;
	}

	/** Whether the same thing is still for sale, whatever has changed about its price. */
	boolean sameThing(Offer before) {
		return left > 0 && before.left > 0 && kind.equals(before.kind) && name.equals(before.name);
	}

	private Offer sold(String text) {
		return new Offer(0, kind, name, color, tier, tag, List.of(new Text("", text)), "", List.of(), List.of(), 0, 0, false, null, verb);
	}

	private Offer priced(Wire.Good good, int saving, boolean token) {
		List<Bill> bill = new ArrayList<>();
		bill.add(new Bill("가격", good.sale() ? "" + good.list() : "", "" + good.price(), good.sale() ? Colors.RED : Colors.TEXT));
		if (good.back() > 0) {
			bill.add(new Bill("지금 무기 반납", "", "−" + good.back(), Colors.GREEN));
		}
		return new Offer(good.left(), kind, name, color, tier, tag, texts, versus, rows, bill, token ? good.tokenCost() : good.cost(),
				saving, good.sale(), good.blocked(), verb);
	}

	private static Offer unpriced(Wire.Good good, String kind, int color, int tier, String tag, List<Text> texts, String versus, List<Row> rows) {
		return new Offer(good.left(), kind, good.name(), color, tier, tag, texts, versus, rows, List.of(), 0, 0, false, null, "사기");
	}

	private static Offer reroll(Wire.Shop shop) {
		int price = shop.rerollPrice();
		return new Offer(1, "새 물건", "다시 뽑기", AQUA, 0, "",
				List.of(new Text("", "무기 3개와 무작위 소모품을 새로 뽑아요"), new Text("", "회복 물약, 갑옷, 파워업은 그대로예요")), "값은 뽑을 때마다 올라요",
				List.of(new Row("이번 값", "", "" + price, Colors.TEXT), new Row("다음 값", "", "" + shop.rerollNext(), Colors.SOFT)),
				List.of(new Bill("가격", "", "" + price, Colors.TEXT)), price, 0, false, null, "뽑기");
	}

	// ---- weapons ------------------------------------------------------------------------------------------

	private static Offer weapon(Wire.Shop shop, Wire.Good good) {
		Wire.Weapon weapon = good.weapon();
		if (weapon == null) {
			return unpriced(good, "무기", Colors.TEXT, 0, "", List.of(), "", List.of());
		}
		Wire.Weapon worn = shop.worn();
		List<Text> texts = weapon.traits().stream().map(trait -> new Text(trait.name() + " " + ROMAN[trait.level()], trait.text())).toList();
		List<Row> rows = new ArrayList<>();
		rows.add(new Row("피해", damage(worn), damage(weapon), better(weapon.damage(), worn.damage())));
		if (!pace(worn).equals(pace(weapon))) {
			boolean same = melee(worn) && melee(weapon);
			rows.add(new Row("공격 속도", pace(worn), pace(weapon), same ? better(weapon.speed(), worn.speed()) : Colors.TEXT));
		}
		if (!worn.traits().isEmpty() || !weapon.traits().isEmpty()) {
			rows.add(new Row("특성", traits(worn), traits(weapon), Colors.TEXT));
		}
		if (melee(worn) != melee(weapon)) {
			rows.add(new Row("근접 태세", stance(worn), stance(weapon), melee(weapon) ? Colors.GREEN : Colors.RED));
		}
		return unpriced(good, "무기", tierColor(weapon.tier()), weapon.tier(), "",
				texts.isEmpty() ? List.of(new Text("", "특성이 없는 무기예요")) : texts, "지금 무기와 비교", rows);
	}

	private static boolean melee(Wire.Weapon weapon) {
		return !weapon.family().equals("dagger") && !weapon.family().equals("resonance");
	}

	private static String damage(Wire.Weapon weapon) {
		return (weapon.family().equals("dagger") ? "약 " : "") + number(weapon.damage());
	}

	private static String pace(Wire.Weapon weapon) {
		return switch (weapon.family()) {
			case "dagger" -> number(weapon.speed()) + "초마다";
			case "resonance" -> "충전 " + number(weapon.speed()) + "초";
			default -> number(weapon.speed());
		};
	}

	private static String traits(Wire.Weapon weapon) {
		return weapon.traits().isEmpty() ? "없음"
				: weapon.traits().stream().map(Wire.Trait::name).collect(Collectors.joining("·")) + " " + ROMAN[weapon.traits().getFirst().level()];
	}

	private static String stance(Wire.Weapon weapon) {
		return melee(weapon) ? "있음" : "없음";
	}

	private static int better(double now, double was) {
		return now > was ? Colors.GREEN : now < was ? Colors.RED : Colors.TEXT;
	}

	/** 13.5 as it is, 8.0 as 8. */
	private static String number(double value) {
		return value == Math.rint(value) ? "" + (long) value : "" + value;
	}

	// ---- armour, consumables and power-ups --------------------------------------------------------------

	private static Offer armor(Wire.Shop shop, Wire.Good good) {
		Wire.Armor armor = good.armor();
		Wire.Armor worn = shop.wornArmor();
		return unpriced(good, "갑옷", ARMOR[Math.clamp(armor.tier(), 0, ARMOR.length - 1)], 0, "", List.of(new Text("", "네 부위가 한 벌이에요. 사면 바로 입어요")),
				"지금 갑옷과 비교", List.of(new Row("갑옷", material(worn), material(armor), Colors.TEXT),
						new Row("받는 피해", taken(worn), taken(armor), Colors.GREEN)));
	}

	private static String material(Wire.Armor armor) {
		return armor.name().replace(" 갑옷", "");
	}

	private static String taken(Wire.Armor armor) {
		return "−" + Math.round(armor.reduction() * 100) + "%";
	}

	private static Offer supply(Wire.Good good) {
		Wire.Supply supply = good.supply();
		boolean power = good.kind().equals("POWER");
		List<Text> texts = new ArrayList<>();
		for (String line : supply.text().split("\n")) {
			texts.add(new Text("", line));
		}
		if (power) {
			texts.add(new Text("", "던전에서 나갈 때까지 이어져요"));
		}
		return unpriced(good, power ? "파워업" : "소모품", supplyColor(good), 0, supply.tag(), texts, "지금과 비교",
				power ? powerRows(supply) : consumableRows(good, supply));
	}

	private static List<Row> powerRows(Wire.Supply supply) {
		List<Row> rows = new ArrayList<>();
		rows.add(new Row("가진 개수", supply.have() + "/" + supply.max(), Math.min(supply.max(), supply.have() + 1) + "/" + supply.max(), Colors.TEXT));
		if (supply.value() != null) {
			rows.add(new Row(supply.value(), supply.now() == null ? "" : supply.now(), supply.next(), Colors.GREEN));
		}
		return rows;
	}

	private static List<Row> consumableRows(Wire.Good good, Wire.Supply supply) {
		boolean full = good.blocked() != null;
		return List.of(new Row("가진 개수", full ? "" : "" + supply.have(), "" + (full ? supply.have() : supply.have() + 1), full ? Colors.RED : Colors.GREEN),
				new Row("들 수 있는 개수", "", "" + supply.max(), Colors.SOFT), new Row("남은 재고", "", "" + good.left(), Colors.SOFT));
	}

	/** The picture that lies on the counter, or null for a place without one. */
	static @Nullable Thing thing(Wire.Shop shop, int place) {
		if (place == Places.REROLL) {
			return Thing.die();
		}
		Wire.Good good = place < shop.goods().size() ? shop.goods().get(place) : null;
		if (good == null || good.left() <= 0) {
			return null;
		}
		return switch (good.kind()) {
			case "WEAPON" -> Thing.weapon(good.weapon().family(), good.weapon().tier());
			case "ARMOR" -> Thing.armor(good.armor().tier());
			case "POWER" -> Thing.power(good.supply().icon(), supplyColor(good));
			default -> Thing.consumable(good.supply().icon());
		};
	}
}
