package com.codex.gtmadvancedterminal;

import com.codex.gtmadvancedterminal.common.item.AutoBuildSetting;
import com.codex.gtmadvancedterminal.data.TerminalMetaItem;
import gregtech.api.GregTechAPI;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.simpleimpl.*;

public final class Settings implements IMessage {
    public static final int ACTION = 0, COIL = 1, REPEAT = 2, SHELL = 3, AE = 4, EXTRA = 5,
            MIRROR = 6, CASING = 7, GLASS = 8, SPEED = 9, PART = 10;
    private static final String[] KEYS = {"TgAction", "CoilTier", "RepeatCount", "NoHatchMode", "IsUseAE",
            "AdditionalStructureCount", "MirrorMode", "CasingReplaceTier", "TgGlass", "TgSpeed", "TgPart"};
    private static final int[] MAX = {2, 255, 99, 1, 1, 4, 1, 14, 32, 2, 32};
    public final int[] values = new int[KEYS.length];
    public EnumHand hand;
    private int slot;

    public Settings() {}

    public Settings(ItemStack stack, EnumHand hand, int slot) {
        this.hand = hand;
        this.slot = slot;
        int legacy = AutoBuildSetting.get(stack, "ReplaceCoilMode", 0) == 1 ? 1 : 0;
        for (int index = 0; index < KEYS.length; index++) {
            int fallback = index == ACTION ? legacy : index == SHELL ? 1 : 0;
            values[index] = Math.max(0, Math.min(max(index), AutoBuildSetting.get(stack, KEYS[index], fallback)));
        }
    }

    public static boolean terminal(ItemStack stack) {
        return !stack.func_190926_b() && stack.func_77973_b() == TerminalMetaItem.INSTANCE && stack.func_77952_i() == 32000;
    }

    public static int max(int index) {
        return index == COIL ? Math.min(255, GregTechAPI.HEATING_COILS.size()) : MAX[index];
    }

    public static List<IBlockState> coils() {
        List<IBlockState> states = new ArrayList<>(GregTechAPI.HEATING_COILS.keySet());
        states.sort(Comparator.comparingInt((IBlockState state) -> GregTechAPI.HEATING_COILS.get(state).getTier())
                .thenComparingInt(state -> GregTechAPI.HEATING_COILS.get(state).getCoilTemperature())
                .thenComparing(Object::toString));
        return states;
    }

    public void toBytes(ByteBuf buffer) {
        buffer.writeBoolean(hand == EnumHand.OFF_HAND).writeByte(slot);
        for (int value : values) buffer.writeByte(value);
    }

    public void fromBytes(ByteBuf buffer) {
        hand = buffer.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        slot = buffer.readUnsignedByte();
        for (int index = 0; index < values.length; index++) values[index] = buffer.readUnsignedByte();
    }

    public static class Handler implements IMessageHandler<Settings, IMessage> {
        public IMessage onMessage(Settings message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().field_147369_b;
            player.func_71121_q().func_152344_a(() -> {
                ItemStack stack = player.func_184586_b(message.hand);
                if (!terminal(stack) || player.field_71071_by.field_70461_c != message.slot) return;
                for (int index = 0; index < KEYS.length; index++) if (message.values[index] > max(index)) return;
                for (int index = 0; index < KEYS.length; index++) AutoBuildSetting.set(stack, KEYS[index], message.values[index]);
                AutoBuildSetting.set(stack, "ReplaceCoilMode", message.values[ACTION] == 1 ? 1 : 0);
                player.field_71071_by.func_70296_d();
                player.field_71069_bz.func_75142_b();
            });
            return null;
        }
    }
}
