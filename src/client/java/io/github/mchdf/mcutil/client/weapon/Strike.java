package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/**
 * Whatever of a player's weapon is over within a second: its swings, cuts and beams, and what its hits leave behind.
 * There is one for each player, as long as something happens.
 */
final class Strike implements Effect {
	/** Something that is drawn for a short while, {@code u} of which has passed, from 0 to 1. */
	interface Look {
		void draw(Draw d, Post post, double u);
	}

	private record Shown(double from, double life, Look look) {
	}

	private record Doomed(Body mob, double until, Consumer<Body> end) {
	}

	/** The server says that a mob is dead a little after it says that it was hit. */
	private static final double DYING = .25;
	private static final double LINGER = 1;
	private final List<Consumer<Strike>> said = new ArrayList<>();
	private final List<Shown> shown = new ArrayList<>();
	private final List<Doomed> doomed = new ArrayList<>();
	private Scene scene;
	private double busy;
	/** The side the last swing came from: 1 the right, -1 the left. */
	int side = 1;

	/** Lets a player's weapon do something, from the next picture on. */
	static void play(int player, Consumer<Strike> what) {
		Strike strike = Effects.find(Strike.class, player);
		(strike == null ? Effects.start(new Strike(), player) : strike).said.add(what);
	}

	Scene scene() {
		return scene;
	}

	/** Draws something for so many seconds, beginning after {@code wait}. */
	void show(double wait, double life, Look look) {
		shown.add(new Shown(scene.t + wait, life, look));
	}

	void show(double life, Look look) {
		show(0, life, look);
	}

	/** Does something where this mob was, if it turns out that the hit has killed it. */
	void ifKilled(Body mob, Consumer<Body> end) {
		doomed.add(new Doomed(mob, scene.t + DYING, end));
	}

	@Override
	public boolean step(Scene scene, double dt) {
		this.scene = scene;
		for (Consumer<Strike> what : said) {
			what.accept(this);
			busy = scene.t;
		}
		said.clear();
		shown.removeIf(one -> scene.t > one.from + one.life);
		doomed.removeIf(one -> dead(one.mob.id()) ? end(one) : scene.t > one.until);
		return !shown.isEmpty() || scene.t < busy + LINGER;
	}

	private static boolean dead(int mob) {
		Minecraft client = Minecraft.getInstance();
		return client.level != null && (!(client.level.getEntity(mob) instanceof LivingEntity living) || living.isDeadOrDying());
	}

	private boolean end(Doomed one) {
		Body now = scene.body(one.mob.id());
		one.end.accept(now == null ? one.mob : now);
		return true;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		for (Shown one : shown) {
			double u = (scene.t - one.from) / one.life;
			if (u >= 0 && u < 1) {
				one.look.draw(d, post, u);
			}
		}
	}
}
