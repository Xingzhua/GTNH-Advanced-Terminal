package com.codex.gtmadvancedterminal;

import com.codex.gtmadvancedterminal.StructurePlan.*;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.*;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class Projection {
    private static World world;
    static StructurePlan plan;
    static BlockPos anchor;
    static String machine = "";
    static int layer = -1, low, high;
    static final List<String> bill = new ArrayList<>();
    private static int action;

    static void register() { MinecraftForge.EVENT_BUS.register(new Projection()); }

    public static void clear() {
        plan = null;
        world = null;
        anchor = null;
        machine = "";
        layer = -1;
        bill.clear();
    }

    public static void preview(MultiblockControllerBase controller, BlockPos pos, Settings settings, EntityPlayer player) {
        show(controller, pos, controller.getFrontFacing(), settings, player, false);
    }

    static void show(MultiblockControllerBase controller, BlockPos pos, EnumFacing facing, Settings settings, EntityPlayer player, boolean portable) {
        clear();
        world = player.field_70170_p;
        plan = new StructurePlan(world, controller, pos, facing, settings, portable);
        action = settings.values[Settings.ACTION];
        anchor = pos;
        machine = controller.getStackForm().func_82833_r();
        low = high = pos.func_177956_o();
        Map<ItemStack, int[]> totals = new LinkedHashMap<>();
        Map<ItemStack, Integer> stock = new IdentityHashMap<>();
        for (ItemStack stack : player.field_71071_by.field_70462_a) if (!stack.func_190926_b()) stock.put(stack, stack.func_190916_E());
        for (Cell cell : plan.cells) {
            include(cell.pos);
            if (cell.options.isEmpty()) continue;
            ItemStack chosen = cell.options.get(0).item;
            boolean found = false;
            search: for (Choice option : cell.options) {
                for (Map.Entry<ItemStack, Integer> entry : stock.entrySet()) {
                    if (entry.getValue() > 0 && ItemStack.func_179545_c(option.item, entry.getKey()) && ItemStack.func_77970_a(option.item, entry.getKey())) {
                        entry.setValue(entry.getValue() - 1);
                        chosen = option.item;
                        found = true;
                        break search;
                    }
                }
            }
            ItemStack key = chosen;
            for (ItemStack known : totals.keySet()) {
                if (ItemStack.func_179545_c(known, chosen) && ItemStack.func_77970_a(known, chosen)) { key = known; break; }
            }
            int[] counts = totals.computeIfAbsent(key, unused -> new int[2]);
            counts[0]++;
            if (!found) counts[1]++;
        }
        for (BlockPos blocked : plan.blocked) include(blocked);
        totals.forEach((item, counts) -> bill.add(item.func_82833_r() + " × " + counts[0] + (counts[1] == 0 ? "  §2齐备" : "  §4缺 " + counts[1])));
        player.func_145747_a(new TextComponentString("§b" + machine + " §7· §f待处理 " + plan.cells.size() + "，占用 " + plan.blocked.size()
                + "，未解析 " + plan.unknown + "，未加载 " + plan.unloaded + "。右键空气查看清单或切层。"));
    }

    private static void include(BlockPos pos) {
        low = Math.min(low, pos.func_177956_o());
        high = Math.max(high, pos.func_177956_o());
    }

    @SubscribeEvent
    public void draw(RenderWorldLastEvent event) {
        if (plan == null) return;
        Minecraft client = Minecraft.func_71410_x();
        if (client.field_71441_e != world || client.field_71439_g == null) { clear(); return; }
        EntityPlayer player = client.field_71439_g;
        if (!Settings.terminal(player.func_184586_b(EnumHand.MAIN_HAND)) && !Settings.terminal(player.func_184586_b(EnumHand.OFF_HAND))) return;
        Entity view = client.func_175606_aa();
        if (view == null || view.func_174818_b(anchor) > 16384) return;
        float partial = event.getPartialTicks();
        GlStateManager.func_179094_E();
        GlStateManager.func_179137_b(-view.field_70142_S - (view.field_70165_t - view.field_70142_S) * partial,
                -view.field_70137_T - (view.field_70163_u - view.field_70137_T) * partial,
                -view.field_70136_U - (view.field_70161_v - view.field_70136_U) * partial);
        GlStateManager.func_179090_x();
        GlStateManager.func_179147_l();
        GlStateManager.func_179120_a(770, 771, 1, 0);
        GlStateManager.func_179132_a(false);
        try {
            Tessellator tess = Tessellator.func_178181_a();
            BufferBuilder buffer = tess.func_178180_c();
            buffer.func_181668_a(GL11.GL_LINES, DefaultVertexFormats.field_181706_f);
            box(buffer, anchor, 0xffde61);
            int shown = 0;
            for (Cell cell : plan.cells) {
                if (layer >= 0 && cell.pos.func_177956_o() != layer) continue;
                if (++shown > 4096) break;
                box(buffer, cell.pos, action == 0 ? 0x43eeed : action == 1 ? 0xffad44 : 0xff6180);
            }
            for (BlockPos pos : plan.blocked) {
                if (layer >= 0 && pos.func_177956_o() != layer) continue;
                if (++shown > 4608) break;
                box(buffer, pos, 0xff4040);
            }
            tess.func_78381_a();
        } finally {
            GlStateManager.func_179132_a(true);
            GlStateManager.func_179084_k();
            GlStateManager.func_179098_w();
            GlStateManager.func_179131_c(1, 1, 1, 1);
            GlStateManager.func_179121_F();
        }
    }

    private static void box(BufferBuilder buffer, BlockPos pos, int color) {
        for (int corner = 0; corner < 8; corner++) {
            for (int axis = 1; axis <= 4; axis *= 2) {
                if ((corner & axis) != 0) continue;
                vertex(buffer, pos, corner, color);
                vertex(buffer, pos, corner | axis, color);
            }
        }
    }

    private static void vertex(BufferBuilder buffer, BlockPos pos, int corner, int color) {
        buffer.func_181662_b(pos.func_177958_n() + ((corner & 1) == 0 ? -0.002 : 1.002),
                pos.func_177956_o() + ((corner & 2) == 0 ? -0.002 : 1.002), pos.func_177952_p() + ((corner & 4) == 0 ? -0.002 : 1.002))
                .func_181669_b(color >> 16, color >> 8 & 255, color & 255, 166).func_181675_d();
    }
}
