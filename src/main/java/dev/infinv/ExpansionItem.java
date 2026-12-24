package dev.infinv;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** 右クリックで使うと、対応する設備がずっと使えるようになる。 */
public final class ExpansionItem extends Item {
	private final Station station;

	public ExpansionItem(Station station, Settings settings) {
		super(settings);
		this.station = station;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (!(user instanceof ServerPlayerEntity player)) {
			return TypedActionResult.success(stack);
		}
		InfinityData data = ((InfinityHolder) player).infinv$getData();
		Text name = Text.translatable("station.infinv." + station.id);
		if (data.has(station)) {
			player.sendMessage(Text.translatable("message.infinv.already", name), true);
			return TypedActionResult.fail(stack);
		}
		data.unlock(station);
		if (!player.getAbilities().creativeMode) stack.decrement(1);
		player.sendMessage(Text.translatable("message.infinv.unlocked", name), true);
		world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.7f, 1.4f);
		return TypedActionResult.consume(stack);
	}
}
