package io.github.mchdf.mcutil.client.fx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the effects do to the finished picture. Give the design's numbers for every picture they hold in; they are
 * softened here just as the design softens them. Where two effects want the same, the stronger one gets it.
 *
 * <p>The bends that belong to a place in the world are for everybody. All else is only for whoever the effect belongs
 * to: calls from somebody else's effect do nothing.
 */
public final class Post {
	private static final int SHOCKS = 3;
	private static final int SCANS = 3;
	private static final float[] OFF = {0, 0, 0, 0};
	private static final Light CUT = Light.rgb(.012, .006, .020);

	final List<float[]> shocks = new ArrayList<>();
	final List<float[]> scans = new ArrayList<>();
	Light scanLight;
	float[] hole;
	double holeAway;
	float[] lens;
	Light lensLight;
	@Nullable Room room;
	float[] tear;
	Light tearLight;
	Light tint;
	Light vignette;
	Light flash;
	Light hand;
	Light shine;
	double grey;
	double speed;
	double rewind;
	double veins;
	double ice;
	double chroma;
	double slow;
	boolean kept;
	boolean rushing;
	double cut;
	private final Frame frame;

	Post(Frame frame) {
		this.frame = frame;
		clear();
	}

	void clear() {
		shocks.clear();
		scans.clear();
		scanLight = lensLight = tearLight = tint = vignette = flash = hand = shine = Light.NONE;
		hole = lens = tear = OFF;
		grey = speed = rewind = veins = ice = chroma = slow = cut = 0;
		kept = rushing = false;
		room = null;
	}

	/** A ring around a place, radius in blocks, at which the picture bends: .05 slightly, .1 strongly. */
	public void shock(Vec3 at, double radius, double strength) {
		Vec3 p = frame.sight.spot(at);
		if (p.z >= .2) {
			bend((float) p.x, (float) p.y, onScreen(radius, p.z), strength);
		}
	}

	/** The same round the middle of the screen, for what happens to the player themselves; the screen is 1 high. */
	public void ripple(double radius, double strength) {
		if (frame.own()) {
			bend(0, 0, (float) radius, strength);
		}
	}

	private void bend(float x, float y, float radius, double strength) {
		if (strength <= 0) {
			return;
		}
		int i = shocks.size();
		while (i > 0 && shocks.get(i - 1)[3] < strength * .45) {
			i--;
		}
		shocks.add(i, new float[] {x, y, radius, (float) (strength * .45)});
		if (shocks.size() > SHOCKS) {
			shocks.removeLast();
		}
	}

	/** A black hole at a place, radius in blocks: light bends round it and nothing leaves its middle. What is much nearer hides it. */
	public void hole(Vec3 at, double radius, double strength) {
		Vec3 p = frame.sight.spot(at);
		if (p.z > .3 && strength > hole[3]) {
			hole = new float[] {(float) p.x, (float) p.y, onScreen(radius, p.z), (float) strength};
			holeAway = p.z;
		}
	}

	private float onScreen(double blocks, double away) {
		return (float) (blocks * frame.sight.focus / away / 2);
	}

	/** A wave that has run {@code radius} blocks through the world from a place and lights up the edges of blocks behind it. */
	public void scan(Vec3 at, double radius, Light c) {
		if (radius > 0 && scans.size() < SCANS) {
			Vec3 p = at.subtract(frame.sight.at);
			scans.add(new float[] {(float) p.x, (float) p.y, (float) p.z, (float) radius});
			scanLight = c;
		}
	}

	/** An eye on the screen, open from 0 to 1, through which {@link Draw#far} is seen. Counted like {@link Draw#spot}. */
	public void lens(double x, double y, double radius, double open, Light c) {
		if (frame.own() && open > 0) {
			lens = new float[] {(float) x, (float) y, (float) radius, (float) open};
			lensLight = c;
		}
	}

	/** The room to be seen in the lens. Call it before drawing anything with {@link Draw#far}, which then lies in that room. */
	public void room(Room room) {
		if (frame.own() && !room.broken) {
			this.room = room;
		}
	}

	/**
	 * Tears the picture apart down its middle, open from 0 to 1. Behind it lies the world as it is now; with
	 * {@link #keep} what is torn is the picture from before.
	 */
	public void tear(double open, double seed, Light c) {
		if (frame.own()) {
			tear = new float[] {(float) open, 1, (float) seed, 0};
			tearLight = c;
		}
	}

	/** Holds on to the game's picture from the first time this is called until it is no longer called. */
	public void keep() {
		kept |= frame.own();
	}

	/** Multiplies the picture with a colour, {@code k} of it. */
	public void tint(double r, double g, double b, double k) {
		tint = stronger(tint, Light.rgb(r, g, b), k);
	}

	/** Lets a colour come in from the edges. */
	public void vignette(Light c, double k) {
		vignette = stronger(vignette, c, k);
	}

	/** Lays a colour over the whole picture. */
	public void flash(Light c, double k) {
		flash = stronger(flash, c, k);
	}

	/** Lays a colour over what the player holds. */
	public void hand(Light c, double k) {
		hand = stronger(hand, c, k);
	}

	/** Light that runs over what the player holds. */
	public void shine(Light c, double k) {
		shine = stronger(shine, c, k);
	}

	private Light stronger(Light old, Light c, double k) {
		return frame.own() && k > old.a() ? c.fade(k) : old;
	}

	public void grey(double k) {
		grey = more(grey, k);
	}

	/** Draws the picture outwards from its middle. */
	public void speed(double k) {
		speed = more(speed, k * .5);
	}

	/** Bands and jumps like a tape running back. */
	public void rewind(double k) {
		rewind = more(rewind, k * .45);
	}

	public void veins(double k) {
		veins = more(veins, k);
	}

	public void ice(double k) {
		ice = more(ice, k);
	}

	/** Splits the colours towards the edges: .01 slightly, .03 strongly. */
	public void chroma(double k) {
		chroma = more(chroma, k * .4);
	}

	/** Lets the picture swim as under water. */
	public void slow(double k) {
		slow = more(slow, k * .6);
	}

	/** Says that the player is being carried along quickly; with 흔들림 제거 the edges of the picture close in meanwhile. */
	public void rush() {
		rushing |= frame.own();
	}

	/** Darkens the picture with 흔들림 제거 only, to hide a jump of the view that would otherwise be a movement. */
	public void cut(double k) {
		cut = more(cut, k);
	}

	private double more(double old, double k) {
		return frame.own() ? Math.max(old, k) : old;
	}

	/** Puts in what depends on 흔들림 제거. */
	void settle(boolean calm) {
		if (calm && cut > flash.a()) {
			flash = CUT.fade(cut);
		}
	}
}
