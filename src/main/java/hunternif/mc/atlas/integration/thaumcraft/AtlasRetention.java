package hunternif.mc.atlas.integration.thaumcraft;

import baubles.api.BaublesApi;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class AtlasRetention {
    private static final String KEY = "AntiqueAtlasRetainedBooks";

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void retain(LivingDeathEvent event) {
        if (!(event.entityLiving instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) event.entityLiving;
        if (player.worldObj.isRemote || player.worldObj.getGameRules().getGameRuleBooleanValue("keepInventory")) return;

        NBTTagList books = new NBTTagList();
        takeBooks(player.inventory, false, books);
        takeBooks(BaublesApi.getBaubles(player), true, books);
        if (books.tagCount() > 0) player.getEntityData().setTag(KEY, books);
    }

    private void takeBooks(IInventory inventory, boolean belt, NBTTagList books) {
        if (inventory == null) return;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null || (stack.getItem() != ThaumcraftCompat.atlas
                    && stack.getItem() != ThaumcraftCompat.emptyAtlas)) continue;

            NBTTagCompound book = stack.writeToNBT(new NBTTagCompound());
            book.setInteger("Slot", slot);
            book.setBoolean("Belt", belt);
            books.appendTag(book);
            inventory.setInventorySlotContents(slot, null);
        }
    }

    @SubscribeEvent
    public void restore(PlayerEvent.Clone event) {
        if (!event.wasDeath || event.entityPlayer.worldObj.isRemote) return;
        NBTTagCompound data = event.original.getEntityData();
        NBTTagList books = data.getTagList(KEY, 10);
        data.removeTag(KEY);
        EntityPlayer player = event.entityPlayer;
        for (int i = 0; i < books.tagCount(); i++) {
            NBTTagCompound book = books.getCompoundTagAt(i);
            ItemStack stack = ItemStack.loadItemStackFromNBT(book);
            if (stack == null) continue;

            int slot = book.getInteger("Slot");
            IInventory inventory = book.getBoolean("Belt") ? BaublesApi.getBaubles(player) : player.inventory;
            if (inventory != null && inventory.getStackInSlot(slot) == null) {
                inventory.setInventorySlotContents(slot, stack);
            } else if (!player.inventory.addItemStackToInventory(stack)) {
                player.dropPlayerItemWithRandomChoice(stack, false);
            }
        }
    }
}
