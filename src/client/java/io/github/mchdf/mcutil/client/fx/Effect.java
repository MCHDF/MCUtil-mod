package io.github.mchdf.mcutil.client.fx;

/**
 * Something that plays in the world for a while. {@link Effects#start} begins it; it ends when {@link #step} says so,
 * when it throws, or when the player leaves. Its sparks and waves burn out by themselves afterwards.
 */
public interface Effect {
	/**
	 * Moves on by {@code dt} seconds, never more than a thirtieth. {@code scene.t} already counts them.
	 *
	 * @return whether it goes on
	 */
	boolean step(Scene scene, double dt);

	/** Everything there is to see at this moment, once a picture. Things that move belong into {@link #step}. */
	void draw(Scene scene, Draw d, Post post);
}
