package io.github.mchdf.mcutil.client.fx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Everything the effects put into one picture, before it is drawn. */
final class Frame {
	/** place 3, uv 2, colour 4, style 4, normal 3 and how it is hidden */
	static final int LIGHT_FLOATS = 17;
	/** place 3, uv 2, colour 4, wash 4, gone 1 and whether it is held before the eye */
	static final int SOLID_FLOATS = 15;
	private static final int LAMPS = 8;

	record Lamp(Vec3 at, double reach, Light color, double weight) {
	}

	final Batch world = new Batch(LIGHT_FLOATS);
	final Batch over = new Batch(LIGHT_FLOATS);
	/** The same for the effect that a {@link Realm} belongs to. */
	final Batch placeWorld = new Batch(LIGHT_FLOATS);
	final Batch placeOver = new Batch(LIGHT_FLOATS);
	final Batch solids = new Batch(SOLID_FLOATS);
	final List<Lamp> lamps = new ArrayList<>();
	final Models models = new Models();
	final Post post = new Post(this);
	final Draw draw = new Draw(this, Draw.Layer.WORLD);
	final Draw overDraw = new Draw(this, Draw.Layer.OVER);
	Sight sight;
	/** Whose effect is being drawn; what they hold before their eyes hangs on this. */
	private Body holder;
	private boolean own;
	private boolean first;
	private boolean place;

	void begin(Sight sight) {
		this.sight = sight;
		for (Batch batch : new Batch[] {world, over, placeWorld, placeOver, solids}) {
			batch.clear();
		}
		lamps.clear();
		models.clear();
		post.clear();
	}

	/**
	 * Goes on to another effect: whose it is, whether the player looks from there, whether that is out of their eyes or
	 * from behind, and whether a {@link Realm} belongs to it.
	 */
	void hold(Body holder, boolean own, boolean first, boolean place) {
		this.holder = holder;
		this.own = own;
		this.first = own && first;
		this.place = place;
	}

	/** Where the light of this effect goes. */
	Batch batch(Draw.Layer layer) {
		return layer == Draw.Layer.WORLD ? place ? placeWorld : world : place ? placeOver : over;
	}

	/** Whether the effect is the player's own, so it may do something to their picture. */
	boolean own() {
		return own;
	}

	/** Whether the player looks out of the eyes it belongs to. */
	boolean first() {
		return first;
	}

	Vec3 eye() {
		return first ? sight.at : holder.eye();
	}

	Vec3 eyeForward() {
		return first ? sight.forward : holder.look();
	}

	Vec3 eyeRight() {
		return first ? sight.right.scale(sight.widening) : new Vec3(Math.cos(holder.yaw()), 0, Math.sin(holder.yaw()));
	}

	Vec3 eyeUp() {
		return first ? sight.up.scale(sight.widening) : Maths.look(holder.yaw(), holder.pitch() + Math.PI / 2);
	}

	void lamp(Vec3 at, double reach, Light color) {
		double weight = color.strongest() * reach / (1 + at.distanceTo(sight.at) * .2);
		if (weight <= 0) {
			return;
		}
		int i = lamps.size();
		while (i > 0 && lamps.get(i - 1).weight < weight) {
			i--;
		}
		lamps.add(i, new Lamp(at, reach, color, weight));
		if (lamps.size() > LAMPS) {
			lamps.removeLast();
		}
	}
}
