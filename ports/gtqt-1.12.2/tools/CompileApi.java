import LZMA.LzmaInputStream;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

public class CompileApi extends Remapper {
    private final Map<String,String> classes = new HashMap<>();
    private final Map<String,String> fields = new HashMap<>();
    private final Map<String,String> methods = new HashMap<>();

    CompileApi(ZipFile forge) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new LzmaInputStream(
                forge.getInputStream(forge.getEntry("deobfuscation_data-1.12.2.lzma"))), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(" +");
                switch (parts[0]) {
                    case "CL:": classes.put(parts[1], parts[2]); break;
                    case "FD:": fields.put(parts[1], simple(parts[2])); break;
                    case "MD:": methods.put(parts[1] + parts[2], simple(parts[3])); break;
                }
            }
        }
        System.out.println("Forge SRG: " + classes.size() + " classes, " + methods.size() + " methods");
    }

    private static String simple(String name) { return name.substring(name.lastIndexOf('/') + 1); }
    public String map(String name) { return classes.getOrDefault(name, name); }
    public String mapMethodName(String owner, String name, String desc) { return methods.getOrDefault(owner + "/" + name + desc, name); }
    public String mapFieldName(String owner, String name, String desc) { return fields.getOrDefault(owner + "/" + name, name); }

    void convert(ZipFile source, ZipOutputStream out) throws IOException {
        for (ZipEntry entry : Collections.list(source.entries())) {
            if (!entry.getName().endsWith(".class")) continue;
            ClassReader reader = new ClassReader(source.getInputStream(entry));
            String name = map(reader.getClassName());
            if (!name.startsWith("net/")) continue;
            ClassWriter writer = new ClassWriter(0);
            reader.accept(new ClassRemapper(writer, this), ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (name.equals("net/minecraft/item/ItemBlock")) {
                writer.visitMethod(Opcodes.ACC_PUBLIC, "placeBlockAt", "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;FFFLnet/minecraft/block/state/IBlockState;)Z", null, null).visitEnd();
            }
            out.putNextEntry(new ZipEntry(name + ".class"));
            out.write(writer.toByteArray());
            out.closeEntry();
        }
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile game = new ZipFile(args[0]); ZipFile forge = new ZipFile(args[1]);
             ZipOutputStream out = new ZipOutputStream(new FileOutputStream(args[2]))) {
            CompileApi names = new CompileApi(forge);
            names.convert(game, out);
            names.convert(forge, out);
        }
    }
}
