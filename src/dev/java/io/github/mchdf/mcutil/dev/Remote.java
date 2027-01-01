package io.github.mchdf.mcutil.dev;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * Lets a script play the game: {@code tools/play} sends one command per line to a port on this machine only. It is
 * part of the development run, never of the mod's jar. See {@link #run} for the commands.
 */
public final class Remote implements ClientModInitializer {
	private static final Gson GSON = new Gson();
	private final Minecraft client = Minecraft.getInstance();
	private Path shots = Path.of("shots");
	private volatile long idleSince = System.nanoTime();
	/** A command is being carried out, such as a long film. */
	private volatile boolean busy;

	@Override
	public void onInitializeClient() {
		Integer port = Integer.getInteger("mcutil.dev.port");
		if (port == null) {
			return;
		}
		if (System.getProperty("mcutil.dev.graphics", "").equals("mac")) {
			graphicsOfMac();
		}
		Relics.init();
		PluginSounds.init();
		Ears.init();
		shots = Path.of(System.getProperty("mcutil.dev.shots", "shots"));
		Thread thread = new Thread(() -> listen(port), "mcutil-remote");
		thread.setDaemon(true);
		thread.start();
		long idle = TimeUnit.SECONDS.toNanos(Integer.getInteger("mcutil.dev.idle", 300));
		ClientTickEvents.END_CLIENT_TICK.register(tick -> {
			client.options.pauseOnLostFocus = false;
			if (!busy && System.nanoTime() - idleSince > idle) {
				MCUtil.LOGGER.info("Nobody has sent a command for a while, closing");
				client.stop();
			}
		});
	}

	/** Leaves out what came after OpenGL 4.1, before the game looks for it. */
	private static void graphicsOfMac() {
		try {
			Class<?> device = Class.forName("com.mojang.renderpearl.backend.opengl.GlDevice");
			for (String feature : List.of("ARB_vertex_attrib_binding", "ARB_direct_state_access", "ARB_buffer_storage", "ARB_base_instance",
					"ARB_multi_draw_indirect", "ARB_shader_draw_parameters", "ARB_debug_output", "KHR_debug")) {
				Field use = device.getDeclaredField("USE_GL_" + feature);
				use.setAccessible(true);
				use.setBoolean(null, false);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void listen(int port) {
		try (ServerSocket server = new ServerSocket(port, 4, InetAddress.getLoopbackAddress())) {
			while (true) {
				try (Socket socket = server.accept();
						BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
						PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
					for (String line = in.readLine(); line != null; line = in.readLine()) {
						if (line.isBlank() || line.startsWith("#")) {
							continue;
						}
						busy = true;
						String answer;
						try {
							String[] words = line.strip().split(" ", 2);
							answer = run(words[0], words.length > 1 ? words[1] : "");
						} catch (Exception e) {
							MCUtil.LOGGER.warn("Remote command failed: {}", line, e);
							answer = "FAILED " + e;
						}
						idleSince = System.nanoTime();
						busy = false;
						out.println(line.length() > 60 ? line.substring(0, 60) + "…" : line);
						out.println("  -> " + answer);
					}
				} catch (IOException e) {
					MCUtil.LOGGER.warn("Remote connection failed", e);
				}
			}
		} catch (IOException e) {
			MCUtil.LOGGER.error("No remote control", e);
		}
	}

	/**
	 * <pre>
	 * world                     open a new flat world, day, no mobs, creative
	 * connect host:port         join a server
	 * cmd summon zombie ~ ~ ~3  run a command as the player (in the own world: as the server, at the player)
	 * send Hud {"slots":[]}     take in a message as if the plugin had sent it
	 * state [Hud]               the messages the mod remembers, or the one of this type
	 * relic chain_hook release look
	 *                           tell the plugin what the player does with their relic, see Relics
	 * relicfx                   the relic effects the plugin has sent since the last time
	 * wait 500                  milliseconds
	 * key e | down w | up w     press a key by its name in InputConstants (KEY_E), or hold and let go
	 * click 100 40 [right]      click at GUI pixels
	 * move 100 40               move the mouse to GUI pixels
	 * press left | release left mouse buttons where the mouse is
	 * scroll -1                 turn the mouse wheel where the mouse is, towards the player if below 0
	 * look 90 10                turn to yaw and pitch
	 * view 1                    0 first person, 1 from behind, 2 from the front
	 * scale 3                   GUI scale
	 * size 854 480              size of the window in pixels
	 * calm true                 흔들림 제거
	 * volume 1 [MUSIC]          the main volume, which tools/play starts at 0, or that of a SoundSource; MCUTIL_SOUND has it recorded
	 * heard                     every sound played since the last time: when, which, how loud, how high, where, and how it changed
	 * hide true                 hide the HUD (F1)
	 * shot name                 save the screen as name.png
	 * film name 2 12            2 seconds at 12 pictures a second, as name-000.png ...; the HUD clock keeps step, and if they were
	 *                           slowed down before (cmd tick rate 5) the game's ticks do too
	 * film name 9 20 360 -40    the same while looking once all round, up to -40 half way
	 * freeze 1.5 | thaw         stop the HUD clock; with a number, after moving it on by so many seconds
	 * call a.b.Class#method     call a static method without parameters (your own test helpers in src/dev)
	 * call a.b.Class#method x   the same with the rest of the line as its one String
	 * quit
	 * </pre>
	 */
	private String run(String verb, String rest) throws Exception {
		String[] words = rest.isEmpty() ? new String[0] : rest.split(" ");
		switch (verb) {
			case "world" -> {
				on(this::openWorld);
				until(() -> client.player != null && client.level != null && client.gui.screen() == null, 90);
				for (String command : new String[] {"time set noon", "gamerule advance_time false", "gamerule advance_weather false",
						"gamerule spawn_mobs false", "gamerule send_command_feedback false", "weather clear"}) {
					command(command);
				}
				Thread.sleep(1500);
				return "in world";
			}
			case "connect" -> {
				on(() -> ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(rest),
						new ServerData("dev", rest, ServerData.Type.OTHER), false, null));
				until(() -> client.player != null && client.level != null && client.gui.screen() == null, 90);
				return "joined";
			}
			case "cmd" -> command(rest);
			case "send" -> {
				String[] parts = rest.split(" ", 2);
				Wire.Message message = Wire.read((parts[0] + '\n' + (parts.length > 1 ? parts[1] : "{}")).getBytes(StandardCharsets.UTF_8));
				if (message == null) {
					return "FAILED not a message";
				}
				on(() -> Session.accept(message));
				return GSON.toJson(message).length() + " characters";
			}
			case "state" -> {
				StringBuilder out = new StringBuilder();
				for (Wire.Message message : get(Session::all)) {
					if (rest.isEmpty() || message.getClass().getSimpleName().equals(rest)) {
						out.append(message.getClass().getSimpleName()).append(' ').append(GSON.toJson(message)).append("\n     ");
					}
				}
				return out.isEmpty() ? "nothing" : out.toString().strip();
			}
			case "relic" -> on(() -> Relics.use(words));
			case "relicfx" -> {
				return get(Relics::heard);
			}
			case "wait" -> Thread.sleep(Long.parseLong(rest));
			case "key" -> {
				key(rest, 1);
				Thread.sleep(80);
				key(rest, 0);
			}
			case "down" -> key(rest, 1);
			case "up" -> key(rest, 0);
			case "move" -> move(Double.parseDouble(words[0]), Double.parseDouble(words[1]));
			case "click" -> {
				move(Double.parseDouble(words[0]), Double.parseDouble(words[1]));
				Thread.sleep(60);
				button(words.length > 2 ? words[2] : "left", 1);
				Thread.sleep(80);
				button(words.length > 2 ? words[2] : "left", 0);
			}
			case "press" -> button(rest, 1);
			case "release" -> button(rest, 0);
			case "scroll" -> on(() -> client.mouseHandler.onScroll(client.getWindow().handle(), 0, Double.parseDouble(rest)));
			case "look" -> on(() -> look(Float.parseFloat(words[0]), Float.parseFloat(words[1])));
			case "view" -> on(() -> client.options.setCameraType(net.minecraft.client.CameraType.values()[Integer.parseInt(rest)]));
			case "scale" -> on(() -> {
				client.options.guiScale().set(Integer.parseInt(rest));
				client.resizeGui();
			});
			case "size" -> on(() -> client.getWindow().setWindowed(Integer.parseInt(words[0]), Integer.parseInt(words[1])));
			case "calm" -> on(() -> io.github.mchdf.mcutil.client.Settings.calmOption().set(Boolean.parseBoolean(rest)));
			case "volume" -> on(() -> client.options.getSoundSourceOptionInstance(words.length > 1 ? SoundSource.valueOf(words[1]) : SoundSource.MASTER)
					.set(Double.parseDouble(words[0])));
			case "heard" -> {
				return get(Ears::heard);
			}
			case "hide" -> on(() -> {
				if (client.gui.hud.isHidden() != Boolean.parseBoolean(rest)) {
					client.gui.hud.toggle();
				}
			});
			case "shot" -> {
				Thread.sleep(120);
				return shot(rest);
			}
			case "film" -> {
				double seconds = Double.parseDouble(words[1]);
				int rate = Integer.parseInt(words[2]);
				double start = get(Hud::now);
				double[] at = {start};
				// Whether the game has looked at the clock, and so drawn a picture, since it was last moved on.
				boolean[] seen = {false};
				float turn = words.length > 3 ? Float.parseFloat(words[3]) : 0;
				float up = words.length > 4 ? Float.parseFloat(words[4]) : 0;
				float yaw = client.player == null ? 0 : client.player.getYRot();
				float pitch = client.player == null ? 0 : client.player.getXRot();
				on(() -> Hud.clock(() -> {
					seen[0] = true;
					return at[0];
				}));
				int count = (int) Math.round(seconds * rate);
				boolean slowed = client.level != null && client.level.tickRateManager().tickrate() < 20;
				long second = System.nanoTime();
				List<CompletableFuture<Path>> pictures = new ArrayList<>();
				for (int i = 0; i <= count; i++) {
					int number = i;
					while (!get(() -> {
						if (!seen[0]) {
							return false;
						}
						if (number > 0) {
							pictures.add(picture(words[0] + "-%03d".formatted(number - 1)));
						}
						at[0] = start + (double) number / rate;
						if (turn != 0) {
							float k = (float) number / count;
							look(yaw + turn * k, pitch + (up - pitch) * (float) (.5 - .5 * Math.cos(k * 2 * Math.PI)));
						}
						seen[0] = false;
						return true;
					})) {
						Thread.onSpinWait();
					}
					if (i > 6) {
						pictures.get(i - 7).get(20, TimeUnit.SECONDS);
					}
					if (slowed && i > 0 && i % rate == 0) {
						double took = (System.nanoTime() - second) / 1e9;
						second = System.nanoTime();
						command("tick rate %.1f".formatted(Math.clamp(20 / took, 1, 20)));
					}
				}
				for (CompletableFuture<Path> picture : pictures) {
					picture.get(20, TimeUnit.SECONDS);
				}
				thaw(start + seconds);
				return count + " pictures";
			}
			case "freeze" -> {
				double at = get(Hud::now) + (rest.isEmpty() ? 0 : Double.parseDouble(rest));
				on(() -> Hud.clock(() -> at));
			}
			case "thaw" -> thaw(get(Hud::now));
			case "call" -> {
				String[] call = rest.split(" ", 2);
				String[] parts = call[0].split("#");
				Object[] said = call.length < 2 ? new Object[0] : new Object[] {call[1]};
				var method = Class.forName(parts[0]).getDeclaredMethod(parts[1], said.length == 0 ? new Class<?>[0] : new Class<?>[] {String.class});
				method.setAccessible(true);
				return String.valueOf(get(() -> {
					try {
						return method.invoke(null, said);
					} catch (ReflectiveOperationException e) {
						throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
					}
				}));
			}
			case "quit" -> client.execute(client::stop);
			default -> {
				return "FAILED no such command";
			}
		}
		return "ok";
	}

	private void look(float yaw, float pitch) {
		client.player.setYRot(yaw);
		client.player.setXRot(pitch);
		client.player.yRotO = yaw;
		client.player.xRotO = pitch;
	}

	private void thaw(double from) {
		double began = Util.getNanos() / 1e9;
		on(() -> Hud.clock(() -> from + Util.getNanos() / 1e9 - began));
	}

	private void openWorld() {
		String name = "dev-" + System.currentTimeMillis();
		client.createWorldOpenFlows().createFreshLevel(name,
				new LevelSettings(name, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
				new WorldOptions(1, false, false),
				registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
				new TitleScreen());
	}

	private void command(String command) throws Exception {
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null) {
			on(() -> client.player.connection.sendCommand(command));
			return;
		}
		var id = client.player.getUUID();
		server.submit(() -> {
			var player = server.getPlayerList().getPlayer(id);
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(player)
					.withPosition(player.position()).withRotation(player.getRotationVector()).withLevel(player.level()), command);
		}).get(20, TimeUnit.SECONDS);
	}

	private void key(String name, int action) throws ReflectiveOperationException {
		int code = com.mojang.blaze3d.platform.InputConstants.class.getField("KEY_" + name.toUpperCase(java.util.Locale.ROOT)).getInt(null);
		on(() -> client.keyboardHandler.keyPress(client.getWindow().handle(), action,
				new KeyEvent(code, SDLKeyboard.SDL_GetKeyFromScancode(code, (short) 0, false), 0)));
	}

	private void move(double x, double y) {
		on(() -> {
			double scale = (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
			client.mouseHandler.setIgnoreFirstMove();
			client.mouseHandler.onMove(client.getWindow().handle(), x * scale, y * scale, 0, 0);
		});
	}

	private void button(String name, int action) {
		int button = switch (name) {
			case "right" -> com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
			case "middle" -> com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE;
			default -> com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
		};
		on(() -> client.mouseHandler.onButton(client.getWindow().handle(), new MouseButtonInfo(button, 0), action));
	}

	private String shot(String name) throws Exception {
		return get(() -> picture(name)).get(20, TimeUnit.SECONDS).toString();
	}

	/** Saves what the game has drawn last; on the client's thread. */
	private CompletableFuture<Path> picture(String name) {
		CompletableFuture<NativeImage> taken = new CompletableFuture<>();
		Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), taken::complete);
		return taken.thenApplyAsync(image -> {
			Path file = shots.resolve(name + ".png").toAbsolutePath();
			try (image) {
				Files.createDirectories(shots);
				image.writeToFile(file);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			return file;
		}, Util.ioPool());
	}

	private void on(Runnable task) {
		get(() -> {
			task.run();
			return Optional.empty();
		});
	}

	private <T> T get(Supplier<T> task) {
		return client.submit(task).orTimeout(60, TimeUnit.SECONDS).join();
	}

	private void until(BooleanSupplier done, int seconds) throws InterruptedException {
		for (int i = 0; i < seconds * 10; i++) {
			if (get(done::getAsBoolean)) {
				return;
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("not after " + seconds + " s");
	}
}
