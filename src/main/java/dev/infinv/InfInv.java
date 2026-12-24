package dev.infinv;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class InfInv implements ModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("infinv");

	@Override
	public void onInitialize() {
		for (Station station : Station.values()) {
			Item item = Registry.register(Registries.ITEM, new Identifier("infinv", station.id + "_expansion"),
					new ExpansionItem(station, new Item.Settings().maxCount(1)));
			ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(item));
		}

		Net.registerServer();

		// 死亡して復活しても中身を引き継ぐ
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
				((InfinityHolder) newPlayer).infinv$setData(((InfinityHolder) oldPlayer).infinv$getData()));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				InfinityData data = ((InfinityHolder) player).infinv$getData();
				data.tick(player);
				Net.flush(player, data);
			}
		});

		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> VirtualFurnace.clearFuelCache());
	}
}
