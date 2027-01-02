package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Placed;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/**
 * 비도: the six daggers of a player. Those that are ready hang in the air around them, the next one in their hand; the
 * others fly, stick somewhere, and come back when they are called. There is one effect for each player who holds the
 * weapon, or of whose daggers one is still out; it goes with the player, and with the dungeon.
 */
final class Daggers implements Placed {
	private static final String PICTURE = "mcutil:textures/item/dagger.png";
	private static final int COUNT = 6;
	/** More of 멀티 샷 than this are never out at a time, so that a lost message leaves nothing behind for good. */
	private static final int MOST_EXTRAS = 12;
	/** Seconds until the first dagger of a recall comes loose, and from each to the next. */
	private static final double FIRST = .05;
	private static final double NEXT = .035;
	/** How long a dagger is while it waits, and while it is out. */
	private static final double SMALL = .38;
	private static final double LONG = .80;
	private static final double LIT = .8;
	/** Nearer to the player's own eyes than this a dagger crumbles and its trail ends. */
	private static final double NEAR = 1.5;
	private static final double GONE = .9;

	// 칼바람: how far from the player's middle they circle, how high, and how far it cuts.
	private static final double ROUND = 2.05;
	private static final double HIGH = 1.04;
	private static final double CUTS = 2.5;
	private static final double TURN = 9.5;
	private static final int TAIL = 16;

	private static final int BACK = 0x8C150B0F;
	private static final int BAR = 26;
	/** How long a word is seen. */
	private static final double LIFE = .78;

	private static final Canvas ROW = new Canvas("daggers/row", BAR, 10);
	private static @Nullable Row painted;

	private final List<Blade> six = new ArrayList<>();
	private final List<Blade> extras = new ArrayList<>();
	private final List<Consumer<Scene>> said = new ArrayList<>();
	private final List<Pop> pops = new ArrayList<>();
	private Weapon weapon;
	/** Whether the weapon is in the main hand; what hangs in the air is there only then. */
	private boolean held;
	/** Whether the player is known to have 깊이 박기. */
	private boolean deep;
	/** What is left of 칼바람 in seconds, of how many, and how far it has turned. */
	private double whirl;
	private double whirling;
	private double turn;
	/** 1 when a dagger leaves the hand, and when one comes home; both are over at once. */
	private double toss;
	private double clack;

	private Daggers(Weapon weapon) {
		this.weapon = weapon;
		for (int i = 0; i < COUNT; i++) {
			six.add(new Blade(i));
		}
	}

	/** The daggers of this player. */
	static Daggers of(int who, Weapon weapon) {
		Daggers daggers = Effects.find(Daggers.class, who);
		return daggers == null ? Effects.start(new Daggers(weapon), who) : daggers;
	}

	/** The weapon if somebody has it in their hand, or null. */
	static @Nullable Weapon held(Player who) {
		Weapon weapon = who.isSpectator() ? null : Weapon.of(who.getMainHandItem());
		return weapon != null && weapon.family() == Family.DAGGER ? weapon : null;
	}

	/** How many can be thrown. */
	int ready() {
		return (int) six.stream().filter(Blade::home).count();
	}

	/** Whether one is away from its place. */
	private boolean out() {
		return ready() < COUNT || !extras.isEmpty();
	}

	/** Whether one can be called back: it is out, and not on its way back already. */
	boolean callable() {
		return all().anyMatch(blade -> !blade.home() && !blade.coming());
	}

	/** Whether one has left the hand a moment ago, and the next is not there yet. */
	boolean tossed() {
		return toss > .55;
	}

	// ---- what the plugin says ----

	/** Takes in a message about a player's daggers. Returns false for what any weapon does to a mob. */
	static boolean hear(Wire.WeaponFx fx, Weapon weapon) {
		switch (fx.act()) {
			case "throw", "hit", "stick", "recall", "cut", "whirl", "whirl_cut", "home" -> {
				Daggers daggers = of(fx.who(), weapon);
				daggers.said.add(scene -> daggers.take(scene, fx));
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	private void take(Scene scene, Wire.WeaponFx fx) {
		List<Double> n = fx.n();
		switch (fx.act()) {
			case "throw" -> leave(scene, out(n.get(0).intValue()), Weapons.place(fx, 1), Weapons.place(fx, 4), n.get(7) >= 1);
			case "hit" -> hit(scene, out(n.get(7).intValue()), fx.mobs().getFirst(), Weapons.place(fx, 3), Weapons.place(fx, 0), n.get(6) >= 1);
			case "stick" -> stick(scene, out(n.get(0).intValue()), Weapons.place(fx, 1), Weapons.place(fx, 4), n.get(7));
			case "recall" -> recall(n);
			case "cut" -> cut(scene, fx.mobs().getFirst(), Weapons.place(fx, 0), n.get(3).intValue(), (int) Math.round(n.get(4)));
			case "whirl" -> {
				whirl = n.getFirst();
				whirling = whirl;
				scene.wave(scene.me().floor(), CUTS, weapon.tone(1.6)).life(.45).bend(.04);
			}
			case "whirl_cut" -> {
				scene.wave(scene.me().floor(), CUTS, weapon.tone(.9)).life(.4).thick(.06);
				for (int mob : fx.mobs()) {
					strike(scene, mob, (strike, body) -> Dagger.whirl(strike, weapon, body));
				}
			}
			default -> {
				six.forEach(Blade::rest);
				extras.clear();
				whirl = 0;
			}
		}
	}

	/** The dagger with this number. An extra one is there only while it is out. */
	private Blade out(int id) {
		if (id < COUNT) {
			return six.get(id);
		}
		for (Blade extra : extras) {
			if (extra.id == id) {
				return extra;
			}
		}
		if (extras.size() == MOST_EXTRAS) {
			extras.removeFirst();
		}
		Blade extra = new Blade(id);
		extras.add(extra);
		return extra;
	}

	private void leave(Scene scene, Blade blade, Vec3 from, Vec3 way, boolean extra) {
		Vec3 hand = from.add(Aim.muzzle(scene.me()).subtract(scene.me().eye()));
		blade.fly(hand, from, way);
		Dagger.leave(scene, weapon, hand, way, extra);
		if (extra) {
			pops.add(new Pop(PixelFont.SMALL, "×2", 0xFFFFFFFF, scene.t, null));
		} else {
			toss = 1;
		}
	}

	/** {@code on} if it goes through the mob and flies on. */
	private void hit(Scene scene, Blade blade, int mob, Vec3 at, Vec3 way, boolean on) {
		blade.reaching(at, () -> {
			strike(scene, mob, (strike, body) -> Dagger.hit(strike, weapon, body, way, at, on));
			if (!on) {
				blade.stick(scene, mob, at, way);
			}
		});
	}

	private void stick(Scene scene, Blade blade, Vec3 at, Vec3 way, double seconds) {
		if (seconds > 0 && !blade.home()) {
			blade.spent(() -> blade.fall(at, way, seconds));
		} else {
			blade.reaching(at, () -> {
				blade.stick(at, way);
				Dagger.stick(scene, weapon, at, way);
			});
		}
	}

	private void recall(List<Double> ids) {
		for (int i = 0; i < ids.size(); i++) {
			int id = ids.get(i).intValue();
			double wait = FIRST + NEXT * i;
			all().filter(blade -> blade.id == id && !blade.home()).forEach(blade -> blade.call(wait));
		}
	}

	private void cut(Scene scene, int mob, Vec3 way, int count, int percent) {
		deep |= percent > 0;
		Body body = scene.body(mob);
		if (percent > 0 && body != null) {
			pops.add(new Pop(PixelFont.BOLD, "+" + percent + "%", 0xFF000000 | weapon.color(), scene.t, body.feet().add(0, body.height() + .3, 0)));
		}
		strike(scene, mob, (strike, there) -> Dagger.cut(strike, weapon, there, way, count, percent > 0));
	}

	/** What happens to a mob belongs to the player's {@link Strike}, as with every weapon. */
	private static void strike(Scene scene, int mob, BiConsumer<Strike, Body> what) {
		Strike.play(scene.me().id(), strike -> {
			Body body = strike.scene().body(mob);
			if (body != null) {
				what.accept(strike, body);
			}
		});
	}

	// ---- how it goes on ----

	private Stream<Blade> all() {
		return Stream.concat(six.stream(), extras.stream());
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.gone() || !Session.playing()) {
			return false;
		}
		look(scene);
		for (Consumer<Scene> what : said) {
			what.accept(scene);
		}
		said.clear();
		toss = Math.max(0, toss - dt * 4.5);
		clack = Math.max(0, clack - dt * 2.6);
		whirl = Math.max(0, whirl - dt);
		turn += dt * TURN;
		pops.removeIf(pop -> scene.t > pop.from + LIFE);
		for (Blade blade : six) {
			if (blade.step(scene, dt, seat(scene, blade.id))) {
				clack = 1;
			}
		}
		// One that no message has sent anywhere is not there at all.
		extras.removeIf(blade -> blade.home() || blade.step(scene, dt, seat(scene, blade.id)) && arrive(scene, blade));
		return held || out() || whirl > 0;
	}

	/** What the player has in their hand by now. */
	private void look(Scene scene) {
		Weapon now = Minecraft.getInstance().level.getEntity(scene.me().id()) instanceof Player player ? held(player) : null;
		held = now != null;
		if (held) {
			weapon = now;
		}
	}

	/** An extra dagger is none of the six: it bursts into light where it would hang. */
	private boolean arrive(Scene scene, Blade blade) {
		clack = 1;
		scene.burst(seat(scene, blade.id), 8, Pieces.drops(weapon.tone(1.6), Hues.WHITE).speed(1.6).life(.4).gravity(1));
		return true;
	}

	// ---- where they wait ----

	/** 1 for the daggers to the right, −1 for those to the left. */
	private static int side(int id) {
		return id % 2 == 0 ? 1 : -1;
	}

	/** Which of the three on its side it is. */
	private static int row(int id) {
		return id % COUNT / 2;
	}

	/**
	 * Where a dagger waits. For its owner that counts as {@link Draw#view}: three on either side, none before the crosshair.
	 * For everybody else they stand like wings behind the shoulders, counted from the feet.
	 */
	private static Vec3 seat(boolean own, double t, int id) {
		int side = side(id);
		int row = row(id);
		double sway = .02 * Math.sin(t * 1.7 + id * 1.3);
		return own ? new Vec3(side * (.80 + .20 * row), (side > 0 ? -.20 : -.30) + .20 * row + sway, -1.5)
				: new Vec3(side * (.50 + .11 * row), .98 + .31 * row + 2 * sway, .30 + .05 * row);
	}

	/** What {@link #seat} counts from. */
	private static Matrix4d around(Scene scene, boolean own) {
		Body me = scene.me();
		Vec3 feet = me.feet();
		Vec3 eye = me.eye();
		return own ? new Matrix4d().translation(eye.x, eye.y, eye.z).rotateY(-me.yaw()).rotateX(me.pitch())
				: new Matrix4d().translation(feet.x, feet.y, feet.z).rotateY(-scene.turn(me));
	}

	private static Vec3 seat(Scene scene, int id) {
		boolean own = Aim.seenByOwner(scene);
		return place(around(scene, own), seat(own, scene.t, id));
	}

	private static Vec3 place(Matrix4d in, Vec3 p) {
		Vector3d out = in.transformPosition(new Vector3d(p.x, p.y, p.z));
		return new Vec3(out.x, out.y, out.z);
	}

	// ---- what is to be seen ----

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		boolean own = Aim.seenByOwner(scene);
		Light c = weapon.tone(1.4);
		Matrix4d around = own ? d.viewSpace() : around(scene, false);
		// The first that is ready is in the hand, where the game draws it.
		Blade next = held ? six.stream().filter(Blade::home).findFirst().orElse(null) : null;
		for (Blade blade : six) {
			if (!blade.home()) {
				drawOut(scene, d, blade, c, own);
			} else if (blade != next && whirl > 0) {
				drawCircling(scene, d, blade, c, place(around, seat(own, scene.t, blade.id)));
			} else if (blade != next && held) {
				drawWaiting(scene, d, blade, c, around, own);
			}
		}
		for (Blade blade : extras) {
			drawOut(scene, d, blade, c, own);
		}
		if (deep) {
			drawDepth(scene, d);
		}
		if (whirl > 0) {
			double u = Math.min(1, Math.min((whirling - whirl) * 5, whirl * 4));
			d.flat(scene.me().floor(), 2.65, c.fade(.30 * u), Style.WAVE, .94, .05, 1);
			d.lamp(scene.me().feet().add(0, 1, 0), 4.5, weapon.tone(.5 * u));
		}
		if (clack > 0 && own) {
			d.over().flat(d.view(0, -.06, -1.5), .18 + .34 * (1 - clack), c.fade(clack * .22), Style.WAVE, .86, .07, 2, d.right(), d.up());
		}
	}

	private static void drawWaiting(Scene scene, Draw d, Blade blade, Light c, Matrix4d around, boolean own) {
		double t = scene.t;
		int side = side(blade.id);
		int row = row(blade.id);
		double in = out3(blade.risen());
		double breath = .5 + .5 * Math.sin(t * 2.1 + blade.id * 1.9);
		Vec3 p = mix(own ? new Vec3(side * .2, -.5, -.9) : new Vec3(side * .2, .9, .1), seat(own, t, blade.id), in);
		// Before one's own eyes their tips lean inwards and frame the view, on a back they spread.
		double lean = own ? .23 + .10 * row : -.28 - .20 * row;
		Matrix4d m = new Matrix4d(around).translate(p.x, p.y, p.z).rotateZ(side * lean).rotateX(own ? -.26 : .2)
				.rotateY(.5 * Math.sin(t * 1.3 + blade.id)).scale(SMALL);
		d.over().sprite(PICTURE, m, LIT, c.fade(.05 + .05 * breath), 0);
		d.over().glow(place(around, p), .10 + .03 * breath, c.fade(.16 + .25 * (1 - in) + .08 * breath), .2);
	}

	/** One that flies or sticks somewhere. */
	private void drawOut(Scene scene, Draw d, Blade blade, Light c, boolean own) {
		double k = weapon.force();
		boolean flying = blade.flying();
		Vec3 eye = own ? d.view(0, 0, 0) : null;
		double gone = own ? clamp((NEAR - blade.at().distanceTo(eye)) / (NEAR - GONE)) : 0;
		Vec3 tip = flying ? add(blade.at(), blade.way(), .2) : blade.at();
		d.sprite(PICTURE, laid(tip, blade.way(), LONG, blade.roll()), LIT, c.fade((blade.coming() ? .4 : .14) + (blade.id < COUNT ? 0 : .3)), gone);
		List<Vec3> trail = own ? blade.trail().stream().filter(p -> p.distanceTo(eye) > NEAR - .2).toList() : blade.trail();
		if (trail.size() > 2) {
			double on = flying ? 1 : Math.min(1, trail.size() / 11.0);
			double wide = (blade.coming() ? .085 : .05) * (.6 + .6 * k);
			d.ribbon(trail, v -> wide * v, v -> c.fade(v * on), Style.ENERGY, 3, 9, blade.id);
			d.ribbon(trail, v -> .013 * v, v -> Hues.WHITE.fade(v * .9 * on), Style.STREAK, 0, 0, 0);
		}
		if (blade.stuck()) {
			d.glow(add(blade.at(), blade.way(), -.62), .10 + .03 * Math.sin(scene.t * 5 + blade.id), c.fade(.34), .25);
		}
		if (blade.coming()) {
			d.lamp(blade.at(), 2.6, weapon.tone(.3));
		}
	}

	/** The more daggers stick in a mob, the redder it glows and the faster that beats. */
	private void drawDepth(Scene scene, Draw d) {
		Map<Integer, Integer> stuck = new HashMap<>();
		all().filter(blade -> blade.mob() >= 0).forEach(blade -> stuck.merge(blade.mob(), 1, Integer::sum));
		stuck.forEach((mob, n) -> {
			double a = Math.min(COUNT, n) / (double) COUNT * .6;
			double beat = .75 + .25 * Math.sin(scene.t * (4 + n));
			d.aura(mob, weapon.tone(1.2).mix(Hues.BLOOD, .35).fade(.16 * a * beat), .5 * a, .5);
		});
	}

	/** 칼바람: one on its way round the player, its tip ahead, with the light it leaves behind. */
	private void drawCircling(Scene scene, Draw d, Blade blade, Light c, Vec3 seat) {
		double u = out3(Math.min(1, Math.min((whirling - whirl) * 4, whirl * 4)));
		double a = turn + blade.id * TAU / COUNT;
		Vec3 p = mix(seat, circle(scene, blade, 0), u);
		Vec3 way = unit(mix(Maths.UP, new Vec3(-Math.sin(a), 0, Math.cos(a)), u));
		d.sprite(PICTURE, laid(add(p, way, .3), way, .74, Math.PI / 2 * u), LIT, c.fade(.18), 0);
		if (u > .6) {
			List<Vec3> trail = new ArrayList<>(TAIL + 1);
			for (int i = TAIL; i >= 0; i--) {
				trail.add(circle(scene, blade, i * .062));
			}
			double wide = .05 + .05 * weapon.force();
			d.ribbon(trail, v -> wide * v, v -> c.fade(v * v * .9 * u), Style.ENERGY, 3, 9, blade.id);
			d.ribbon(trail, v -> .016 * v, v -> Hues.WHITE.fade(v * v * u), Style.STREAK, 0, 0, 0);
		}
	}

	/** Where it was on its way round, so many radians ago. */
	private Vec3 circle(Scene scene, Blade blade, double ago) {
		double a = turn + blade.id * TAU / COUNT - ago;
		return scene.me().feet().add(ROUND * Math.cos(a), HIGH + .10 * Math.sin(a * 2 + blade.id), ROUND * Math.sin(a));
	}

	/** For a dagger with its tip at p that points along d, this long and turned about itself. */
	private static Matrix4d laid(Vec3 p, Vec3 d, double size, double roll) {
		Vec3[] plane = Maths.across(d);
		Vec3 x = plane[0];
		Vec3 z = plane[1];
		Vec3 middle = add(p, d, -size / 2);
		return new Matrix4d(x.x, x.y, x.z, 0, d.x, d.y, d.z, 0, z.x, z.y, z.z, 0, middle.x, middle.y, middle.z, 1).rotateY(roll).scale(size);
	}

	// ---- on the HUD ----

	@Override
	public void place(Scene scene, View view, GuiGraphicsExtractor graphics) {
		int x = view.width() / 2;
		int y = view.height() / 2;
		Row now = new Row(held ? ready() : -1, whirl > 0 ? (int) Math.ceil((BAR - 2) * whirl / whirling) : 0, 0xFF000000 | weapon.color());
		if (now.ready >= 0 || now.left > 0) {
			if (!now.equals(painted)) {
				painted = now;
				ROW.paint(now::paint);
			}
			ROW.draw(graphics, x - BAR / 2, y + 9);
		}
		for (Pop pop : pops) {
			double u = clamp((scene.t - pop.from) / LIFE);
			Vec3 spot = pop.over == null ? new Vec3(x + 16, y - 6, 0) : Effects.spot(pop.over, view);
			if (spot != null) {
				pop.draw(graphics, (int) Math.round(spot.x), (int) Math.round(spot.y - 7 * out3(u)), clamp((1 - u) * 3));
			}
		}
	}

	/** What is under the crosshair: a small mark for every dagger that can be thrown, and how much is left of 칼바람. */
	private record Row(int ready, int left, int color) {
		void paint(Pixels on) {
			if (ready >= 0) {
				int x = (BAR - COUNT * 3 - 1) / 2;
				on.fill(x, 0, COUNT * 3 + 1, 5, BACK);
				for (int i = 0; i < ready; i++) {
					on.fill(x + 1 + i * 3, 1, 2, 3, color);
				}
			}
			if (left > 0) {
				on.fill(0, 7, BAR, 3, Colors.INK);
				on.fill(1, 8, left, 1, color);
			}
		}
	}

	/** A word that rises and fades, over a place in the world or beside the crosshair. */
	private static final class Pop {
		private static final int WIDTH = 64;
		private static final int LINE = 12;
		/** Each word keeps its canvas for as long as it is seen. */
		private static final Canvas[] CANVASES = new Canvas[8];
		private static int last;

		private final PixelFont font;
		private final String text;
		private final int color;
		private final double from;
		private final @Nullable Vec3 over;
		private @Nullable Canvas canvas;

		private Pop(PixelFont font, String text, int color, double from, @Nullable Vec3 over) {
			this.font = font;
			this.text = text;
			this.color = color;
			this.from = from;
			this.over = over;
		}

		/** Around x, standing on y. */
		private void draw(GuiGraphicsExtractor graphics, int x, int y, double there) {
			if (canvas == null) {
				last = (last + 1) % CANVASES.length;
				if (CANVASES[last] == null) {
					CANVASES[last] = new Canvas("daggers/word" + last, WIDTH, LINE + 4);
				}
				canvas = CANVASES[last];
				canvas.paint(on -> {
					on.centered(font, text, WIDTH / 2 + 1, LINE + 1, Colors.INK);
					on.centered(font, text, WIDTH / 2, LINE, color);
				});
			}
			canvas.draw(graphics, x - WIDTH / 2, y - LINE, there);
		}
	}
}
