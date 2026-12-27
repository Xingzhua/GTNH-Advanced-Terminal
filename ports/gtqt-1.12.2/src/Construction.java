package com.codex.gtmadvancedterminal;

import static com.codex.gtmadvancedterminal.Settings.*;
import com.codex.gtmadvancedterminal.StructurePlan.*;
import com.codex.gtmadvancedterminal.api.ae.AeItemSource;
import gregtech.api.block.VariantBlock;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.api.util.GTUtility;
import java.util.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.*;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

public final class Construction {
    private static final Map<EntityPlayerMP, Confirmation> pending = new WeakHashMap<>();

    private static final class Confirmation {
        final MultiblockControllerBase controller;
        final long expires;
        final Map<BlockPos, Object> states = new HashMap<>();
        Confirmation(MultiblockControllerBase controller, List<Cell> cells) {
            this.controller = controller;
            expires = System.nanoTime() + 10000000000L;
            for (Cell cell : cells) states.put(cell.pos, cell.before);
        }
    }

    private static void tell(EntityPlayerMP player, String message) {
        player.func_145747_a(new TextComponentString("§b天工尺 §7· §f" + message));
    }

    public static void run(EntityPlayerMP player, MultiblockControllerBase controller, Settings settings) {
        int[] values = settings.values;
        World world = player.field_70170_p;
        int action = values[ACTION];
        Confirmation previous = pending.remove(player);
        if (action == 2 && !controller.isStructureFormed()) {
            tell(player, "只拆除已成型的机器，保留主机、仓室和带数据的方块。");
            return;
        }
        if (values[MIRROR] != 0 && !controller.allowsFlip()) tell(player, "该机器不支持镜像，使用正常布局。");
        StructurePlan plan = new StructurePlan(world, controller, controller.getPos(), controller.getFrontFacing(), settings, false);
        if (plan.unloaded != 0) { tell(player, "结构超出高度或区块未加载，未执行。"); return; }
        if (action == 2) {
            plan.cells.removeIf(cell -> !controller.structurePattern.cache.containsKey(cell.pos.func_177986_g()) || !recoverable(cell));
            if (plan.cells.isEmpty() || plan.cells.size() > 4096) { tell(player, "没有可安全拆除的外壳，或超过 4096 格限制。"); return; }
            Confirmation next = new Confirmation(controller, plan.cells);
            if (previous == null || previous.controller != controller || previous.expires < System.nanoTime() || !previous.states.equals(next.states)) {
                pending.put(player, next);
                tell(player, "§c确认拆除 " + plan.cells.size() + " 格普通结构方块？§f10 秒内再次潜行右键同一主机。保留仓室，背包满时掉落。");
                return;
            }
        }
        int limit = action == 2 ? 4096 : new int[]{256, 1024, 16}[values[SPEED]];
        int done = 0, failed = 0, missing = 0;
        String first = "";
        for (Cell cell : plan.cells) {
            if (done >= limit) break;
            if (!allowed(player, world, cell, settings)) { failed++; continue; }
            if (action == 2) {
                if (!world.func_175698_g(cell.pos)) { failed++; continue; }
                if (!player.field_71075_bZ.field_75098_d) give(player, cell.old.item.func_77946_l());
            } else {
                ItemStack supply = take(player, cell, values[AE] != 0 && missing < 128);
                if (supply == null || supply.func_190926_b()) {
                    if (missing++ == 0) first = cell.options.get(0).item.func_82833_r();
                    continue;
                }
                if (!place(player, cell, supply, settings)) { failed++; continue; }
                MetaTileEntity part = GTUtility.getMetaTileEntity(world, cell.pos);
                if (part != null) {
                    for (EnumFacing face : EnumFacing.values()) {
                        if (!plan.footprint.contains(cell.pos.func_177972_a(face)) && part.isValidFrontFacing(face)) {
                            part.setFrontFacing(face);
                            break;
                        }
                    }
                }
            }
            done++;
        }
        if (done > 0 && controller.isStructureFormed()) controller.invalidateStructure();
        tell(player, new String[]{"建造", "替换", "拆除"}[action] + " " + done + " 格，剩余 " + (plan.cells.size() - done)
                + "，占用 " + plan.blocked.size() + "，未解析 " + plan.unknown + "，受限或失败 " + failed
                + (missing == 0 ? "" : "，缺料 " + missing + " 处，例如 " + first));
    }

    private static boolean recoverable(Cell cell) {
        return cell.before.func_177230_c() instanceof VariantBlock && cell.old != null && !cell.old.machine
                && ((ItemBlock) cell.old.item.func_77973_b()).func_179223_d() == cell.before.func_177230_c()
                && cell.before.func_177230_c().func_176201_c(cell.before) == cell.old.item.func_77952_i();
    }

    private static boolean allowed(EntityPlayerMP player, World world, Cell cell, Settings settings) {
        BlockPos pos = cell.pos;
        if (!world.func_175667_e(pos) || !world.func_175723_af().func_177746_a(pos) || !world.func_175660_a(player, pos)
                || !player.func_175151_a(pos, EnumFacing.UP, player.func_184586_b(settings.hand))
                || world.func_180495_p(pos) != cell.before || world.func_175625_s(pos) != null) return false;
        if (cell.old == null) return world.func_175623_d(pos) && world.func_72855_b(new AxisAlignedBB(pos));
        return recoverable(cell) && cell.before.func_185887_b(world, pos) >= 0
                && ForgeHooks.onBlockBreakEvent(world, player.field_71134_c.func_73081_b(), player, pos) >= 0
                && world.func_180495_p(pos) == cell.before;
    }

    private static ItemStack take(EntityPlayerMP player, Cell cell, boolean useAE) {
        if (player.field_71075_bZ.field_75098_d) return cell.options.get(0).item.func_77946_l();
        for (Choice choice : cell.options) {
            for (ItemStack stack : player.field_71071_by.field_70462_a) {
                if (ItemStack.func_179545_c(stack, choice.item) && ItemStack.func_77970_a(stack, choice.item)) return stack.func_77979_a(1);
            }
        }
        if (!useAE) return null;
        List<ItemStack> wanted = new ArrayList<>();
        for (Choice choice : cell.options) wanted.add(choice.item);
        return AeItemSource.extract(player, wanted);
    }

    private static void give(EntityPlayerMP player, ItemStack item) {
        player.field_71071_by.func_70441_a(item);
        if (!item.func_190926_b()) player.func_71019_a(item, false);
    }

    private static boolean place(EntityPlayerMP player, Cell cell, ItemStack supply, Settings settings) {
        World world = player.field_70170_p;
        BlockSnapshot snapshot = BlockSnapshot.getBlockSnapshot(world, cell.pos);
        boolean committed = false;
        try {
            if (!(supply.func_77973_b() instanceof ItemBlock) || world.func_180495_p(cell.pos) != cell.before) return false;
            ItemBlock item = (ItemBlock) supply.func_77973_b();
            if (!item.placeBlockAt(supply.func_77946_l(), player, world, cell.pos, EnumFacing.UP, 0.5f, 0.5f, 0.5f,
                    item.func_179223_d().func_176203_a(item.func_77647_b(supply.func_77952_i())))) return false;
            if (ForgeEventFactory.onPlayerBlockPlace(player, snapshot, EnumFacing.UP, settings.hand).isCanceled()) return false;
            committed = true;
            if (cell.old != null && !player.field_71075_bZ.field_75098_d) give(player, cell.old.item.func_77946_l());
            return true;
        } finally {
            if (!committed) {
                if (world.func_180495_p(cell.pos) != cell.before) snapshot.restore(true, true);
                if (!player.field_71075_bZ.field_75098_d) give(player, supply);
            }
        }
    }
}
