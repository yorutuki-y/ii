package dev.infinv.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** パネルの位置のずれ(標準位置からの差分)。ゲームを再起動しても覚えておく。 */
public final class PanelPosition {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("infinv-panel.txt");
	private static boolean loaded;

	public static int offsetX;
	public static int offsetY;

	private PanelPosition() {
	}

	public static void loadOnce() {
		if (loaded) return;
		loaded = true;
		try {
			if (Files.exists(FILE)) {
				String[] parts = Files.readString(FILE, StandardCharsets.UTF_8).trim().split(",", 2);
				offsetX = Integer.parseInt(parts[0].trim());
				offsetY = Integer.parseInt(parts[1].trim());
			}
		} catch (IOException | NumberFormatException | ArrayIndexOutOfBoundsException ignored) {
			offsetX = 0;
			offsetY = 0;
		}
	}

	public static void save(int offsetX, int offsetY) {
		PanelPosition.offsetX = offsetX;
		PanelPosition.offsetY = offsetY;
		try {
			Files.writeString(FILE, offsetX + "," + offsetY, StandardCharsets.UTF_8);
		} catch (IOException ignored) {
			// 保存できなくても、今回のプレイ中は位置を覚えたまま続行する
		}
	}
}
