package com.codex.gtmadvancedterminal.common.item;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.util.BlockInfo;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class AutoBuildSetting {
    private static final String[] TIERS = {"默认", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV", "UXV", "OpV", "MAX"};

    public static String casingTierName(int tier) { return TIERS[tier]; }

    public static int get(ItemStack stack, String key, int fallback) {
        NBTTagCompound tag = stack.func_77978_p();
        return tag != null && tag.func_74764_b(key) ? tag.func_74762_e(key) : fallback;
    }

    public static void set(ItemStack stack, String key, int value) {
        NBTTagCompound tag = stack.func_77978_p();
        if (tag == null) { tag = new NBTTagCompound(); stack.func_77982_d(tag); }
        tag.func_74768_a(key, value);
    }

    public static MetaTileEntity getMetaTileEntity(BlockInfo info) {
        return info.getTileEntity() instanceof IGregTechTileEntity ? ((IGregTechTileEntity) info.getTileEntity()).getMetaTileEntity() : null;
    }

    public static ItemStack getItemStackForm(BlockInfo info) {
        MetaTileEntity machine = getMetaTileEntity(info);
        if (machine != null) return machine.getStackForm();
        IBlockState state = info.getBlockState();
        return new ItemStack(state.func_177230_c(), 1, state.func_177230_c().func_176201_c(state));
    }
}
