package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyModDecl;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.NativeLibraries1201;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The Mekanism library bridge: 10.4 (1.20.1) chemical types over the native 10.7 (1.21.1) build, whose four chemical
 * registries merged into one. A 1.20.1 mod registering a slurry (DeferredRegister.create(MekanismAPI.SLURRY_REGISTRY_NAME),
 * new Slurry(SlurryBuilder.dirty()...)) must link against the merged Chemical API instead of dying in its integration
 * class's static initializer with NoSuchFieldError.
 */
class MekanismBridge1201Test implements Opcodes {
    @Test
    void chemicalTypesAndBuildersAreRenamedToTheMergedOnes() {
        Mc1201Tables t = Mc1201Tables.load();
        for (String old : new String[] {"gas/Gas", "infuse/InfuseType", "pigment/Pigment", "slurry/Slurry"}) {
            assertEquals("mekanism/api/chemical/Chemical", t.classes.get("mekanism/api/chemical/" + old), old);
            assertEquals("mekanism/api/chemical/ChemicalBuilder", t.classes.get("mekanism/api/chemical/" + old + "Builder"), old + "Builder");
        }
        assertTrue(NativeLibraries1201.table().containsKey("mekanism"), "the native build replaces a 1.20.1 Mekanism jar");
    }

    @Test
    void slurryRegistryNameReadGoesToTheHelper() {
        ClassNode n = new ClassNode();
        n.version = V17;
        n.access = ACC_PUBLIC;
        n.name = "mod/Integration";
        n.superName = "java/lang/Object";
        MethodNode m = new MethodNode(ACC_PUBLIC | ACC_STATIC, "go", "()Ljava/lang/Object;", null, null);
        m.instructions.add(new FieldInsnNode(GETSTATIC, "mekanism/api/MekanismAPI", "SLURRY_REGISTRY_NAME",
                "Lnet/minecraft/resources/ResourceKey;"));
        m.instructions.add(new InsnNode(ARETURN));
        m.maxStack = 1;
        m.maxLocals = 0;
        n.methods.add(m);
        Mc1201Migration.Counts c = Mc1201Migration.apply(n, new Mc1201Hierarchy());
        assertEquals(1, c.fields);
        LdcInsnNode name = (LdcInsnNode) m.instructions.get(0);
        assertEquals("SLURRY_REGISTRY_NAME", name.cst);
        MethodInsnNode call = (MethodInsnNode) m.instructions.get(1);
        assertEquals("org/kylepitcock/legacyconnector/compat/mekanism/MekanismCompat", call.owner);
        assertEquals("registryName", call.name);
        assertEquals("(Ljava/lang/String;)Lnet/minecraft/resources/ResourceKey;", call.desc);
    }

    @Test
    void slurryBuilderFactoriesAreRenamed() {
        ClassNode n = new ClassNode();
        n.version = V17;
        n.access = ACC_PUBLIC;
        n.name = "mod/Integration";
        n.superName = "java/lang/Object";
        MethodNode m = new MethodNode(ACC_PUBLIC | ACC_STATIC, "go", "()Ljava/lang/Object;", null, null);
        // the owner is already renamed by lib-classes.tsv when the migration pass runs
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, "mekanism/api/chemical/ChemicalBuilder", "dirty",
                "()Lmekanism/api/chemical/ChemicalBuilder;", false));
        m.instructions.add(new InsnNode(ARETURN));
        m.maxStack = 1;
        m.maxLocals = 0;
        n.methods.add(m);
        Mc1201Migration.apply(n, new Mc1201Hierarchy());
        MethodInsnNode call = (MethodInsnNode) m.instructions.get(0);
        assertEquals("dirtySlurry", call.name);
        assertEquals("mekanism/api/chemical/ChemicalBuilder", call.owner);
    }

    @Test
    void fallbackMekanismJarKeepsItsOwnApi() {
        try {
            // the package roots a translated 1.20.1 Mekanism jar yields (first three segments of its classes)
            Mc1201Tables.setFallbackRoots(Set.of("mekanism/api/chemical/", "mekanism/api/recipes/", "mekanism/common/registries/"));
            Mc1201Tables off = Mc1201Tables.load();
            assertNull(off.classes.get("mekanism/api/chemical/slurry/Slurry"), "the jar keeps its own class names");
            assertNull(off.calls.get("mekanism/api/chemical/ChemicalBuilder.dirty()Lmekanism/api/chemical/ChemicalBuilder;"));
            // the registry-name rows stay on by design: the helper answers the old field itself on the 1.20.1 build
            assertNotNull(off.fields.get("mekanism/api/MekanismAPI.SLURRY_REGISTRY_NAME:Lnet/minecraft/resources/ResourceKey;"));
        } finally {
            Mc1201Tables.setFallbackRoots(Set.of());
        }
    }

    @Test
    void legacyMekanismJarIsSkippedOnlyWhenTheNativeBuildIsInstalled() {
        LegacyJar jar = new LegacyJar(Path.of("Mekanism-1.20.1-10.4.16.80.jar"));
        jar.version = LegacyVersion.V1_20_1;
        LegacyModDecl mod = new LegacyModDecl();
        mod.legacyId = "mekanism";
        jar.mods.add(mod);
        assertNull(NativeLibraries1201.replacing(jar, Set.of()));
        assertEquals("mekanism", NativeLibraries1201.replacing(jar, Set.of("mekanism")).modernModId());
    }
}
