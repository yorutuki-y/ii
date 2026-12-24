package dev.infinv.mixin;

import dev.infinv.InfinityData;
import dev.infinv.InfinityHolder;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin implements InfinityHolder {
	@Unique
	private InfinityData infinv$data = new InfinityData();

	@Override
	public InfinityData infinv$getData() {
		return infinv$data;
	}

	@Override
	public void infinv$setData(InfinityData data) {
		infinv$data = data;
	}

	@Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
	private void infinv$write(NbtCompound nbt, CallbackInfo ci) {
		nbt.put("InfiniteInventory", infinv$data.write());
	}

	@Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
	private void infinv$read(NbtCompound nbt, CallbackInfo ci) {
		InfinityData data = new InfinityData();
		data.read(nbt.getCompound("InfiniteInventory"));
		infinv$data = data;
	}
}
