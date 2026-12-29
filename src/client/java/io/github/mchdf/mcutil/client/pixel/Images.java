package io.github.mchdf.mcutil.client.pixel;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pictures by resource path, such as {@code "mcutil:textures/shop/stall.png"} or
 * {@code "minecraft:textures/entity/slime/slime.png"}. They are read once and kept until resources are reloaded.
 * How to read is set from outside, so the drawing code also runs without the game (see {@code Preview}). Any thread
 * may ask for them.
 */
public final class Images {
	/** Opens a resource. */
	public interface Opener {
		InputStream open(String path) throws IOException;
	}

	/** Turns a PNG into an {@link Image}. */
	public interface Decoder {
		Image decode(InputStream in) throws IOException;
	}

	private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();
	private static final Image MISSING = new Image(2, 2, new int[] {0xFFFF00FF, 0xFF000000, 0xFF000000, 0xFFFF00FF});
	private static Opener opener;
	private static Decoder decoder;

	private Images() {
	}

	public static void open(Opener opener, Decoder decoder) {
		Images.opener = opener;
		Images.decoder = decoder;
	}

	/** The picture, or a small magenta checker if it cannot be read. */
	public static Image get(String path) {
		return CACHE.computeIfAbsent(path, key -> {
			try (InputStream in = opener.open(key)) {
				return decoder.decode(in);
			} catch (IOException | RuntimeException e) {
				System.getLogger("mcutil").log(System.Logger.Level.WARNING, "No picture " + key, e);
				return MISSING;
			}
		});
	}

	/** Any other resource, for whoever reads it themselves. */
	public static InputStream stream(String path) throws IOException {
		return opener.open(path);
	}

	/** Forgets every picture, because the resources changed. */
	public static void forget() {
		CACHE.clear();
	}
}
