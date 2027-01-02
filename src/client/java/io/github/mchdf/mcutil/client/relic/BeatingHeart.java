package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Placed;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.Wire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * 뛰는 심장: a heartbeat closes in on the crosshair, for as long as the relic is worn. Blows on the beat hurt more and
 * fill a cell of the heart; with all five full it can be burst.
 *
 * <p>The beat runs only here, so that no delay of the connection spoils it: {@link #attack} tells the plugin of an
 * attack on the beat right before the attack itself. What a blow and the bursting look like, on other players too, is
 * {@link HeartBlow} and {@link HeartBurst}.
 */
public final class BeatingHeart implements Placed {
	private static final String RELIC = "beating_heart";

	static final Handling HANDLING = new Handling() {
		@Override
		public void tick() {
			int me = Minecraft.getInstance().player.getId();
			if (Effects.find(BeatingHeart.class, me) == null) {
				Effects.start(new BeatingHeart(), me);
			}
		}

		@Override
		public void press() {
			Say.what(RELIC, "use");
		}
	};

	static final Light HEART = Light.of(0xFF2030, 3.4);
	static final Light BEAT = Light.of(0xFFA23C, 3.2);
	/** Seconds from one beat to the next, and how far beside one an attack still belongs to it. */
	private static final double PERIOD = 1.05;
	private static final double WINDOW = .13;
	private static final int CELLS = 5;

	/** The rings and cells around the crosshair, as fine as the screen; this many GUI pixels to each side. */
	private static final int REACH = 52;
	private static final Canvas MARKS = new Canvas("relic/heart", 1, 1);
	private static final String[] CELL = {".X.X.", "XXXXX", "XXXXX", ".XXX.", "..X.."};
	private static final int RED = 0xFFFF5A64;
	private static final int FULL = 0xFFFF3A48;
	private static final int GLINT = 0xFFFFD0C8;
	private static final int EMPTY = 0xE6502830;

	// When each part of the heartbeat starts, in seconds from the beat. The recording has both strokes, the first a moment after
	// its start, so it has to begin early.
	private static final double STROKES = -.05;
	private static final double FIRST = 0;
	private static final double SECOND = .14;
	private static final double STRAIN = .52;
	/** The beat is heard while a mob is this near, and more softly without one as long as a cell is full. */
	private static final double NEAR = 16;
	private static final double ALONE = .5;
	/** It comes and goes by so much with every beat. */
	private static final double FADING = 1 / 3.0;

	private final double began = Hud.now();
	private long beats;
	private int cells;
	/** The last word of the server on the cells that has been taken in. */
	private Wire.@Nullable Hud known;
	/** 1 at a beat, and 1 when a blow fell on it; both calm down at once. */
	private double thump;
	private double pop;
	/** How loud the beat is now, up to 1; not heard at all from 0 downwards. */
	private double loud;
	/** Up to which moment the heart has been heard, in beats since it began. */
	private double heard;
	/** Whether the player has already heard that all cells are full. */
	private boolean told;

	/** The player attacks, throws or calls back a dagger, or releases the cannon at this very moment. */
	public static void attack() {
		LocalPlayer player = Minecraft.getInstance().player;
		BeatingHeart heart = player == null ? null : Effects.find(BeatingHeart.class, player.getId());
		if (heart != null && heart.onBeat()) {
			Say.what(RELIC, "beat");
		}
	}

	static void hear(Wire.RelicFx message) {
		BeatingHeart heart = Effects.find(BeatingHeart.class, message.who());
		switch (message.act()) {
			case "beat" -> {
				// The plugin's beat is higher with every cell, which makes a tune of them.
				Sounds.instead(SoundEvents.WARDEN_HEARTBEAT);
				int full = message.n().getFirst().intValue();
				Effects.start(new HeartBlow(message.mobs(), full, heart != null && full == CELLS && !heart.told), message.who());
				if (heart != null) {
					heart.fill(full);
					heart.pop = 1;
				}
			}
			case "miss" -> {
				if (heart != null) {
					heart.fill(message.n().getFirst().intValue());
					soundMiss();
				}
			}
			case "use" -> {
				Effects.start(new HeartBurst(message.mobs(), message.n().get(4)), message.who());
				if (heart != null) {
					heart.fill(0);
					// It holds still for a beat or two after that.
					heart.loud = -FADING;
				}
			}
			default -> {
			}
		}
	}

	private void fill(int cells) {
		this.cells = cells;
		told = cells == CELLS;
		known = Session.get(Wire.Hud.class);
	}

	/** How much of the way from the last beat to the next is over, 0 to 1. */
	private double phase() {
		double beat = (Hud.now() - began) / PERIOD;
		return beat - Math.floor(beat);
	}

	private boolean onBeat() {
		double phase = phase();
		return Math.min(phase, 1 - phase) * PERIOD < WINDOW;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (!Relics.worn(RELIC) || !scene.own() || scene.gone()) {
			return false;
		}
		Wire.Hud hud = Session.get(Wire.Hud.class);
		if (hud != known) {
			known = hud;
			cells = hud.relic().charge();
			told &= cells == CELLS;
		}
		thump = Math.max(0, thump - dt * 3.2);
		pop = Math.max(0, pop - dt * 2.4);
		long now = (long) ((Hud.now() - began) / PERIOD);
		if (now > beats) {
			beats = now;
			thump = 1;
			scene.shake(.12 + cells * .04);
			scene.wave(scene.me().floor(), 3 + cells * .5, HEART).life(.55);
		}
		soundHeart(scene);
		return true;
	}

	// ---- what it sounds like ----

	/** Looked up once a beat. */
	private static boolean mobNear(Scene scene) {
		AABB around = AABB.ofSize(scene.me().chest(), 2 * NEAR, NEAR, 2 * NEAR);
		return !Minecraft.getInstance().level.getEntitiesOfClass(Mob.class, around, mob -> mob instanceof Enemy && mob.isAlive()).isEmpty();
	}

	/**
	 * Raw flesh that beats, soft, for it goes on for whole fights: two deep strokes, the first right on the beat, each with
	 * the wet smack of a valve. The fuller it is, the louder and heavier all of it gets, and once it is full its sinews creak
	 * between the beats.
	 */
	private void soundHeart(Scene scene) {
		double before = heard;
		heard = (Hud.now() - began) / PERIOD;
		double full = (double) Math.clamp(cells, 0, CELLS) / CELLS;
		if (due(before, STROKES)) {
			loud += clamp((mobNear(scene) ? 1 : cells > 0 ? ALONE : 0) - loud, -FADING, FADING);
			inside(Clip.LUB, .35 + .30 * full, .85);
		}
		if (due(before, FIRST)) {
			inside(Clip.THUD, .6 + .4 * full, .55);
			inside(Clip.SMALL_SQUISH, .20 + .25 * full, Maths.rnd(.7, .8));
			if (cells > 0) {
				inside(Clip.GOLEM_STEP, .75 * full, .65);
			}
		}
		if (due(before, SECOND)) {
			inside(Clip.SMALL_SQUISH, .12 + .18 * full, Maths.rnd(.85, .95));
		}
		if (cells >= CELLS && due(before, STRAIN)) {
			inside(Clip.LEATHER, .9, Maths.rnd(.52, .6));
		}
	}

	/** Whether so many seconds from a beat have just gone by. */
	private boolean due(double before, double seconds) {
		double moment = seconds / PERIOD;
		double beat = Math.floor(heard - moment);
		return beat > Math.floor(before - moment) && (heard - moment - beat) * PERIOD < Sounds.LATE;
	}

	private void inside(Clip clip, double volume, double pitch) {
		if (loud > 0) {
			Sounds.inside(clip, volume * loud, pitch);
		}
	}

	/** A blow beside the beat: the heart stumbles, slack and wet. */
	private static void soundMiss() {
		Sounds.inside(Clip.SQUISH, .7, .5);
		Sounds.inside(Clip.THUD, 1, .5);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = thump * thump;
		double n = (double) cells / CELLS;
		post.vignette(Light.rgb(.55, .02, .03), (.16 + .5 * n) * (.45 + .55 * t));
		post.veins(n * (.35 + .5 * t));
		d.lamp(d.view(0, -.2, -1.2), 7, HEART.times((.10 + n * .3) * t));
		post.chroma(.010 * pop);
		if (cells >= CELLS) {
			post.hand(Light.rgb(2, .25, .08), .35 + .25 * t);
		} else {
			post.hand(Light.rgb(2.2, .8, .12), .5 * pop);
		}
	}

	@Override
	public void place(Scene scene, View view, GuiGraphicsExtractor graphics) {
		int scale = Minecraft.getInstance().getWindow().getGuiScale();
		MARKS.resize(2 * REACH * scale, 2 * REACH * scale);
		MARKS.paint(on -> {
			paintRings(on, scale);
			paintCells(on, scale);
			paintWords(on, scale);
		});
		MARKS.draw(graphics, view.width() / 2.0 - REACH, view.height() / 2.0 - REACH, 1.0 / scale, 1);
	}

	/** Two arcs run inwards and meet the ring around the crosshair on the beat. */
	private void paintRings(Pixels on, int scale) {
		double middle = REACH * scale;
		double phase = phase();
		on.arc(middle, middle, (7.5 + thump * 1.5) * scale, 0, TAU, 1.4 * scale, (6 + thump * 10) * scale, pop > 0 ? 0xFFFFE9A8 : RED);
		double r = (7 + 30 * (1 - phase)) * scale;
		int color = onBeat() ? Colors.GOLD : Colors.alpha(RED, .25 + .75 * phase);
		on.arc(middle, middle, r, -.95, .95, 1.6 * scale, 5 * scale, color);
		on.arc(middle, middle, r, Math.PI - .95, Math.PI + .95, 1.6 * scale, 5 * scale, color);
		if (pop > 0) {
			on.arc(middle, middle, (8 + (1 - pop) * 26) * scale, 0, TAU, 2 * pop * scale, 8 * scale, Colors.alpha(Colors.GOLD, pop));
		}
	}

	private void paintCells(Pixels on, int scale) {
		int lift = cells == CELLS ? (int) Math.round(thump * scale) : 0;
		for (int i = 0; i < CELLS; i++) {
			boolean full = i < cells;
			int left = (int) Math.round((REACH - 20.5 + i * 9) * scale);
			int top = (REACH + 30) * scale - lift;
			for (int row = 0; row < CELL.length; row++) {
				for (int column = 0; column < CELL[row].length(); column++) {
					if (CELL[row].charAt(column) == 'X') {
						on.fill(left + column * scale, top + row * scale, scale, scale, !full ? EMPTY : row == 1 && column == 1 ? GLINT : FULL);
					}
				}
			}
		}
	}

	private void paintWords(Pixels on, int scale) {
		if (pop > .3) {
			write(on, scale, "딱!", 30, -16);
		}
		if (cells >= CELLS) {
			write(on, scale, Minecraft.getInstance().options.keySwapOffhand.getTranslatedKeyMessage().getString().toUpperCase(), 0, 44);
		}
	}

	/** Around a place counted from the crosshair, with a shadow. */
	private static void write(Pixels on, int scale, String text, int x, int y) {
		int left = (REACH + x) * scale - PixelFont.BOLD.width(text) * scale / 2;
		int line = (REACH + y + 4) * scale;
		on.text(PixelFont.BOLD, text, left + scale, line + scale, scale, Colors.INK);
		on.text(PixelFont.BOLD, text, left, line, scale, Colors.GOLD);
	}
}
