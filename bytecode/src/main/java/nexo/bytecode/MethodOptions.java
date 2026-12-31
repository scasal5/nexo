package nexo.bytecode;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.util.*;
import java.util.function.Supplier;

final class MethodOptions {
    private MethodOptions() {}

    static void renameLocals(MethodNode method, Supplier<String> next) {
        if ((method.access & (Opcodes.ACC_NATIVE | Opcodes.ACC_BRIDGE | Opcodes.ACC_SYNTHETIC)) != 0) return;
        int first = (method.access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
        int slot = first;
        Map<Integer, String> slots = new HashMap<>();
        Type[] arguments = Type.getArgumentTypes(method.desc);
        if (method.parameters == null && arguments.length > 0) {
            method.parameters = new ArrayList<>();
            for (Type arg : arguments) method.parameters.add(new ParameterNode(null, 0));
        }
        for (int i = 0; i < arguments.length; i++) {
            String replacement = next.get();
            slots.put(slot, replacement);
            if (i < method.parameters.size()) method.parameters.get(i).name = replacement;
            slot += arguments[i].getSize();
        }
        if (method.localVariables == null) return;
        for (var local : method.localVariables) {
            if (local.index < first) continue;
            String parameter = slots.remove(local.index);
            local.name = parameter != null ? parameter : next.get();
        }
    }

    static void expandIntegers(MethodNode method) {
        // Visit only the original instructions. The replacement has the same net stack effect.
        for (var insn : method.instructions.toArray()) {
            int op = insn.getOpcode();
            int value;
            if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) value = op - Opcodes.ICONST_0;
            else if (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH) value = ((IntInsnNode) insn).operand;
            else if (insn instanceof LdcInsnNode literal && literal.cst instanceof Integer number) value = number;
            else continue;
            var code = new InsnList();
            code.add(new InsnNode(Opcodes.ICONST_1));
            code.add(new InsnNode(Opcodes.ICONST_5));
            code.add(new InsnNode(Opcodes.IADD));
            code.add(new LdcInsnNode(value - 4));
            code.add(new InsnNode(Opcodes.IADD));
            code.add(new InsnNode(Opcodes.ICONST_2));
            code.add(new InsnNode(Opcodes.ISUB));
            method.instructions.insertBefore(insn, code);
            method.instructions.remove(insn);
        }
    }
}
