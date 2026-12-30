package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * The dungeon merchant's window: what the plugin sells, what the player has picked, and everything that moves. It
 * knows nothing of the game: {@link ShopScreen} brings it onto the screen and hands it the player's input.
 */
public final class ShopWindow {
	/** What a click or a key led to, for the screen to go with. */
	public enum Answer {
		NOTHING, PICKED, REFUSED, CLOSE
	}

	private static final int[] RENEWED = {0, 1, 2, 4};
	private static final String[] THANKS = {"좋은 걸 골랐네요!", "잘 쓰세요.", "고마워요!"};
	/** The merchant is painted again only so often: he breathes slowly. */
	private static final double MERCHANT_STEP = 1 / 30.;
	private static final double COUNTING = .6;
	/** How long a purchase may stay unanswered before the next one can be tried. */
	private static final double PATIENCE = 2;
	private static final double LONG_AGO = -9;

	private final Consumer<Wire.Message> server;
	private final String closeKey;
	private final Air air = new Air();
	private Wire.Shop shop;
	private final Offer[] offers = new Offer[Places.COUNT];
	private int picked;
	private boolean token;
	private String said = "어서 와요. 천천히 골라요.";

	private Frame frame;
	private Room room;
	private Merchant merchant;
	private Counter counter;
	private Fittings fittings;
	private Panel panel;
	private final PriceTag[] tags = new PriceTag[Places.COUNT];

	private boolean calm;
	private double now = Double.NaN;
	private double time;
	/** How long ago the window opened, or {@link Opening#DONE}. */
	private double opened;
	private double painted = LONG_AGO;
	private double nodded = LONG_AGO;
	private double refused = LONG_AGO;
	private double asked = LONG_AGO;
	private double lookX = Merchant.EYES_X;
	private double lookY = Merchant.EYES_Y;
	private double mouseX = Double.NaN;
	private double mouseY = Double.NaN;
	private boolean onButton;
	private int shownSilver;
	private int countFrom;
	private double countSince = LONG_AGO;

	public ShopWindow(Wire.Shop shop, Frame frame, boolean calm, String closeKey, Consumer<Wire.Message> server) {
		this.shop = shop;
		this.calm = calm;
		this.closeKey = closeKey;
		this.server = server;
		opened = calm ? Opening.DONE : 0;
		shownSilver = shop.silver();
		resize(frame);
		while (picked < Places.REROLL && offers[picked].left() <= 0) {
			picked++;
		}
		repaint();
	}

	/**
	 * Runs a window without goods that nobody sees. The first one is slow, for its pictures are yet to be read and its
	 * code is new to the machine; this way that is over before the player meets the merchant. Any thread may do it.
	 */
	static void rehearse(Frame frame) {
		ShopWindow window = new ShopWindow(new Wire.Shop(true, 0, 0, 0, 0, 0, 0, List.of(), null, null), frame, false, "", message -> {
		});
		for (int i = 0; i < 120; i++) {
			window.step(i / 60., false);
		}
	}

	int id() {
		return shop.id();
	}

	/** Lays everything out anew for another size of the screen. Whether that was necessary. */
	boolean resize(Frame frame) {
		if (frame.equals(this.frame)) {
			return false;
		}
		this.frame = frame;
		// No finer than four pixels to one of the window's, or painting would take too long on very large screens.
		double detail = frame.scale() / Math.ceil(frame.scale() / 4);
		room = new Room(frame);
		merchant = new Merchant(detail);
		Counter before = counter;
		counter = new Counter(detail);
		if (before != null) {
			counter.continueFrom(before);
		}
		fittings = new Fittings(frame);
		panel = new Panel(frame);
		for (int i = 0; i < tags.length; i++) {
			tags[i] = new PriceTag(frame, i);
		}
		painted = LONG_AGO;
		renew(null);
		fittings.say(said);
		repaint();
		return true;
	}

	// ---- what the server says -----------------------------------------------------------------------------

	/** Takes in the shop as it is now. */
	public void update(Wire.Shop shop) {
		Wire.Shop before = this.shop;
		this.shop = shop;
		if (shop.silver() != before.silver()) {
			countFrom = shownSilver;
			countSince = time;
			shownSilver = calm ? shop.silver() : shownSilver;
		}
		token &= shop.tokens() > 0;
		renew(before);
		repaint();
	}

	/** The merchant reacts to a purchase or a reroll. The goods are still as they were before it. */
	public void result(Wire.ShopResult result) {
		asked = LONG_AGO;
		if (!result.ok()) {
			refuse(result.text());
			return;
		}
		if (result.entry() < 0) {
			renewed();
			say("자, 새 물건이에요.");
			return;
		}
		for (int i = 0; i < shop.goods().size(); i++) {
			if (shop.goods().get(i).entry() == result.entry()) {
				bought(i, Offer.at(shop, i, token && i == picked).cost());
			}
		}
		token = false;
	}

	private void bought(int place, int cost) {
		int coins = Math.clamp(Math.round(cost / 45f), 2, 9);
		for (int k = 0; k < coins; k++) {
			air.coin(time + k * .055, .55, 446 + k * 7 % 9 - 4, 46 + k * 5 % 7 - 3, Merchant.HANDS_X + k * 11 % 13 - 6, Merchant.HANDS_Y + k * 3 % 5, 22 + k * 13 % 17);
		}
		for (int k = 0; k < 10; k++) {
			double a = k * .628 + .3;
			air.spark(time, .35 + k % 3 * .1, Places.x(place), Places.BASE - 22, Math.cos(a) * (42 + k % 4 * 9), Math.sin(a) * 34, k % 2 == 1 ? 0xFFFFF3C9 : Colors.GOLD);
		}
		counter.handOver(place, time);
		nodded = time + .3;
		say(THANKS[cost / 5 % THANKS.length]);
	}

	private void renewed() {
		for (int k = 0; k < RENEWED.length; k++) {
			int x = Places.x(RENEWED[k]);
			for (int j = 0; j < 9; j++) {
				double a = j * .7 + k;
				air.puff(time + k * .05 + j % 3 * .03, .55 + j % 4 * .08, x + Math.cos(a) * 7, Places.BASE - 14 + Math.sin(a * 1.7) * 9,
						Math.cos(a) * 17, -13 - j % 3 * 6, 4 + j % 3);
			}
		}
		counter.renew(RENEWED, time);
	}

	private void refuse(String text) {
		refused = time;
		say(text);
	}

	private void say(String text) {
		if (!text.equals(said)) {
			said = text;
			fittings.say(text);
		}
	}

	/** Puts the goods on the counter, a new drawing only for what is another thing than {@code before}. */
	private void renew(Wire.@Nullable Shop before) {
		for (int i = 0; i < Places.COUNT; i++) {
			Offer offer = Offer.at(shop, i, token && i == picked);
			Thing thing = counter.thing(i);
			counter.put(i, offer, thing != null && before != null && offer.sameThing(offers[i]) ? thing : Offer.thing(shop, i));
			offers[i] = offer;
		}
	}

	private void repaint() {
		for (int i = 0; i < tags.length; i++) {
			Offer offer = offers[i];
			boolean several = i < shop.goods().size() && shop.goods().get(i).supply() != null && !shop.goods().get(i).kind().equals("POWER");
			tags[i].paint(offer, i == picked, offer.left() > 0 && !offer.affordable(shop.silver()), several ? Math.max(0, offer.left()) : 0);
		}
		panel.paint(offers[picked], shop.silver(), token, onButton);
		fittings.paintPurse(shownSilver, shop.tokens(), closeKey);
	}

	// ---- what the player does -----------------------------------------------------------------------------

	/** The mouse has moved to this place of the screen. */
	public void hover(double screenX, double screenY) {
		mouseX = frame.fromX(screenX);
		mouseY = frame.fromY(screenY);
		if (onButton != Panel.onButton(mouseX, mouseY)) {
			onButton = !onButton;
			panel.paint(offers[picked], shop.silver(), token, onButton);
		}
	}

	/** Whether a click where the mouse is would do something. */
	boolean clickable() {
		return opened == Opening.DONE && (onButton || fittings.onClose(mouseX, mouseY) || placeAt(mouseX, mouseY) >= 0
				|| offers[picked].saving() > 0 && Panel.onToken(mouseX, mouseY));
	}

	public Answer click(double screenX, double screenY) {
		hover(screenX, screenY);
		if (fittings.onClose(mouseX, mouseY)) {
			return Answer.CLOSE;
		}
		if (skip()) {
			return Answer.NOTHING;
		}
		if (onButton) {
			return buy();
		}
		if (Panel.onToken(mouseX, mouseY)) {
			return toggleToken();
		}
		int place = placeAt(mouseX, mouseY);
		return place < 0 ? Answer.NOTHING : pick(place);
	}

	private int placeAt(double x, double y) {
		for (int i = 0; i < Places.COUNT; i++) {
			if (offers[i].left() >= 0 && Math.abs(x - Places.x(i)) <= 22 && y >= 102 && y < 182) {
				return i;
			}
		}
		return -1;
	}

	/** How long ago the window opened, or {@link Opening#DONE} once all of it is there. */
	double opened() {
		return opened;
	}

	/** Whether something for sale lies at this place. */
	boolean stocked(int place) {
		return offers[place].left() > 0;
	}

	boolean sale() {
		return Arrays.stream(offers).anyMatch(Offer::sale);
	}

	/** Ends the opening at once. Whether there was one to end. */
	boolean skip() {
		if (opened == Opening.DONE) {
			return false;
		}
		if (opened > Opening.DARK) {
			opened = Opening.DONE;
		}
		return true;
	}

	/** Picks the next thing to the right ({@code 1}) or left ({@code -1}). */
	public Answer move(int direction) {
		mouseX = mouseY = Double.NaN;
		int place = picked;
		do {
			place = Math.floorMod(place + direction, Places.COUNT);
		} while (offers[place].left() < 0);
		return pick(place);
	}

	private Answer pick(int place) {
		if (place == picked) {
			return Answer.NOTHING;
		}
		picked = place;
		token = false;
		renew(shop);
		Offer offer = offers[place];
		say(offer.left() == 0 ? "그건 다 팔렸어요." : offer.sale() ? "그건 오늘만 싸요." : place == Places.REROLL ? "다른 물건도 있어요." : "잘 살펴봐요.");
		repaint();
		return Answer.PICKED;
	}

	/** Uses a discount token for the picked thing, or not after all. */
	public Answer toggleToken() {
		if (offers[picked].saving() <= 0) {
			return Answer.NOTHING;
		}
		token = !token;
		renew(shop);
		repaint();
		return Answer.PICKED;
	}

	/** Buys what is picked. The plugin has the last word, but what it would refuse for sure is not even asked. */
	public Answer buy() {
		Offer offer = offers[picked];
		if (offer.left() <= 0 || time - asked < PATIENCE) {
			return Answer.NOTHING;
		}
		if (!offer.affordable(shop.silver())) {
			refuse(offer.blocked() == null ? "은화가 " + (offer.cost() - shop.silver()) + " 모자라요."
					: offer.blocked().equals("THROWN") ? "삼지창이 돌아온 뒤에 살 수 있어요." : "더 들 자리가 없어 보여요.");
			return Answer.REFUSED;
		}
		asked = time;
		server.accept(picked == Places.REROLL ? new Wire.Reroll(shop.id(), shop.rerolls())
				: new Wire.Buy(shop.id(), shop.rerolls(), shop.goods().get(picked).entry(), token));
		return Answer.NOTHING;
	}

	// ---- time ---------------------------------------------------------------------------------------------

	/** Moves everything on to this moment of a clock in seconds. */
	public void step(double now, boolean calm) {
		double delta = Double.isNaN(this.now) ? 0 : Math.clamp(now - this.now, 0, .1);
		this.now = now;
		this.calm = calm;
		time += delta;
		if (opened != Opening.DONE) {
			double before = opened;
			opened += delta;
			open(before, opened);
			if (opened > Opening.END || calm) {
				opened = Opening.DONE;
			}
		}
		counter.step(delta, picked, opened, calm);
		air.step(time);
		look(delta);
		count();
		if (time - painted >= MERCHANT_STEP) {
			painted = time;
			merchant.paint(lookX, lookY, gesture());
		}
	}

	/** What happens once, at its moment in the opening. */
	private void open(double from, double to) {
		for (int lamp = 0; lamp < 2; lamp++) {
			if (from < Opening.LAMPS[lamp] && to >= Opening.LAMPS[lamp]) {
				for (int j = 0; j < 9; j++) {
					double a = j * .7 + lamp;
					air.spark(time, .3 + j % 3 * .1, Backdrop.LAMP_X[lamp], 44, Math.cos(a) * 30, Math.sin(a) * 26 - 6, j % 2 == 1 ? 0xFFFFD88A : 0xFFFF9A3C);
				}
			}
		}
		double smoke = Opening.MERCHANT + .03;
		if (from < smoke && to >= smoke) {
			for (int j = 0; j < 16; j++) {
				air.puff(time, .5 + j % 4 * .09, 207 + j * 4.4, 127 + j % 3, (j - 7.5) * 3.4, -12 - j * 7 % 13, 5 + j % 4);
			}
		}
		for (int i = 0; i < Places.COUNT; i++) {
			if (from < Opening.landing(i) && to >= Opening.landing(i) && offers[i].left() > 0) {
				land(i);
			}
		}
		double stamp = Opening.STAMP + .06;
		if (from < stamp && to >= stamp) {
			for (int i = 0; i < Places.COUNT; i++) {
				for (int j = 0; j < 6 && offers[i].sale(); j++) {
					double a = j * 1.05 + .2;
					air.spark(time, .26, Places.x(i) - 12, 156, Math.cos(a) * 26, Math.sin(a) * 18, Colors.GOLD);
				}
			}
		}
	}

	private void land(int place) {
		int x = Places.x(place);
		for (int j = 0; j < 6; j++) {
			air.puff(time, .28 + j % 3 * .06, x + (j - 2.5) * 3, Places.BASE, (j - 2.5) * 11, -5 - j % 2 * 4, 3);
		}
		Thing thing = counter.thing(place);
		if (offers[place].tier() > 2 || thing != null && thing.kind() == Thing.Kind.CARD) {
			for (int j = 0; j < 8; j++) {
				double a = j * .785 + .3;
				air.spark(time, .34 + j % 2 * .12, x, Places.BASE - 14, Math.cos(a) * 36, Math.sin(a) * 32, offers[place].color());
			}
		}
	}

	/** While he sets the goods out he watches the one in the air, then the mouse or else what is picked. */
	private void look(double delta) {
		double aimX = Double.isNaN(mouseX) ? Places.x(picked) : mouseX;
		double aimY = Double.isNaN(mouseY) ? Places.BASE - 10 : mouseY;
		if (opened < Opening.landing(Places.REROLL) + .1) {
			int flying = (int) Math.floor((opened - Opening.GOODS) / Opening.GAP);
			aimX = flying < 0 ? Merchant.EYES_X : Places.x(Math.min(Places.REROLL, flying));
			aimY = flying < 0 ? Merchant.EYES_Y : Places.BASE - 20;
		}
		double soft = Math.min(1, delta * 16);
		lookX += (aimX - lookX) * soft;
		lookY += (aimY - lookY) * soft;
	}

	private Merchant.Gesture gesture() {
		double nod = (time - nodded) / .7;
		double no = (time - refused) / .9;
		double toss = 0;
		for (int i = 0; i < Places.COUNT && opened != Opening.DONE; i++) {
			double u = (opened - Opening.GOODS - i * Opening.GAP + .05) / .16;
			toss = u > 0 && u < 1 ? Math.max(toss, Math.sin(u * Math.PI)) : toss;
		}
		return new Merchant.Gesture(Opening.rise(Opening.part(opened, Opening.MERCHANT, .3), .75), calm ? 0 : Math.sin(time) * .12,
				nod > 0 && nod < 1 && !calm ? Math.sin(nod * Math.PI) * .38 : 0, toss,
				no > 0 && no < 1 && !calm ? Math.sin(no * .9 * 19) * .2 * (1 - no) : 0);
	}

	/** The number runs to the new sum instead of jumping there. */
	private void count() {
		double u = Math.clamp((time - countSince) / COUNTING, 0, 1);
		int silver = shownSilver == shop.silver() ? shownSilver : (int) Math.round(countFrom + (shop.silver() - countFrom) * u);
		if (silver != shownSilver) {
			shownSilver = silver;
			fittings.paintPurse(shownSilver, shop.tokens(), closeKey);
		}
	}

	public void draw(Stage stage) {
		room.drawBehind(stage, opened);
		merchant.draw(stage, frame);
		room.drawBefore(stage, time, opened, calm);
		counter.draw(stage, frame, time, opened, shop.silver(), calm);
		fittings.drawSign(stage, opened);
		fittings.drawPurse(stage, opened);
		fittings.drawBubble(stage, opened);
		for (PriceTag tag : tags) {
			tag.draw(stage, opened);
		}
		panel.draw(stage, opened);
		air.draw(stage, frame, time, opened);
	}
}
