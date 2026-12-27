package com.codex.gtmadvancedterminal;

import static com.codex.gtmadvancedterminal.Settings.*;
import com.codex.gtmadvancedterminal.common.item.AutoBuildSetting;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.api.pattern.*;
import gregtech.api.pattern.TraceabilityPredicate.SimplePredicate;
import gregtech.api.util.*;
import java.lang.reflect.Field;
import java.util.*;
import keqing.gtqtcore.api.GTQTAPI;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.*;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class StructurePlan {
    static final class Choice {
        final IBlockState state;
        final ItemStack item;
        final SimplePredicate source;
        final int channel;
        final boolean machine;

        Choice(BlockInfo info, SimplePredicate source, int channel) {
            state = info.getBlockState();
            item = AutoBuildSetting.getItemStackForm(info);
            machine = AutoBuildSetting.getMetaTileEntity(info) != null;
            this.source = source;
            this.channel = channel;
        }

        boolean matches(World world, BlockPos pos, IBlockState existing) {
            if (state.func_177230_c() != existing.func_177230_c()) return false;
            if (!machine) return state == existing || state.func_177230_c().func_176201_c(state) == existing.func_177230_c().func_176201_c(existing);
            MetaTileEntity machineAt = GTUtility.getMetaTileEntity(world, pos);
            return machineAt != null && ItemStack.func_179545_c(item, machineAt.getStackForm());
        }
    }

    static final class Cell {
        final BlockPos pos;
        final IBlockState before;
        final Choice old;
        final List<Choice> options;
        Cell(BlockPos pos, IBlockState before, Choice old, List<Choice> options) {
            this.pos = pos;
            this.before = before;
            this.old = old;
            this.options = options;
        }
    }

    final List<Cell> cells = new ArrayList<>();
    final List<BlockPos> blocked = new ArrayList<>();
    final Set<BlockPos> footprint = new HashSet<>();
    int unknown, unloaded;
    private final Map<SimplePredicate, List<Choice>> choices = new IdentityHashMap<>();
    private final Map<SimplePredicate, Integer> total = new IdentityHashMap<>(), layer = new IdentityHashMap<>();
    private final Map<String, Integer> optional = new LinkedHashMap<>();
    private final int[] values;
    private final List<IBlockState> coils = Settings.coils();

    private static Object read(BlockPattern pattern, String name) {
        try {
            Field field = BlockPattern.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(pattern);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException("Unsupported GregTech pattern", problem);
        }
    }

    StructurePlan(World world, MultiblockControllerBase machine, BlockPos origin, EnumFacing front, Settings config, boolean portable) {
        values = config.values;
        if (machine.structurePattern == null) machine.reinitializeStructurePattern();
        BlockPattern pattern = Objects.requireNonNull(machine.structurePattern, "No pattern");
        TraceabilityPredicate[][][] slices = (TraceabilityPredicate[][][]) read(pattern, "blockMatches");
        int[] center = (int[]) read(pattern, "centerOffset");
        boolean formed = !portable && machine.isStructureFormed();
        boolean mirror = formed ? machine.isFlipped() : values[MIRROR] == 1 && machine.allowsFlip();
        int[] repeats = new int[slices.length];
        int depth = 0;
        long size = 0;
        for (int index = 0; index < slices.length; index++) {
            int[] limits = pattern.aisleRepetitions[index];
            int requested = formed && !world.field_72995_K ? pattern.formedRepetitionCount[index] : values[REPEAT];
            repeats[index] = Math.max(limits[0], Math.min(limits[1], requested));
            if (index < center[2]) depth -= repeats[index];
            size += (long) repeats[index] * slices[index].length * slices[index][0].length;
        }
        if (size > 250000) throw new IllegalArgumentException("Structure too large: " + size);
        footprint.add(origin);
        for (int index = 0; index < slices.length; index++) {
            for (int copy = 0; copy < repeats[index]; copy++, depth++) {
                layer.clear();
                for (int row = 0; row < slices[index].length; row++) {
                    TraceabilityPredicate[] line = slices[index][row];
                    for (int col = 0; col < line.length; col++) {
                        TraceabilityPredicate predicate = line[col];
                        if (predicate == null || predicate == TraceabilityPredicate.ANY || predicate == TraceabilityPredicate.AIR) continue;
                        BlockPos pos = RelativeDirection.setActualRelativeOffset(col - center[0], row - center[1], depth,
                                front.func_176734_d(), machine.getUpwardsFacing(), mirror, pattern.structureDir).func_177971_a(origin);
                        if (origin.equals(pos)) continue;
                        if (!world.func_175667_e(pos) || pos.func_177956_o() < 0 || pos.func_177956_o() > 255) { unloaded++; continue; }
                        scan(world, pos, predicate);
                    }
                }
            }
        }
    }

    private BlockInfo[] candidates(SimplePredicate source) {
        if (source.candidates != null) return source.candidates.get();
        if (source.predicate == null) return null;
        IBlockState[] states = null;
        String group = null;
        for (Field field : source.predicate.getClass().getDeclaredFields()) {
            if (field.getType() != IBlockState[].class && field.getType() != String.class) continue;
            try {
                field.setAccessible(true);
                if (field.getType() == IBlockState[].class) states = (IBlockState[]) field.get(source.predicate);
                else group = (String) field.get(source.predicate);
            } catch (IllegalAccessException ignored) { return null; }
        }
        if (states == null || group != null && optional.computeIfAbsent(group, key -> optional.size()) >= values[EXTRA]) return null;
        return Arrays.stream(states).filter(Objects::nonNull).map(BlockInfo::new).toArray(BlockInfo[]::new);
    }

    private List<Choice> load(SimplePredicate source) {
        List<Choice> result = new ArrayList<>();
        BlockInfo[] infos = candidates(source);
        if (infos == null) return result;
        for (BlockInfo info : infos) {
            if (info == null || info == BlockInfo.EMPTY) continue;
            IBlockState state = info.getBlockState();
            int channel = -1;
            if (GregTechAPI.HEATING_COILS.containsKey(state)) channel = COIL;
            else if (GTQTAPI.MAP_GLASS.containsKey(state) || GTQTAPI.MAP_LGLASS.containsKey(state) || GTQTAPI.MAP_QFT_GLASS.containsKey(state)) channel = GLASS;
            else if (GTQTAPI.MAP_CAL_CASING.containsKey(state)) channel = CASING;
            else if (infos.length > 1 && state.func_177230_c().getClass().getName().startsWith("keqing.gtqtcore.")
                    && source.predicate != null && source.predicate.getClass().getName().contains("TierTraceabilityPredicate")) channel = PART;
            Choice choice = new Choice(info, source, channel);
            if (!choice.item.func_190926_b() && choice.item.func_77973_b() instanceof ItemBlock) result.add(choice);
        }
        return result;
    }

    private boolean selected(Choice choice) {
        int channel = choice.channel;
        if (channel < 0 || values[channel] == 0) return true;
        if (channel == COIL) return coils.get(values[COIL] - 1).equals(choice.state);
        if (channel == CASING) return choice.item.func_77952_i() == values[CASING] - 1;
        return choices.get(choice.source).indexOf(choice) == values[channel] - 1;
    }

    private void count(Choice choice) {
        total.merge(choice.source, 1, Integer::sum);
        layer.merge(choice.source, 1, Integer::sum);
    }

    private void scan(World world, BlockPos pos, TraceabilityPredicate predicate) {
        List<Choice> all = new ArrayList<>();
        for (SimplePredicate source : predicate.limited) all.addAll(choices.computeIfAbsent(source, this::load));
        for (SimplePredicate source : predicate.common) all.addAll(choices.computeIfAbsent(source, this::load));
        if (all.isEmpty()) { if (!predicate.isHasAir()) unknown++; return; }
        footprint.add(pos);
        IBlockState existing = world.func_180495_p(pos);
        Choice old = null;
        if (!world.func_175623_d(pos)) {
            for (Choice choice : all) if (choice.matches(world, pos, existing)) { old = choice; break; }
            if (old == null) { blocked.add(pos); return; }
            count(old);
            if (values[ACTION] == 0 || old.machine || world.func_175625_s(pos) != null) return;
            if (values[ACTION] == 2) {
                if (existing.func_177230_c() instanceof gregtech.api.block.VariantBlock) cells.add(new Cell(pos, existing, old, Collections.emptyList()));
                return;
            }
            if (old.channel < 0 || values[old.channel] == 0 || selected(old)) return;
        } else if (values[ACTION] != 0) return;
        List<Choice> options = new ArrayList<>();
        int best = -1;
        for (Choice choice : all) {
            if (!selected(choice) || (old != null && (choice.source != old.source || choice.channel != old.channel || choice.machine))) continue;
            if (values[SHELL] == 1 && choice.machine) continue;
            SimplePredicate source = choice.source;
            int global = total.getOrDefault(source, 0), local = layer.getOrDefault(source, 0);
            if (old == null && (source.maxGlobalCount >= 0 && global >= source.maxGlobalCount || source.maxLayerCount >= 0 && local >= source.maxLayerCount)) continue;
            int rank = local < source.minLayerCount ? 2 : global < source.minGlobalCount ? 1 : 0;
            if (rank > best) { options.clear(); best = rank; }
            if (rank == best) options.add(choice);
        }
        if (options.isEmpty()) { unknown++; return; }
        if (old == null) count(options.get(0));
        cells.add(new Cell(pos, existing, old, options));
    }
}
