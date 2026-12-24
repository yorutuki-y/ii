package dev.infinv;

import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.RecipeType;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

import java.util.Map;
import java.util.Optional;

/** ブロックを置かずに動くかまど。スロットは 0=材料 1=燃料 2=完成品。 */
public final class VirtualFurnace extends SimpleInventory {
	private static Map<Item, Integer> fuelTimes;

	private final RecipeType<? extends AbstractCookingRecipe> type;
	private final int fuelDivisor;
	private int burnTime;
	private int fuelTime;
	private int cookTime;
	private int cookTimeTotal;
	private float experience;

	public final PropertyDelegate properties = new PropertyDelegate() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> burnTime;
				case 1 -> fuelTime;
				case 2 -> cookTime;
				case 3 -> cookTimeTotal;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			switch (index) {
				case 0 -> burnTime = value;
				case 1 -> fuelTime = value;
				case 2 -> cookTime = value;
				case 3 -> cookTimeTotal = value;
				default -> {
				}
			}
		}

		@Override
		public int size() {
			return 4;
		}
	};

	public VirtualFurnace(RecipeType<? extends AbstractCookingRecipe> type, int fuelDivisor) {
		super(3);
		this.type = type;
		this.fuelDivisor = fuelDivisor;
	}

	public static void clearFuelCache() {
		fuelTimes = null;
	}

	private int fuelTimeOf(ItemStack fuel) {
		if (fuel.isEmpty()) return 0;
		if (fuelTimes == null) fuelTimes = AbstractFurnaceBlockEntity.createFuelTimeMap();
		return fuelTimes.getOrDefault(fuel.getItem(), 0) / fuelDivisor;
	}

	@SuppressWarnings("unchecked")
	private Optional<AbstractCookingRecipe> findRecipe(World world) {
		if (getStack(0).isEmpty()) return Optional.empty();
		return world.getRecipeManager().getFirstMatch((RecipeType<AbstractCookingRecipe>) type, this, world);
	}

	public void tick(ServerPlayerEntity player) {
		if (burnTime == 0 && cookTime == 0 && (getStack(0).isEmpty() || getStack(1).isEmpty())) return;
		World world = player.getWorld();
		if (burnTime > 0) burnTime--;

		AbstractCookingRecipe recipe = findRecipe(world).orElse(null);
		ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.getOutput(world.getRegistryManager());
		ItemStack output = getStack(2);
		boolean canCook = !result.isEmpty() && (output.isEmpty()
				|| (ItemStack.canCombine(output, result) && output.getCount() + result.getCount() <= output.getMaxCount()));

		if (burnTime == 0 && canCook) {
			ItemStack fuel = getStack(1);
			int time = fuelTimeOf(fuel);
			if (time > 0) {
				burnTime = time;
				fuelTime = time;
				Item used = fuel.getItem();
				fuel.decrement(1);
				if (fuel.isEmpty()) {
					Item remainder = used.getRecipeRemainder();
					setStack(1, remainder == null ? ItemStack.EMPTY : new ItemStack(remainder));
				}
			}
		}

		if (burnTime > 0 && canCook) {
			cookTimeTotal = recipe.getCookTime();
			if (++cookTime >= cookTimeTotal) {
				cookTime = 0;
				if (getStack(0).isOf(Items.WET_SPONGE) && getStack(1).isOf(Items.BUCKET)) {
					setStack(1, new ItemStack(Items.WATER_BUCKET));
				}
				if (output.isEmpty()) {
					setStack(2, result.copy());
				} else {
					output.increment(result.getCount());
				}
				getStack(0).decrement(1);
				experience += recipe.getExperience();
				int whole = (int) experience;
				if (whole > 0) {
					player.addExperience(whole);
					experience -= whole;
				}
			}
		} else if (!canCook) {
			cookTime = 0;
		} else {
			cookTime = Math.max(0, cookTime - 2);
		}
	}

	public NbtCompound write() {
		NbtCompound nbt = new NbtCompound();
		for (int i = 0; i < size(); i++) {
			nbt.put("slot" + i, getStack(i).writeNbt(new NbtCompound()));
		}
		nbt.putInt("burn", burnTime);
		nbt.putInt("fuel", fuelTime);
		nbt.putInt("cook", cookTime);
		nbt.putInt("cook_total", cookTimeTotal);
		nbt.putFloat("xp", experience);
		return nbt;
	}

	public void read(NbtCompound nbt) {
		for (int i = 0; i < size(); i++) {
			setStack(i, ItemStack.fromNbt(nbt.getCompound("slot" + i)));
		}
		burnTime = nbt.getInt("burn");
		fuelTime = nbt.getInt("fuel");
		cookTime = nbt.getInt("cook");
		cookTimeTotal = nbt.getInt("cook_total");
		experience = nbt.getFloat("xp");
	}
}
