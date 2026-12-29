package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import java.util.List;

/** The merchant behind the counter: the game's wandering trader, whose head follows the cursor and who nods, shakes his head and tosses goods. */
final class Merchant {
	/** Where his eyes and his hands are. */
	static final double EYES_X = 240;
	static final double EYES_Y = 62;
	static final double HANDS_X = 240;
	static final double HANDS_Y = 104;

	private static final int LEFT = 180;
	private static final int TOP = 30;
	private static final int WIDTH = 120;
	private static final int HEIGHT = 124;
	/** Pixels one block of him takes, how far his head is above the picture, and the size the game draws villagers at. */
	private static final double BLOCK = 62;
	private static final double ABOVE = -19;
	private static final double VILLAGER = .9375;
	private static final int SHEET = 64;

	/** One part of the model; {@code closed} ones have no holes to look into. */
	private record Part(List<Face> faces, boolean closed) {
	}

	private static final List<Part> BODY = List.of(
			new Part(Face.box(16, 20, -4, 0, -3, 8, 12, 6), true),
			new Part(Face.box(0, 38, -4, 0, -3, 8, 20, 6, .5, false), false));
	private static final List<Part> ARMS = List.of(
			new Part(Face.box(44, 22, -8, -2, -2, 4, 8, 4), true),
			new Part(Face.box(44, 22, 4, -2, -2, 4, 8, 4, 0, true), true),
			new Part(Face.box(40, 38, -4, 2, -2, 8, 4, 4), true));
	private static final List<Part> HEAD = List.of(
			new Part(Face.box(0, 0, -4, -10, -4, 8, 10, 8), true),
			new Part(Face.box(32, 0, -4, -10, -4, 8, 10, 8, .51, false), false),
			new Part(Face.box(24, 0, -1, -3, -6, 2, 4, 2), true));

	/** What he does at this moment. {@code up} is 0 below the counter and 1 standing, the rest are 0 while he is at rest. */
	record Gesture(double up, double breath, double bow, double toss, double shake) {
	}

	private final Surface surface;
	private final Image skin = Images.get("minecraft:textures/entity/wandering_trader/wandering_trader.png");
	private final Pose stand = new Pose();
	private final Pose bone = new Pose();

	Merchant(double scale) {
		surface = new Surface(WIDTH, HEIGHT, scale);
	}

	/** Paints him looking at the point {@code lookX lookY} of the window. */
	void paint(double lookX, double lookY, Gesture gesture) {
		surface.clear();
		if (gesture.up <= 0) {
			return;
		}
		double side = Math.atan((EYES_X - lookX) / 90);
		double height = Math.atan((EYES_Y - lookY) / 90);
		double block = BLOCK * surface.scale;
		double down = (ABOVE + (1 - gesture.up) * 100 + BLOCK) / BLOCK / VILLAGER;
		stand.at(WIDTH / 2. * surface.scale, 0, 0).size(block, block, -block).turnY(Math.toRadians(side * 10)).size(VILLAGER).move(0, down, 0);
		paint(BODY, bone.set(stand));
		paint(ARMS, bone.set(stand).move(0, (3 + gesture.breath) / 16, -1 / 16.).turnX(-.75 - gesture.bow * .4 - gesture.toss * .3));
		paint(HEAD, bone.set(stand).move(0, gesture.breath * .5 / 16, 0).turnZ(gesture.shake).turnY(Math.toRadians(side * 30))
				.turnX(-Math.toRadians(height * 24) + gesture.bow));
	}

	private void paint(List<Part> parts, Pose pose) {
		pose.size(1 / 16.);
		for (Part part : parts) {
			surface.paint(pose, skin, SHEET, part.faces, part.closed, Surface.Light.PLAIN);
		}
	}

	void draw(Stage stage, Frame frame) {
		stage.picture(surface.picture, frame.x(LEFT), frame.y(TOP), frame.size(WIDTH), frame.size(HEIGHT), 1, 1);
	}
}
