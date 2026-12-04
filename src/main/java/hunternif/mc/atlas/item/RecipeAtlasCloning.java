package hunternif.mc.atlas.item;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.ItemCraftedEvent;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

public class RecipeAtlasCloning implements IRecipe {
	@Override
	public boolean matches(InventoryCrafting inv, World world) {
		return getCraftingResult(inv) != null;
	}

	@Override
	public ItemStack getCraftingResult(InventoryCrafting inv) {
		ItemStack source = findSource(inv);
		if (source == null) return null;

		ItemEmptyAtlas blank = null;
		int copies = 0;
		for (int slot = 0; slot < inv.getSizeInventory(); slot++) {
			ItemStack stack = inv.getStackInSlot(slot);
			if (stack == null || stack == source) continue;
			if (!(stack.getItem() instanceof ItemEmptyAtlas) || (blank != null && stack.getItem() != blank)) return null;
			blank = (ItemEmptyAtlas) stack.getItem();
			copies++;
		}
		if (blank == null) return null;

		ItemAtlas target = blank.getFilledItem();
		ItemStack result = new ItemStack(target, copies + (source.getItem() == target ? 1 : 0), source.getItemDamage());
		if (source.hasDisplayName()) result.setStackDisplayName(source.getDisplayName());
		return result;
	}

	private ItemStack findSource(IInventory inv) {
		ItemStack source = null;
		for (int slot = 0; slot < inv.getSizeInventory(); slot++) {
			ItemStack stack = inv.getStackInSlot(slot);
			if (stack == null || !(stack.getItem() instanceof ItemAtlas)) continue;
			if (source != null) return null;
			source = stack;
		}
		return source;
	}

	@SubscribeEvent
	public void onCrafted(ItemCraftedEvent event) {
		if (!(event.craftMatrix instanceof InventoryCrafting) || !(event.crafting.getItem() instanceof ItemAtlas)) return;
		ItemStack source = findSource(event.craftMatrix);
		if (source == null || source.getItem() == event.crafting.getItem()) return;
		ItemStack result = getCraftingResult((InventoryCrafting) event.craftMatrix);
		if (result != null && result.isItemEqual(event.crafting)) {
			// SlotCrafting consumes one item from every occupied slot after this event.
			source.stackSize++;
		}
	}

	@Override
	public int getRecipeSize() {
		return 9;
	}

	@Override
	public ItemStack getRecipeOutput() {
		return null;
	}
}
