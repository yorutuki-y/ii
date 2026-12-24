package dev.infinv.mixin.client;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
	@Accessor("x")
	int infinv$x();

	@Accessor("y")
	int infinv$y();

	@Accessor("backgroundWidth")
	int infinv$width();

	@Accessor("focusedSlot")
	Slot infinv$focusedSlot();
}
