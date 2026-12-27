package com.codex.gtmadvancedterminal.common.item;

import com.codex.gtmadvancedterminal.*;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.api.util.GTUtility;
import java.util.List;
import net.minecraft.entity.player.*;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;

public final class AdvancedTerminalBehavior implements IItemBehaviour {
    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.func_184586_b(hand);
        if (world.field_72995_K) TerminalScreen.open(new Settings(stack, hand, player.field_71071_by.field_70461_c));
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
            float hitX, float hitY, float hitZ, EnumHand hand) {
        MetaTileEntity machine = GTUtility.getMetaTileEntity(world, pos);
        if (!(machine instanceof MultiblockControllerBase)) return EnumActionResult.PASS;
        MultiblockControllerBase controller = (MultiblockControllerBase) machine;
        ItemStack stack = player.func_184586_b(hand);
        Settings config = new Settings(stack, hand, player.field_71071_by.field_70461_c);
        try {
            if (world.field_72995_K) {
                if (player.func_70093_af()) Projection.clear();
                else Projection.preview(controller, pos, config, player);
            } else if (player.func_70093_af() && player instanceof EntityPlayerMP && !player.func_175149_v()
                    && player.func_175151_a(pos, side, stack) && world.func_175660_a(player, pos)) {
                Construction.run((EntityPlayerMP) player, controller, config);
            }
        } catch (RuntimeException problem) {
            LogManager.getLogger("gtmadvancedterminal").warn("Terminal failed at " + pos, problem);
            player.func_145747_a(new TextComponentString("天工尺：操作已停止，请检查结构支持和游戏日志。"));
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public void addInformation(ItemStack stack, List<String> lines) {
        int[] values = new Settings(stack, EnumHand.MAIN_HAND, 0).values;
        lines.add("§b天工尺 §7· §f" + new String[]{"建造", "替换", "拆除"}[values[0]] + "  §7重复片：" + values[2]);
        lines.add("§7右键空气设置 · 右键主机预览 · 潜行右键执行");
        lines.add("§7无仓室：" + (values[3] == 1 ? "开" : "关") + "  供料：" + (values[4] == 1 ? "背包 + AE" : "背包"));
    }
}
