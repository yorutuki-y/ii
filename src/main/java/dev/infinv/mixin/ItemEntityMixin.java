package dev.infinv.mixin;

import dev.infinv.InfinityHolder;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** 拾ったアイテムは普通にインベントリへ入れ、入りきらない分を無限インベントリへ送る。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Shadow
	private int pickupDelay;
	@Shadow
	private UUID owner;

	@Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
	private void infinv$pickup(PlayerEntity player, CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!(player instanceof ServerPlayerEntity serverPlayer)) return;
		if (self.isRemoved() || pickupDelay != 0 || player.isCreative() || player.isSpectator()) return;
		if (owner != null && !owner.equals(player.getUuid())) return;
		ItemStack stack = self.getStack();
		if (stack.isEmpty()) return;

		Item item = stack.getItem();
		int count = stack.getCount();
		ItemStack rest = stack.copy();
		player.getInventory().insertStack(rest);
		((InfinityHolder) serverPlayer).infinv$getData().add(rest);

		player.sendPickup(self, count);
		player.increaseStat(Stats.PICKED_UP.getOrCreateStat(item), count);
		player.triggerItemPickedUpByEntityCriteria(self);
		self.discard();
		ci.cancel();
	}
}
