package nexo.bytecode;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import org.objectweb.asm.Type;
import org.objectweb.asm.Handle;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Único punto del motor que usa ASM directamente (ver bytecode/build.gradle.kts:
 * el resto del motor trabaja con {@link ClassSymbols}, no con tipos de ASM).
 */
public final class ClassSymbolReader {

    private ClassSymbolReader() {
    }

    public static ClassSymbols read(InputStream classBytes) throws IOException {
        return read(classBytes, false);
    }

    public static ClassSymbols read(InputStream classBytes, boolean signaturesOnly) throws IOException {
        ClassReader reader = new ClassReader(classBytes);
        ClassNode node = new ClassNode();
        // EXPAND_FRAMES no hace falta para 0.1: no tocamos StackMapTable en este
        // hito (ver ARCHITECTURE.md, sección 1) y evitarlo es más barato.
        reader.accept(node, ClassReader.SKIP_FRAMES | (signaturesOnly ? ClassReader.SKIP_CODE : 0));

        List<MemberSymbol> members = new ArrayList<>();
        Set<String> referenced = new LinkedHashSet<>();

        var refs = new References(referenced);
        var calls = new java.util.HashMap<ClassSymbols.Reference, Set<ClassSymbols.Reference>>();
        boolean annotated = node.visibleAnnotations != null || node.invisibleAnnotations != null;
        if (node.superName != null) {
            referenced.add(node.superName);
        }
        if (node.interfaces != null) {
            referenced.addAll(node.interfaces);
        }

        for (MethodNode m : node.methods) {
            annotated |= m.visibleAnnotations != null || m.invisibleAnnotations != null
                    || m.visibleParameterAnnotations != null || m.invisibleParameterAnnotations != null;
            members.add(new MemberSymbol(
                    MemberKind.METHOD,
                    m.name,
                    m.desc,
                    m.access,
                    (m.access & Opcodes.ACC_SYNTHETIC) != 0,
                    (m.access & Opcodes.ACC_BRIDGE) != 0));

            if (!signaturesOnly) {
                refs.type(Type.getMethodType(m.desc));
                if (m.exceptions != null) referenced.addAll(m.exceptions);
                if (m.tryCatchBlocks != null) for (var block : m.tryCatchBlocks) refs.owner(block.type);
            }
            if (!signaturesOnly && m.instructions != null) {
                refs.targets.clear();
                for (AbstractInsnNode insn : m.instructions) {
                    refs.instruction(insn);
                }
                calls.put(new ClassSymbols.Reference(node.name, m.name, m.desc), Set.copyOf(refs.targets));
            }
        }

        for (FieldNode f : node.fields) {
            annotated |= f.visibleAnnotations != null || f.invisibleAnnotations != null;
            if (!signaturesOnly) {
                refs.type(Type.getType(f.desc));
                if (f.value instanceof String text) refs.literals.add(text);
            }
            members.add(new MemberSymbol(
                    MemberKind.FIELD,
                    f.name,
                    f.desc,
                    f.access,
                    (f.access & Opcodes.ACC_SYNTHETIC) != 0,
                    false));
        }

        return new ClassSymbols(
                node.name,
                node.superName,
                node.interfaces == null ? List.of() : List.copyOf(node.interfaces),
                node.version & 0xFFFF, // los 16 bits bajos son la versión mayor
                List.copyOf(members),
                Set.copyOf(referenced), Set.copyOf(refs.members),
                new ClassSymbols.UsageHints((node.access & Opcodes.ACC_PUBLIC) != 0,
                        annotated, refs.dynamicLookup, Set.copyOf(refs.literals), java.util.Map.copyOf(calls)));
    }

    private static final class References {
        boolean dynamicLookup;
        final Set<ClassSymbols.Reference> targets = new LinkedHashSet<>();
        final Set<String> classes;
        final Set<String> literals = new LinkedHashSet<>();
        final Set<ClassSymbols.Reference> members = new LinkedHashSet<>();
        References(Set<String> classes) { this.classes = classes; }

        void type(Type t) {
            switch (t.getSort()) {
                case Type.OBJECT -> classes.add(t.getInternalName());
                case Type.ARRAY -> type(t.getElementType());
                case Type.METHOD -> {
                    for (Type arg : t.getArgumentTypes()) type(arg);
                    type(t.getReturnType());
                }
            }
        }

        void owner(String name) {
            if (name != null) type(Type.getObjectType(name));
        }

        void member(String owner, String name, String desc) {
            owner(owner);
            type(Type.getType(desc));
            if (!owner.startsWith("[")) {
                var ref = new ClassSymbols.Reference(owner, name, desc);
                members.add(ref);
                if (desc.startsWith("(")) targets.add(ref);
            }
        }

        void constant(Object c) {
            if (c instanceof String text) literals.add(text);
            else if (c instanceof Type t) type(t);
            else if (c instanceof Handle h) member(h.getOwner(), h.getName(), h.getDesc());
            else if (c instanceof ConstantDynamic d) {
                type(Type.getType(d.getDescriptor()));
                constant(d.getBootstrapMethod());
                for (int i = 0; i < d.getBootstrapMethodArgumentCount(); i++) constant(d.getBootstrapMethodArgument(i));
            }
        }

        void instruction(AbstractInsnNode insn) {
            if (insn instanceof MethodInsnNode m) {
                member(m.owner, m.name, m.desc);
                if ((m.owner.equals("java/lang/Class") && (m.name.equals("forName")
                        || m.name.equals("getDeclaredMethod") || m.name.equals("getMethod")))
                        || (m.owner.equals("java/lang/ClassLoader") && m.name.equals("loadClass"))) {
                    var previous = m.getPrevious();
                    while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
                    if (!(previous instanceof LdcInsnNode ldc && ldc.cst instanceof String)) dynamicLookup = true;
                }
            }
            else if (insn instanceof FieldInsnNode f) member(f.owner, f.name, f.desc);
            else if (insn instanceof TypeInsnNode t) owner(t.desc);
            else if (insn instanceof MultiANewArrayInsnNode a) owner(a.desc);
            else if (insn instanceof LdcInsnNode l) constant(l.cst);
            else if (insn instanceof InvokeDynamicInsnNode d) {
                type(Type.getMethodType(d.desc));
                constant(d.bsm);
                for (Object arg : d.bsmArgs) constant(arg);
            }
        }
    }
}
