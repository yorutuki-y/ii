package dev.infinv.client;

import dev.infinv.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

public final class InfInvClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientStore.register();
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			ClientStore.clear();
			client.execute(() -> ClientStore.send(Net.REQUEST_SYNC));
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (client.player == null || client.player.isCreative() || client.player.isSpectator()) return;
			if (screen instanceof HandledScreen<?> handled && !(screen instanceof CreativeInventoryScreen)) {
				InfinityPanel.attach(client, handled);
			}
		});
	}
}
