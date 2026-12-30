package io.github.mchdf.mcutil.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.mchdf.mcutil.MCUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;

/** The mod's own settings, kept in {@code config/mcutil.json}. */
public final class Settings {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mcutil.json");

	private static class Values {
		boolean calm;
	}

	private static Values values = new Values();

	/** 흔들림 제거, as a row of the accessibility options. */
	private static final OptionInstance<Boolean> CALM = OptionInstance.createBoolean("options.mcutil.calm",
			OptionInstance.cachedConstantTooltip(Component.translatable("options.mcutil.calm.tooltip")), false, value -> {
				values.calm = value;
				save();
			});

	private Settings() {
	}

	/** 흔들림 제거: nothing may shake, tilt or widen the view. Light, sparks and distortion stay. */
	public static boolean calm() {
		return values.calm;
	}

	public static OptionInstance<Boolean> calmOption() {
		return CALM;
	}

	static void load() {
		try {
			if (Files.exists(FILE)) {
				Values read = GSON.fromJson(Files.readString(FILE), Values.class);
				values = read == null ? values : read;
			}
		} catch (IOException | JsonParseException e) {
			MCUtil.LOGGER.warn("Could not read {}", FILE, e);
		}
		boolean calm = values.calm;
		CALM.set(calm);
	}

	private static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(values));
		} catch (IOException e) {
			MCUtil.LOGGER.warn("Could not write {}", FILE, e);
		}
	}
}
