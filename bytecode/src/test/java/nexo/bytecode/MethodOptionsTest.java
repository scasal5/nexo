package nexo.bytecode;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MethodOptionsTest {
    @Test void wideParametersAndLocals() {
        var method = new MethodNode(Opcodes.ACC_PUBLIC, "test", "(JI)V", null, null);
        var start = new LabelNode();
        var end = new LabelNode();
        method.localVariables.add(new LocalVariableNode("this", "LExample;", null, start, end, 0));
        method.localVariables.add(new LocalVariableNode("precio", "I", null, start, end, 3));
        method.localVariables.add(new LocalVariableNode("total", "I", null, start, end, 4));
        MethodOptions.renameLocals(method, List.of("甲", "乙", "丙").iterator()::next);
        assertEquals("乙", method.parameters.get(1).name);
        assertEquals(List.of("this", "乙", "丙"), method.localVariables.stream().map(v -> v.name).toList());
    }

    @Test void tenIsOnePlusFivePlusSixMinusTwo() {
        var method = new MethodNode();
        method.instructions.add(new IntInsnNode(Opcodes.BIPUSH, 10));
        MethodOptions.expandIntegers(method);
        assertArrayEquals(new int[]{Opcodes.ICONST_1, Opcodes.ICONST_5, Opcodes.IADD, Opcodes.LDC,
                Opcodes.IADD, Opcodes.ICONST_2, Opcodes.ISUB},
                Arrays.stream(method.instructions.toArray()).mapToInt(AbstractInsnNode::getOpcode).toArray());
        assertEquals(6, ((LdcInsnNode) method.instructions.get(3)).cst);
    }
}
