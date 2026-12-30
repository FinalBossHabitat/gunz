package kr.gunz.client;

import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import static java.lang.constant.ConstantDescs.*;

public final class GunzClient implements ClassFileTransformer {
    static final String ROOT="net/minecraft/client/";
    static final Map<String,String> TARGETS=Map.of(
        ROOT+"renderer/item/ItemStackRenderState$LayerRenderState","applyTransform",
        ROOT+"Minecraft","handleKeybinds",
        ROOT+"KeyboardHandler","keyPress",
        ROOT+"renderer/GameRenderer","bobView",
        ROOT+"renderer/FirstPersonHandsAndItemsRenderer","submitHandsWithItems",
        ROOT+"player/AbstractClientPlayer","getFieldOfViewModifier");
    static final ClassDesc HOOK=ClassDesc.of("kr.gunz.client.Controls");
    static ClassDesc client(String type) {return ClassDesc.ofInternalName(ROOT+type);}
    public static void premain(String args,Instrumentation agent) {
        agent.addTransformer(new GunzClient());
    }
    static final Set<String> loaded=new HashSet<>();
    public byte[] transform(ClassLoader loader,String name,Class<?> type,ProtectionDomain domain,byte[] bytes) {
        if (name==null || !TARGETS.containsKey(name)) return null;
        String method=TARGETS.get(name);
        var cf=ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(loader)));
        var patch=new CodeTransform() {
            int edits;
            boolean attack;
            public void atStart(CodeBuilder b) {
                switch (method) {
                    case "bobView" -> b.invokestatic(HOOK,"aiming",MethodTypeDesc.of(CD_boolean))
                        .ifThen(block->block.return_());
                    case "submitHandsWithItems" -> b.aload(5).invokestatic(HOOK,"stabilize",
                        MethodTypeDesc.of(CD_void,client("renderer/state/level/FirstPersonHandsAndItemsRenderState")));
                    case "keyPress" -> b.lload(1).iload(3).aload(4).invokestatic(HOOK,"shortcut",
                        MethodTypeDesc.of(CD_void,CD_long,CD_int,client("input/KeyEvent")));
                    default -> {return;}
                }
                edits++;
            }
            public void accept(CodeBuilder b,CodeElement e) {
                if (method.equals("applyTransform") && e instanceof FieldInstruction f &&
                        f.opcode()==Opcode.GETFIELD && f.name().equalsString("itemTransform")) {
                    var transform=client("resources/model/cuboid/ItemTransform");
                    var state=client("renderer/item/ItemStackRenderState");
                    b.with(e).aload(0).getfield(ClassDesc.ofInternalName(name),"this$0",state)
                        .invokestatic(HOOK,"animate",MethodTypeDesc.of(transform,transform,state));
                    edits++;return;
                }
                if (attack && e instanceof Instruction) {
                    if (!(e instanceof InvokeInstruction call) ||
                        !(call.name().equalsString("consumeClick") || call.name().equalsString("isDown")))
                        throw new IllegalStateException("Unexpected attack binding");
                    b.invokestatic(HOOK,call.name().equalsString("consumeClick")?"attackClick":"attackDown",
                        MethodTypeDesc.of(CD_boolean,client("Options")));
                    attack=false;edits++;return;
                }
                if (method.equals("handleKeybinds") && e instanceof FieldInstruction f && f.opcode()==Opcode.GETFIELD) {
                    if (f.name().equalsString("keyAttack")) {attack=true;return;}
                    if (f.name().equalsString("keyUse")) {
                        b.invokestatic(HOOK,"use",MethodTypeDesc.of(client("KeyMapping"),client("Options")));
                        edits++;return;
                    }
                }
                if (method.equals("getFieldOfViewModifier") && e instanceof InvokeInstruction i &&
                    i.name().equalsString("getAttributeValue")) {
                    b.with(e).dstore(10).aload(0).dload(10).invokestatic(HOOK,"movement",
                        MethodTypeDesc.of(CD_double,client("player/AbstractClientPlayer"),CD_double));
                    edits++;return;
                }
                b.with(e);
            }
        };
        try {
            var result=cf.transformClass(cf.parse(bytes),ClassTransform.transformingMethodBodies(
                m->m.methodName().equalsString(method),patch));
            if (patch.edits!=(method.equals("handleKeybinds")?7:1)) throw new IllegalStateException(method);
            synchronized(loaded){loaded.add(name);}
            System.out.println("[Gunz FPS] "+method+" OK");
            return result;
        } catch (RuntimeException ex) {
            System.err.println("[Gunz FPS] Unsupported client class "+name+" "+ex);
            return null;
        }
    }
}
