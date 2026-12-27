package com.codex.gtmadvancedterminal.api.ae;

import appeng.api.config.Actionable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.storage.data.IAEItemStack;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.me.helpers.PlayerSource;
import appeng.util.item.AEItemStack;
import java.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;

public final class AeItemSource {
    public static ItemStack extract(EntityPlayer player, List<ItemStack> candidates) {
        List<ItemStack> devices = new ArrayList<>(player.field_71071_by.field_70462_a);
        if (Loader.isModLoaded("baubles")) {
            try {
                IInventory bag = (IInventory) Class.forName("baubles.api.BaublesApi").getMethod("getBaubles", EntityPlayer.class).invoke(null, player);
                if (bag != null) for (int slot = 0; slot < bag.func_70302_i_(); slot++) devices.add(bag.func_70301_a(slot));
            } catch (ReflectiveOperationException ignored) {}
        }
        for (ItemStack device : devices) {
            if (device.func_190926_b() || !(device.func_77973_b() instanceof IWirelessTermHandler)) continue;
            IWirelessTermHandler handler = (IWirelessTermHandler) device.func_77973_b();
            if (!handler.canHandle(device)) continue;
            WirelessTerminalGuiObject terminal = new WirelessTerminalGuiObject(handler, device, player, player.field_70170_p,
                    (int) Math.floor(player.field_70165_t), (int) Math.floor(player.field_70163_u), (int) Math.floor(player.field_70161_v));
            if (!terminal.rangeCheck()) continue;
            for (ItemStack candidate : candidates) {
                AEItemStack request = AEItemStack.fromItemStack(candidate);
                if (request == null) continue;
                request.setStackSize(1);
                IAEItemStack result = terminal.extractItems(request, Actionable.MODULATE, new PlayerSource(player, null));
                if (result != null && result.getStackSize() == 1) return result.createItemStack();
            }
        }
        return null;
    }
}
