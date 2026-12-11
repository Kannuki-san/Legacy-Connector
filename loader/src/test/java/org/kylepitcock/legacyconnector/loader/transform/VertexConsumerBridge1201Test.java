package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * A consumer that captures vertices through the 1.20.1 whole-vertex {@code vertex(...)} override (the call
 * {@code ModelPart.Cube.compile} makes there) and stubs the chained methods must still receive vertices when
 * 1.21.1's compile calls the packed-colour {@code addVertex(...)}: without a bridge the interface default
 * decomposes into the stubs and the capture stays empty.
 */
class VertexConsumerBridge1201Test implements Opcodes {
    private static final String VC = "com/mojang/blaze3d/vertex/VertexConsumer";
    private static final String VC_DESC = "L" + VC + ";";
    private static final String WHOLE_OLD = "(FFFFFFFFFIIFFF)V";
    private static final String WHOLE_NEW = "(FFFIFFIIFFF)V";
    private static final String CLIENT_COMPAT = "org/kylepitcock/legacyconnector/v1_20_1/migrate/ClientCompat";

    private static ClassNode consumer(boolean chained, boolean wholeVertex) {
        ClassNode node = new ClassNode();
        node.version = V17;
        node.access = ACC_FINAL;
        node.name = "test/CaptureConsumer";
        node.superName = "java/lang/Object";
        node.interfaces = new ArrayList<>(List.of(VC));
        if (chained) {
            stub(node, "vertex", "(DDD)" + VC_DESC, true);
            stub(node, "color", "(IIII)" + VC_DESC, true);
            stub(node, "uv", "(FF)" + VC_DESC, true);
            stub(node, "overlayCoords", "(II)" + VC_DESC, true);
            stub(node, "uv2", "(II)" + VC_DESC, true);
            stub(node, "normal", "(FFF)" + VC_DESC, true);
            stub(node, "endVertex", "()V", false);
        }
        if (wholeVertex) stub(node, "vertex", WHOLE_OLD, false);
        return node;
    }

    private static void stub(ClassNode node, String name, String desc, boolean returnsThis) {
        MethodNode m = new MethodNode(ACC_PUBLIC, name, desc, null, null);
        if (returnsThis) {
            m.instructions.add(new VarInsnNode(ALOAD, 0));
            m.instructions.add(new InsnNode(ARETURN));
            m.maxStack = 1;
        } else {
            m.instructions.add(new InsnNode(RETURN));
        }
        m.maxLocals = 16;
        node.methods.add(m);
    }

    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        return null;
    }

    private static List<MethodInsnNode> calls(MethodNode m) {
        List<MethodInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode insn : m.instructions) if (insn instanceof MethodInsnNode call) out.add(call);
        return out;
    }

    @Test
    void wholeVertexCaptureConsumerGetsPackedBridge() {
        ClassNode node = consumer(true, true);
        int added = VertexConsumerBridge1201.apply(node);
        assertEquals(7, added);
        MethodNode bridge = find(node, "addVertex", WHOLE_NEW);
        assertNotNull(bridge);
        List<MethodInsnNode> calls = calls(bridge);
        // colour unpacked channel by channel, then the legacy whole-vertex method on this
        assertEquals(5, calls.size());
        String[] channels = {"colorR", "colorG", "colorB", "colorA"};
        for (int i = 0; i < channels.length; i++) {
            MethodInsnNode call = calls.get(i);
            assertEquals(INVOKESTATIC, call.getOpcode());
            assertEquals(CLIENT_COMPAT, call.owner);
            assertEquals(channels[i], call.name);
            assertEquals("(I)F", call.desc);
        }
        MethodInsnNode forward = calls.get(4);
        assertEquals(INVOKEVIRTUAL, forward.getOpcode());
        assertEquals(node.name, forward.owner);
        assertEquals("vertex", forward.name);
        assertEquals(WHOLE_OLD, forward.desc);
        // the chained bridges are still there for chained callers
        assertNotNull(find(node, "addVertex", "(FFF)" + VC_DESC));
        assertNotNull(find(node, "setNormal", "(FFF)" + VC_DESC));
    }

    @Test
    void chainedOnlyConsumerKeepsDecomposition() {
        ClassNode node = consumer(true, false);
        int added = VertexConsumerBridge1201.apply(node);
        assertEquals(6, added);
        assertNull(find(node, "addVertex", WHOLE_NEW));
    }

    @Test
    void wholeVertexOnlyConsumerStillBridged() {
        ClassNode node = consumer(false, true);
        int added = VertexConsumerBridge1201.apply(node);
        assertTrue(added > 0);
        assertNotNull(find(node, "addVertex", WHOLE_NEW));
    }

    @Test
    void existingPackedMethodIsNotDuplicated() {
        ClassNode node = consumer(true, true);
        stub(node, "addVertex", WHOLE_NEW, false);
        VertexConsumerBridge1201.apply(node);
        long count = node.methods.stream().filter(m -> m.name.equals("addVertex") && m.desc.equals(WHOLE_NEW)).count();
        assertEquals(1, count);
    }

    @Test
    void nonConsumerUntouched() {
        ClassNode node = consumer(true, true);
        node.interfaces = new ArrayList<>();
        assertEquals(0, VertexConsumerBridge1201.apply(node));
        assertNull(find(node, "addVertex", WHOLE_NEW));
    }
}
