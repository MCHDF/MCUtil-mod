package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Draws the pixel art of the dungeon's screens into PNG files without starting the game, in a second or two:
 * {@code tools/preview <scene> out.png --at 0,0.5,1}. Scenes come from classes in this package whose name ends in
 * {@code Scenes} and that have a {@code static void add(Preview preview)}.
 */
public final class Preview {
	/** One picture at {@code t} seconds. */
	public interface Scene {
		void draw(Pixels on, double t);
	}

	private record Entry(int width, int height, Scene scene) {
	}

	private final Map<String, Entry> scenes = new TreeMap<>();

	public void scene(String name, int width, int height, Scene scene) {
		scenes.put(name, new Entry(width, height, scene));
	}

	public static void main(String[] args) throws Exception {
		System.setProperty("java.awt.headless", "true");
		Map<String, String> options = new TreeMap<>();
		List<String> plain = new ArrayList<>();
		for (int i = 0; i < args.length; i++) {
			if (args[i].startsWith("--")) {
				options.put(args[i].substring(2), args[++i]);
			} else {
				plain.add(args[i]);
			}
		}
		resources(Path.of(options.get("root")), options.get("assets"));
		Preview preview = new Preview();
		String folder = Preview.class.getPackageName().replace('.', '/');
		File[] classes = new File(Preview.class.getClassLoader().getResource(folder).toURI()).listFiles();
		for (File file : classes) {
			if (file.getName().endsWith("Scenes.class")) {
				Class.forName(Preview.class.getPackageName() + "." + file.getName().replace(".class", ""))
						.getMethod("add", Preview.class).invoke(null, preview);
			}
		}
		if (plain.size() < 2) {
			preview.scenes.forEach((name, entry) -> System.out.println(name + " " + entry.width + "x" + entry.height));
			return;
		}
		preview.write(plain.get(0), new File(plain.get(1)), options);
	}

	private static void resources(Path root, String jars) {
		Images.open(path -> {
			String[] parts = path.split(":");
			Path own = root.resolve("src/main/resources/assets/" + parts[0] + "/" + parts[1]);
			if (Files.exists(own)) {
				return Files.newInputStream(own);
			}
			for (String jar : jars.split(File.pathSeparator)) {
				try (ZipFile zip = new ZipFile(jar)) {
					ZipEntry entry = zip.getEntry("assets/" + parts[0] + "/" + parts[1]);
					if (entry != null) {
						return new ByteArrayInputStream(zip.getInputStream(entry).readAllBytes());
					}
				}
			}
			throw new FileNotFoundException(path);
		}, Preview::decode);
	}

	private static Image decode(InputStream in) throws IOException {
		BufferedImage image = ImageIO.read(in);
		int w = image.getWidth();
		int h = image.getHeight();
		int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
		if (image.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY) {
			// Java takes grey pictures for linear light and brightens them; the game does not.
			int white = (1 << image.getColorModel().getComponentSize(0)) - 1;
			for (int i = 0; i < argb.length; i++) {
				argb[i] = argb[i] & 0xFF000000 | image.getRaster().getSample(i % w, i / w, 0) * 255 / white * 0x010101;
			}
		}
		return new Image(w, h, argb);
	}

	private void write(String name, File file, Map<String, String> options) throws IOException {
		List<Double> times = new ArrayList<>();
		if (options.containsKey("every")) {
			double every = Double.parseDouble(options.get("every"));
			for (double t = 0; t <= Double.parseDouble(options.get("for")) + 1e-9; t += every) {
				times.add(t);
			}
		} else {
			Arrays.stream(options.getOrDefault("at", "0").split(",")).map(Double::valueOf).forEach(times::add);
		}
		int scale = Integer.parseInt(options.getOrDefault("scale", "3"));
		int back = (int) (0xFF000000L | Long.parseLong(options.getOrDefault("back", "3C4A42"), 16));
		List<Entry> found = scenes.entrySet().stream().filter(entry -> entry.getKey().matches(name.replace("*", ".*")))
				.map(Map.Entry::getValue).toList();
		if (found.isEmpty()) {
			throw new IllegalArgumentException("no scene " + name + "; there are " + scenes.keySet());
		}
		int gap = times.size() > 1 || found.size() > 1 ? 4 : 0;
		int widest = found.stream().mapToInt(Entry::width).max().orElseThrow() + gap;
		int columns = times.size() > 1 ? Math.min(times.size(), Math.max(1, Integer.parseInt(options.getOrDefault("columns", "" + Math.max(1, 640 / widest))))) : 1;
		List<Pixels> pictures = new ArrayList<>();
		for (Entry entry : found) {
			for (double t : times) {
				Pixels pixels = new Pixels(entry.width, entry.height);
				pixels.fill(0, 0, entry.width, entry.height, back);
				Pixels drawn = new Pixels(entry.width, entry.height);
				entry.scene.draw(drawn, t);
				pixels.draw(drawn, 0, 0);
				if (times.size() > 1) {
					pixels.text(PixelFont.SMALL, "%.2f".formatted(t), 1, 9, 0xFFFFFFFF);
				}
				pictures.add(pixels);
			}
		}
		if (found.size() > 1 && times.size() == 1) {
			columns = Math.max(1, 640 / widest);
		}
		int rowsHeight = 0;
		int[] tops = new int[pictures.size()];
		for (int i = 0; i < pictures.size(); i += columns) {
			int high = 0;
			for (int j = i; j < Math.min(pictures.size(), i + columns); j++) {
				tops[j] = rowsHeight;
				high = Math.max(high, pictures.get(j).height);
			}
			rowsHeight += high + gap;
		}
		BufferedImage out = new BufferedImage((widest * Math.min(columns, pictures.size())) * scale, rowsHeight * scale, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < pictures.size(); i++) {
			Pixels pixels = pictures.get(i);
			for (int y = 0; y < pixels.height * scale; y++) {
				for (int x = 0; x < pixels.width * scale; x++) {
					out.setRGB(i % columns * widest * scale + x, tops[i] * scale + y, pixels.argb[y / scale * pixels.width + x / scale]);
				}
			}
		}
		ImageIO.write(out, "png", file);
		System.out.println(file + " " + out.getWidth() + "x" + out.getHeight() + ", " + pictures.size() + " pictures");
	}
}
