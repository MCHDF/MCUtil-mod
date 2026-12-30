package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;

import com.mojang.blaze3d.platform.Window;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Shape;
import io.github.mchdf.mcutil.client.fx.Style;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * The weight of 뒤집는 추 before the eyes: a bob of brass blocks on a chain, which turns round the middle of the view like the
 * hand of a clock to wherever down is. While it pulls it hangs far out, at the edge of the view.
 */
final class Plumb {
	/** How far before the eyes it hangs. */
	private static final double NEAR = 1.5;
	private static final double SHORT = .22;
	private static final double LONG = .66;
	private static final double DOWNWARDS = .46;
	/** From its end of the chain to the tip of the bob, and how high the view is that far before the eyes. */
	private static final double BOB_LONG = .84;
	private static final double VIEW = BloodBrush.DESIGN * NEAR;
	/** So many GUI pixels at the bottom of the screen are the HUD's; straight down the bob must not hang behind it. */
	private static final double HUD = 60;
	/** So long and so large is a link of its chain. */
	private static final double LINK = .062;
	private static final double LINK_SIZE = .29;
	private static final Light IRON = Light.rgb(1.15, 1.1, 1.2);
	private static final Light BRASS = Light.rgb(.50, .47, .45);
	private static final Light STEEL = Light.rgb(.80, .80, .90);
	private static final String GOLD_PICTURE = "minecraft:textures/block/gold_block.png";
	private static final String STONE_PICTURE = "minecraft:textures/block/amethyst_block.png";

	/** One block of the bob; the stone in its middle glows. */
	private record Part(String picture, Shape shape, Light lit, boolean glows) {
	}

	private static final List<Part> BOB = bob();

	/** 0 straight down on the view, growing to the right, and how fast it turns. */
	private double angle = .7;
	private double speed;
	/** How much of it is there, from 0 to 1, and how far out it hangs. */
	private double shown;
	private double far;

	/** Swings on towards {@code goal}; {@code there} while it is held or pulls, {@code pulls} while the mobs fall after it. */
	void step(double dt, double goal, boolean there, boolean pulls) {
		shown = clamp(shown + dt * (there ? 5 : -3.2));
		far += ((pulls ? 1 : 0) - far) * Math.min(1, dt * 7);
		double off = goal - angle;
		off -= Math.round(off / TAU) * TAU;
		speed += (off * (pulls ? 190 : 70) - speed * (pulls ? 15 : 7)) * dt;
		angle += speed * dt;
	}

	boolean there() {
		return shown > 0;
	}

	/** How fast it turns, to let the chain be heard. */
	double turning() {
		return Math.abs(speed);
	}

	/**
	 * Draws it with all its light.
	 *
	 * @param drawn how far the flick has got, from 0 to 1
	 * @param held whether it is still held in the middle of the view
	 * @param hud whether the player's HUD lies over it
	 */
	void draw(Draw d, double t, double drawn, boolean held, boolean pulls, double fade, boolean hud) {
		double k = ease(shown);
		if (k <= .01) {
			return;
		}
		double x = Math.sin(angle);
		double y = -Math.cos(angle);
		Window window = Minecraft.getInstance().getWindow();
		double wide = lerp(y < 0 ? DOWNWARDS : 1, (double) window.getWidth() / window.getHeight() * .86, Math.abs(x));
		double long_ = lerp(SHORT + .06 * (held ? drawn : 0), LONG * wide, far) * (.55 + .45 * k);
		double size = lerp(.62, .44, far);
		if (hud && y < 0) {
			double room = (.5 - HUD / window.getGuiScaledHeight()) * VIEW;
			double fit = lerp(1, clamp(room / (long_ + size * BOB_LONG)), -y);
			long_ *= fit;
			size *= fit;
		}
		double gone = Math.max(1 - fade, pulls ? 0 : 1 - k);
		Draw over = d.over();

		double from = Math.max(.03, lerp(.03, long_ - .34, far));
		int links = (int) Math.max(1, Math.round((long_ - from) / LINK));
		for (int i = 0; i < links; i++) {
			double at = lerp(from, long_, (i + .5) / links);
			Matrix4d m = place(d, x * at, y * at).scale(LINK_SIZE).rotateY(i % 2 * Math.PI / 2).rotateZ(Math.PI / 2);
			over.solid(ChainHook.STEEL_PICTURE, ChainHook.LINK, m, IRON, Light.NONE, gone);
		}
		double hot = pulls ? 1 : held ? .35 + .65 * drawn : .2;
		Light glow = TumblingWeight.PULL.times(.30 + hot * .75).fade(.80);
		Matrix4d m = place(d, x * long_, y * long_).scale(size);
		Vector3d stone = m.transformPosition(new Vector3d(0, -.40, 0));
		m.rotateY(t * 1.3);
		for (Part part : BOB) {
			over.solid(part.picture, part.shape, m, part.lit, part.glows ? glow : Light.NONE, gone);
		}
		over.glow(new Vec3(stone.x, stone.y, stone.z), .26, TumblingWeight.PULL.fade(.11 * hot * k * fade), 0);
		if (pulls) {
			double end = long_ + .02;
			List<Vec3> trail = new ArrayList<>(3);
			for (double back : new double[] {0, .3, .75}) {
				trail.add(d.view(x * (end - back), y * (end - back), -NEAR));
			}
			over.ribbon(trail, u -> .05, u -> TumblingWeight.PULL.fade(.5 * (1 - u) * fade), Style.MIST, 0, 0, 1);
		}
		if (held) {
			over.flat(d.view(0, 0, -NEAR), .058, TumblingWeight.PULL.fade(.9 * k), Style.WAVE, .8, .10, 1, d.right(), d.up());
		}
	}

	private Matrix4d place(Draw d, double x, double y) {
		return d.viewSpace().translate(x, y, -NEAR).rotateZ(angle);
	}

	private static List<Part> bob() {
		double[][] blocks = {{.10, .07}, {.22, .05}, {.34, .09}, {.28, .09}, {.36, .10}, {.29, .09}, {.21, .09}, {.13, .08}, {.07, .11}};
		List<Part> parts = new ArrayList<>();
		double y = -.05;
		for (int i = 0; i < blocks.length; i++) {
			double wide = blocks[i][0];
			double high = blocks[i][1];
			y -= high;
			Shape shape = painted(Shape.box(0, 0, -wide / 2, y, -wide / 2, wide, high, wide), 1, 1, 14, 14);
			boolean stone = i == 3;
			boolean tip = i == blocks.length - 1;
			parts.add(new Part(stone ? STONE_PICTURE : tip ? ChainHook.STEEL_PICTURE : GOLD_PICTURE, shape, stone || tip ? STEEL : BRASS, stone));
		}
		return List.copyOf(parts);
	}

	/** The same shape with this patch of its picture on every side. */
	static Shape painted(Shape shape, double left, double top, double w, double h) {
		return new Shape(shape.faces().stream().map(f -> new Shape.Face(f.x(), f.y(), f.z(), f.ax(), f.ay(), f.az(), f.bx(), f.by(), f.bz(),
				f.nx(), f.ny(), f.nz(), left, top, w, h)).toList());
	}
}
