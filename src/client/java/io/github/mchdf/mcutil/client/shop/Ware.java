package io.github.mchdf.mcutil.client.shop;

import org.jspecify.annotations.Nullable;

/** The drawing of one thing on the counter. It is painted again only when something about it changed. */
final class Ware {
	private static final int WIDTH = 60;
	private static final int HEIGHT = 60;
	/** Where the thing stands in the drawing. */
	private static final int FOOT_X = 30;
	private static final int FOOT_Y = 46;

	/**
	 * How a thing is held: its size, how much of its height is left while it is squashed from landing, how far
	 * {@code above} the counter the point is that it turns around, the turns, and how much of the thing is below that
	 * point (0 for one that stands).
	 */
	record Hold(double size, double squash, double above, double turnX, double turnY, double turnZ, double below) {
	}

	private final Surface surface;
	private final Pose pose = new Pose();
	private @Nullable Thing thing;
	private @Nullable Hold hold;
	private Surface.@Nullable Light light;

	Ware(double scale) {
		surface = new Surface(WIDTH, HEIGHT, scale);
	}

	void paint(Thing thing, Hold hold, Surface.Light light) {
		if (thing == this.thing && hold.equals(this.hold) && light.equals(this.light)) {
			return;
		}
		this.thing = thing;
		this.hold = hold;
		this.light = light;
		surface.clear();
		boolean die = thing.kind() == Thing.Kind.DIE;
		double size = hold.size * surface.scale;
		pose.at(FOOT_X * surface.scale, (FOOT_Y - hold.above) * surface.scale, 0).size(size, (die ? size : -size) * hold.squash, size)
				.turnX(hold.turnX).turnZ(hold.turnZ).turnY(hold.turnY);
		if (!die) {
			pose.move(-thing.width() / 2., -thing.height() * hold.below, -8);
		}
		surface.paint(pose, thing.picture(), thing.width(), thing.faces(), die, light);
	}

	/** Shows it standing at this point of the window. */
	void draw(Stage stage, Frame frame, double x, double y) {
		stage.picture(surface.picture, frame.x(x - FOOT_X), frame.y(y - FOOT_Y), frame.size(WIDTH), frame.size(HEIGHT), 1, 1);
	}
}
