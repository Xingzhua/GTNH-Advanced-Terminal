package com.codex.gtmadvancedterminal.data;

import com.codex.gtmadvancedterminal.common.item.AdvancedTerminalBehavior;
import gregtech.api.items.metaitem.*;
import gregtech.common.creativetab.GTCreativeTabs;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraftforge.registries.IForgeRegistryEntry;

public class TerminalMetaItem extends StandardMetaItem {
    public static TerminalMetaItem INSTANCE;

    public TerminalMetaItem() { super((short) 32000); }

    public static void init() {
        INSTANCE = new TerminalMetaItem();
        ((IForgeRegistryEntry<?>) INSTANCE).setRegistryName(new ResourceLocation("gtmadvancedterminal", "meta_item"));
    }

    @Override public void registerSubItems() {
        TerminalItems.ADVANCED_TERMINAL = addItem(0, "advanced_terminal").addComponents(new AdvancedTerminalBehavior())
                .setMaxStackSize(1).setCreativeTabs(GTCreativeTabs.TAB_GREGTECH_TOOLS);
    }

    @Override public ResourceLocation createItemModelPath(MetaItem<?>.MetaValueItem item, String suffix) {
        return new ResourceLocation("gtmadvancedterminal", "metaitems/" + item.unlocalizedName + suffix);
    }

    @Override public void func_150895_a(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!func_194125_a(tab)) return;
        for (MetaItem<?>.MetaValueItem item : metaItems.values()) if (item.isInCreativeTab(tab)) items.add(item.getStackForm());
    }
}
