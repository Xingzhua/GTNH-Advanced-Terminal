package com.codex.gtmadvancedterminal;

import static com.codex.gtmadvancedterminal.Settings.*;
import com.codex.gtmadvancedterminal.common.item.AutoBuildSetting;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.api.util.*;
import java.util.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.*;
import net.minecraftforge.fml.relauncher.*;
import org.lwjgl.input.Mouse;

@SideOnly(Side.CLIENT)
public final class TerminalScreen extends GuiScreen {
    private enum Page { HOME, MATERIALS, COILS, BAG, PROJECT, BILL }
    private static final int INK = 0x303438;
    private static final String[] ACTIONS = {"建造", "替换", "拆除"}, SPEEDS = {"智能", "极速", "精细"};
    private final Settings settings;
    private final int[] values, initial;
    private final List<IBlockState> coils = Settings.coils();
    private final List<ItemStack> machines = new ArrayList<>();
    private final List<Runnable> clicks = new ArrayList<>();
    private final List<int[]> bounds = new ArrayList<>();
    private Page page = Page.HOME;
    private int mouseX, mouseY, offset, selected = -1, left, top;
    private float scale;
    private EnumFacing facing;
    private BlockPos target;
    private String status = "";

    public static void open(Settings settings) { Minecraft.func_71410_x().func_147108_a(new TerminalScreen(settings)); }

    private TerminalScreen(Settings settings) {
        this.settings = settings;
        values = settings.values;
        initial = values.clone();
        EntityPlayer player = Minecraft.func_71410_x().field_71439_g;
        for (ItemStack stack : player.field_71071_by.field_70462_a) {
            if (!stack.func_190926_b() && GTUtility.getMetaTileEntity(stack) instanceof MultiblockControllerBase) machines.add(stack.func_77946_l());
        }
        facing = player.func_174811_aO().func_176734_d();
        RayTraceResult ray = player.func_174822_a(12, 1);
        target = ray != null && ray.field_72313_a == RayTraceResult.Type.BLOCK ? ray.func_178782_a().func_177972_a(ray.field_178784_b)
                : player.func_180425_c().func_177967_a(player.func_174811_aO(), 5);
    }

    @Override public boolean func_73868_f() { return false; }

    @Override public void func_146281_b() {
        if (!Arrays.equals(values, initial)) GTMAdvancedTerminalMod.CHANNEL.sendToServer(settings);
    }

    private void go(Page next) { page = next; offset = 0; status = ""; }
    private void close() { field_146297_k.func_147108_a(null); }
    private void set(int key, int value) {
        int next = Math.min(max(key), Math.max(0, value));
        if (next != values[key] && key != SPEED && key != AE) Projection.clear();
        values[key] = next;
    }

    private void text(String label, int xpos, int ypos, int width, int color, boolean center) {
        String shown = field_146289_q.func_78269_a(label, width);
        int start = center ? xpos + (width - field_146289_q.func_78256_a(shown)) / 2 : xpos;
        field_146289_q.func_78276_b(shown, start, ypos, color);
    }

    private void frame(int xpos, int ypos, int width, int height, int fill, int light, int shade) {
        func_73734_a(xpos, ypos, xpos + width, ypos + height, 0xff151719);
        func_73734_a(xpos + 1, ypos + 1, xpos + width - 1, ypos + height - 1, light);
        func_73734_a(xpos + 2, ypos + 2, xpos + width - 1, ypos + height - 1, shade);
        func_73734_a(xpos + 2, ypos + 2, xpos + width - 2, ypos + height - 2, fill);
    }

    private void button(int xpos, int ypos, int width, String label, boolean active, Runnable click) {
        boolean hover = mouseX >= xpos && mouseX < xpos + width && mouseY >= ypos && mouseY < ypos + 22;
        int fill = hover ? 0xff566d9d : active ? 0xff21695f : 0xff686b70;
        frame(xpos, ypos, width, 22, fill, active ? 0xff70cbbb : 0xffb9bdc0, 0xff36383e);
        text(label, xpos + 3, ypos + 7, width - 6, hover ? 0xffff99 : 0xffffff, true);
        bounds.add(new int[]{xpos, ypos, width});
        clicks.add(click);
    }

    private void row(int ypos, String label, int key, String value) {
        text(label, 8, ypos + 7, 72, INK, false);
        button(82, ypos, 25, "-", false, () -> set(key, values[key] - (func_146272_n() ? 10 : 1)));
        button(111, ypos, 152, value, values[key] > 0, () -> { if (key == COIL) go(Page.COILS); else set(key, 0); });
        button(267, ypos, 25, "+", false, () -> set(key, values[key] + (func_146272_n() ? 10 : 1)));
    }

    private void toggle(int ypos, String label, int key, String off, String on) {
        text(label, 8, ypos + 7, 72, INK, false);
        button(82, ypos, 210, values[key] == 0 ? off : on, values[key] == 1, () -> set(key, 1 - values[key]));
    }

    private void triple(int ypos, String title, int key, String[] names) {
        text(title, 8, ypos + 7, 72, INK, false);
        for (int index = 0; index < 3; index++) {
            int choice = index;
            button(82 + index * 71, ypos, 68, names[index], values[key] == index, () -> set(key, choice));
        }
    }

    private String coilName(int index) {
        if (index == 0) return "机器默认";
        IBlockState state = coils.get(index - 1);
        return AutoBuildSetting.getItemStackForm(new BlockInfo(state)).func_82833_r() + " · " + GregTechAPI.HEATING_COILS.get(state).getCoilTemperature() + " K";
    }

    private String tier(int key) { return values[key] == 0 ? "机器默认" : "候选 " + values[key]; }

    private void home() {
        text(selected < 0 ? "天工尺 · GTQT" : machines.get(selected).func_82833_r(), 9, 9, 183, INK, false);
        text(Projection.plan == null ? "点选背包主机，或右键世界中的主机" : Projection.machine, 9, 23, 182, 0x42535e, false);
        button(194, 8, 98, "选择主机", selected >= 0, () -> go(Page.BAG));
        func_73734_a(8, 36, 292, 37, 0xff8f9396);
        triple(42, "操作", ACTION, ACTIONS);
        button(8, 68, 284, "结构方块  ·  " + coilName(values[COIL]), false, () -> go(Page.MATERIALS));
        row(94, "重复片", REPEAT, values[REPEAT] == 0 ? "机器默认" : String.valueOf(values[REPEAT]));
        if (values[ACTION] == 2) {
            text("只拆已成型机器的普通变体方块，保留主机与仓室", 8, 127, 284, 0x862b25, true);
            text("10 秒内潜行右键两次确认，背包满时掉落", 8, 153, 284, INK, true);
            text("创造模式不返回物品", 8, 179, 284, INK, true);
        } else {
            triple(120, "每次施工", SPEED, SPEEDS);
            if (values[ACTION] == 0) toggle(146, "无仓室模式", SHELL, "关闭 · 允许仓室", "开启 · 只放结构方块");
            else text("仅替换已明确选择等级的结构方块", 8, 153, 284, INK, true);
            toggle(172, "材料来源", AE, "背包", "背包 + AE 无线终端");
        }
        button(8, 200, 91, "材料清单", false, () -> go(Page.BILL));
        button(103, 200, 91, "镜像：" + (values[MIRROR] == 0 ? "关" : "开"), values[MIRROR] == 1, () -> set(MIRROR, 1 - values[MIRROR]));
        button(198, 200, 94, "保存并关闭", false, this::close);
        text("右键主机预览 · 潜行右键执行 · Shift 加减 10", 8, 230, 284, INK, true);
        button(8, 246, 284, "世界投影  ·  分层显示", Projection.plan != null, () -> go(Page.PROJECT));
    }

    private void materials() {
        row(43, "加热线圈", COIL, coilName(values[COIL]));
        row(72, "结构玻璃", GLASS, tier(GLASS));
        row(101, "装配线外壳", CASING, values[CASING] == 0 ? "机器默认" : AutoBuildSetting.casingTierName(values[CASING]));
        row(130, "其他分级部件", PART, tier(PART));
        row(159, "附属结构", EXTRA, String.valueOf(values[EXTRA]));
        text("点击线圈名称选级，其他数值点击中央恢复默认", 8, 197, 284, INK, true);
        text("候选按机器提供的顺序编号，不存在的等级将跳过", 8, 214, 284, INK, true);
        button(8, 246, 284, "应用", false, () -> go(Page.HOME));
    }

    private int length() { return page == Page.COILS ? coils.size() + 1 : page == Page.BAG ? machines.size() : Projection.bill.size(); }
    private void scroll(int change) { offset = Math.max(0, Math.min(Math.max(0, length() - 8), offset + change)); }

    private void list() {
        if (length() == 0) text(page == Page.BAG ? "背包内没有可投影的多方块主机" : "暂无材料，先右键主机预览或创建投影", 8, 117, 284, INK, true);
        for (int row = 0; row < 8 && row + offset < length(); row++) {
            int index = row + offset, ypos = 38 + row * 24;
            if (page == Page.COILS) button(8, ypos, 284, coilName(index), values[COIL] == index, () -> { set(COIL, index); go(Page.MATERIALS); });
            else if (page == Page.BAG) button(8, ypos, 284, machines.get(index).func_82833_r(), selected == index, () -> { selected = index; go(Page.PROJECT); });
            else text(Projection.bill.get(index), 10, ypos + 6, 280, INK, false);
        }
        if (page == Page.BILL) text("按候选估算 · 只统计背包，不计 ME 库存", 8, 232, 284, INK, true);
        button(8, 246, 54, "上页", false, () -> scroll(-8));
        text(length() == 0 ? "0 / 0" : (offset + 1) + "–" + Math.min(offset + 8, length()) + " / " + length(), 65, 253, 170, INK, true);
        button(238, 246, 54, "下页", false, () -> scroll(8));
    }

    private void move(int axis, int delta) {
        target = target.func_177963_a(axis == 0 ? delta : 0, axis == 1 ? delta : 0, axis == 2 ? delta : 0);
    }

    private void project() {
        button(8, 38, 184, selected < 0 ? "从背包选择主机" : machines.get(selected).func_82833_r(), false, () -> go(Page.BAG));
        button(196, 38, 96, "旋转 · " + facing.func_176742_j(), false, () -> facing = facing.func_176746_e());
        int[] coords = {target.func_177958_n(), target.func_177956_o(), target.func_177952_p()};
        for (int axis = 0; axis < 3; axis++) {
            int key = axis, start = 8 + axis * 96;
            button(start, 66, 18, "-", false, () -> move(key, -1));
            text("XYZ".substring(axis, axis + 1) + coords[axis], start + 19, 73, 54, INK, true);
            button(start + 74, 66, 18, "+", false, () -> move(key, 1));
        }
        button(8, 94, 284, "生成背包主机投影 · 仅预览", false, this::generate);
        text(Projection.plan == null ? "也可直接右键已放置的控制器" : Projection.machine + " · 待处理 " + Projection.plan.cells.size(), 8, 129, 284, INK, true);
        button(8, 146, 70, "完整显示", Projection.layer < 0, () -> Projection.layer = -1);
        button(82, 146, 28, "-", false, () -> changeLayer(-1));
        button(114, 146, 146, Projection.layer < 0 ? "切至主机层" : "单层 Y = " + Projection.layer, false, () -> changeLayer(0));
        button(264, 146, 28, "+", false, () -> changeLayer(1));
        button(8, 174, 140, "材料清单", false, () -> go(Page.BILL));
        button(152, 174, 140, "清除投影", false, Projection::clear);
        text(status.isEmpty() ? "青色：待建  红色：占用  黄色：主机" : status, 8, 207, 284, INK, true);
        text("滚轮切层 · 手持天工尺显示 · 仅显示前 4096 格", 8, 225, 284, INK, true);
        button(8, 246, 284, "返回世界", false, this::close);
    }

    private void generate() {
        if (selected < 0) { go(Page.BAG); return; }
        if (values[ACTION] != 0) { status = "请先选择建造模式"; return; }
        try {
            MetaTileEntity machine = GTUtility.getMetaTileEntity(machines.get(selected));
            Projection.show((MultiblockControllerBase) machine, target, facing, settings, field_146297_k.field_71439_g, true);
            status = "已生成投影，返回世界查看";
        } catch (RuntimeException failure) {
            Projection.clear();
            status = "无法预览，请放置主机后右键读取";
        }
    }

    private void changeLayer(int delta) {
        if (Projection.anchor == null) return;
        int current = Projection.layer < 0 || delta == 0 ? Projection.anchor.func_177956_o() : Projection.layer;
        Projection.layer = Math.max(Projection.low, Math.min(Projection.high, current + delta * (func_146272_n() ? 5 : 1)));
    }

    @Override public void func_73863_a(int xpos, int ypos, float partial) {
        func_146276_q_();
        scale = Math.min(1f, Math.min((field_146294_l - 4) / 300f, (field_146295_m - 4) / 276f));
        left = (field_146294_l - (int) (300 * scale)) / 2;
        top = (field_146295_m - (int) (276 * scale)) / 2;
        mouseX = (int) ((xpos - left) / scale);
        mouseY = (int) ((ypos - top) / scale);
        clicks.clear(); bounds.clear();
        GlStateManager.func_179094_E();
        GlStateManager.func_179109_b(left, top, 0);
        GlStateManager.func_179152_a(scale, scale, 1);
        frame(0, 0, 300, 276, 0xffc6c6c6, 0xffffffff, 0xff555555);
        if (page == Page.HOME) home();
        else {
            button(8, 8, 28, "<", false, () -> go(page == Page.COILS ? Page.MATERIALS : Page.HOME));
            text(new String[]{"", "结构方块", "加热线圈", "背包主机", "世界投影", "材料清单"}[page.ordinal()], 38, 15, 224, INK, true);
            if (page == Page.MATERIALS) materials();
            else if (page == Page.PROJECT) project();
            else list();
        }
        GlStateManager.func_179121_F();
    }

    @Override protected void func_73864_a(int xpos, int ypos, int button) {
        if (button != 0 || scale <= 0) return;
        int localX = (int) ((xpos - left) / scale), localY = (int) ((ypos - top) / scale);
        for (int index = 0; index < bounds.size(); index++) {
            int[] box = bounds.get(index);
            if (localX >= box[0] && localX < box[0] + box[2] && localY >= box[1] && localY < box[1] + 22) {
                clicks.get(index).run();
                return;
            }
        }
    }

    @Override public void func_146274_d() {
        super.func_146274_d();
        int step = Integer.signum(Mouse.getEventDWheel());
        if (step == 0) return;
        if (page == Page.PROJECT) changeLayer(step);
        else if (page == Page.BAG || page == Page.COILS || page == Page.BILL) scroll(-step);
    }
}
