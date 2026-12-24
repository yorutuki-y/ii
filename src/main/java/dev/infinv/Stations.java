package dev.infinv;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.BlastFurnaceScreenHandler;
import net.minecraft.screen.CartographyTableScreenHandler;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.FurnaceScreenHandler;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.GrindstoneScreenHandler;
import net.minecraft.screen.LoomScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.SmithingScreenHandler;
import net.minecraft.screen.SmokerScreenHandler;
import net.minecraft.screen.StonecutterScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * ブロックなしで設備の画面を開く。
 * canUse は「そこに本物のブロックがあるか」を調べるので、常に true に差し替える。
 */
public final class Stations {
	private Stations() {
	}

	public static void open(ServerPlayerEntity player, Station station) {
		InfinityData data = ((InfinityHolder) player).infinv$getData();
		if (!data.has(station)) return;
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
				(syncId, inventory, p) -> create(station, data, syncId, inventory, p),
				Text.translatable("station.infinv." + station.id)));
	}

	private static ScreenHandler create(Station station, InfinityData data, int syncId,
			PlayerInventory inv, PlayerEntity player) {
		// EMPTY を渡すと閉じたときに中身が返らないので、必ず実際の位置を渡す
		ScreenHandlerContext context = ScreenHandlerContext.create(player.getWorld(), player.getBlockPos());
		return switch (station) {
			case CRAFTING -> new CraftingScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case FURNACE -> new FurnaceScreenHandler(syncId, inv, data.furnace, data.furnace.properties);
			case BLAST_FURNACE -> new BlastFurnaceScreenHandler(syncId, inv, data.blastFurnace, data.blastFurnace.properties);
			case SMOKER -> new SmokerScreenHandler(syncId, inv, data.smoker, data.smoker.properties);
			case ANVIL -> new AnvilScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case SMITHING -> new SmithingScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case STONECUTTER -> new StonecutterScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case GRINDSTONE -> new GrindstoneScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case LOOM -> new LoomScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case CARTOGRAPHY -> new CartographyTableScreenHandler(syncId, inv, context) {
				@Override
				public boolean canUse(PlayerEntity p) {
					return true;
				}
			};
			case ENDER_CHEST -> GenericContainerScreenHandler.createGeneric9x3(syncId, inv, player.getEnderChestInventory());
		};
	}
}
