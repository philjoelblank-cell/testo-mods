package de.testo.mods;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Test only: a mixin that does not find its place in this Minecraft version does nothing, without any message
 * (so a mod switch can silently stop working after a Minecraft update). This looks at every injector of this mod
 * and the game's own classes and logs each one that would miss.
 */
final class MixinCheck {
	private static final String INJ = "Lorg/spongepowered/asm/mixin/injection/";
	private static final String EXTRAS = "Lcom/llamalad7/mixinextras/injector/";

	static void run() {
		int ok = 0, miss = 0;
		try {
			JsonObject cfg = JsonParser.parseString(new String(read("testomods.mixins.json"), StandardCharsets.UTF_8)).getAsJsonObject();
			String pkg = cfg.get("package").getAsString().replace('.', '/');
			for (JsonElement e : cfg.getAsJsonArray("client")) {
				ClassNode mixin = node(pkg + "/" + e.getAsString().replace('.', '/'));
				if (mixin == null) {
					miss++;
					log("MIXINCHECK MISS {}: mixin class not found", e.getAsString());
					continue;
				}
				for (String t : targets(mixin)) {
					ClassNode target = node(t);
					if (target == null) {
						miss++;
						log("MIXINCHECK MISS {}: game class {} not found", e.getAsString(), t);
						continue;
					}
					for (MethodNode m : mixin.methods) {
						for (AnnotationNode a : annotations(m)) {
							if (!a.desc.startsWith(INJ) && !a.desc.startsWith(EXTRAS)) continue;
							if (a.desc.endsWith("/At;") || a.desc.endsWith("/Slice;") || a.desc.contains("/Desc;")) continue;
							String problem = check(a, target);
							if (problem == null) ok++;
							else {
								miss++;
								log("MIXINCHECK MISS {}.{} -> {}: {}", e.getAsString(), m.name, target.name, problem);
								dump(target);
							}
						}
					}
				}
			}
		} catch (Throwable t) {
			PackMixerClient.LOGGER.warn("autotest: MIXINCHECK failed", t);
		}
		log("MIXINCHECK done ok={} miss={}", ok, miss);
	}

	/** Null when the injector finds its place, else what is missing. */
	private static String check(AnnotationNode a, ClassNode target) {
		List<String> methods = strings(value(a, "method"));
		if (methods.isEmpty()) return "no method given";
		List<AnnotationNode> ats = new ArrayList<>();
		Object at = value(a, "at");
		if (at instanceof AnnotationNode n) ats.add(n);
		else if (at instanceof List<?> l) for (Object o : l) if (o instanceof AnnotationNode n) ats.add(n);
		for (String spec : methods) {
			List<MethodNode> found = find(target, spec);
			if (found.isEmpty()) return "no method " + spec;
			for (AnnotationNode at1 : ats) {
				String kind = String.valueOf(value(at1, "value"));
				String want = (String) value(at1, "target");
				Object ord = value(at1, "ordinal");
				int need = ord instanceof Integer i && i >= 0 ? i + 1 : 1;
				if (want == null || !(kind.startsWith("INVOKE") || kind.equals("FIELD") || kind.equals("NEW"))) continue;
				int n = 0;
				for (MethodNode m : found) n += count(m, kind, want);
				if (n < need) return kind + " " + want + " not in " + spec + " (found " + n + ", need " + need + ")";
			}
		}
		return null;
	}

	private static int count(MethodNode m, String kind, String want) {
		int n = 0;
		String owner = null, name = want, desc = null;
		if (want.startsWith("L") && want.contains(";")) {
			owner = want.substring(1, want.indexOf(';'));
			name = want.substring(want.indexOf(';') + 1);
		}
		if (kind.equals("NEW")) owner = owner != null ? owner : want.replace('.', '/');
		else if (kind.equals("FIELD")) {
			int c = name.indexOf(':');
			if (c >= 0) {
				desc = name.substring(c + 1);
				name = name.substring(0, c);
			}
		} else {
			int p = name.indexOf('(');
			if (p >= 0) {
				desc = name.substring(p);
				name = name.substring(0, p);
			}
		}
		for (AbstractInsnNode in : m.instructions) {
			if (kind.equals("NEW") && in instanceof TypeInsnNode t && t.getOpcode() == org.objectweb.asm.Opcodes.NEW && t.desc.equals(owner)) n++;
			else if (kind.equals("FIELD") && in instanceof FieldInsnNode f && f.name.equals(name) && (desc == null || f.desc.equals(desc))
					&& (owner == null || f.owner.equals(owner))) n++;
			else if (kind.startsWith("INVOKE") && in instanceof MethodInsnNode mi && nameMatches(mi.name, name) && (desc == null || mi.desc.equals(desc))
					&& (owner == null || mi.owner.equals(owner))) n++;
		}
		return n;
	}

	/** "update*" in a target means every name that starts with "update". */
	private static boolean nameMatches(String name, String want) {
		return want.endsWith("*") ? name.startsWith(want.substring(0, want.length() - 1)) : name.equals(want);
	}

	private static List<MethodNode> find(ClassNode target, String spec) {
		String name = spec, desc = null;
		if (name.startsWith("L") && name.contains(";")) name = name.substring(name.indexOf(';') + 1);
		int p = name.indexOf('(');
		if (p >= 0) {
			desc = name.substring(p);
			name = name.substring(0, p);
		}
		List<MethodNode> out = new ArrayList<>();
		for (MethodNode m : target.methods) {
			if (name.equals("*") || m.name.equals(name)) {
				if (desc == null || m.desc.equals(desc)) out.add(m);
			}
		}
		return out;
	}

	private static final Set<String> dumped = new LinkedHashSet<>();

	/** For a miss: the methods of the game class and what they call, so the right place can be found. */
	private static void dump(ClassNode c) {
		if (!dumped.add(c.name)) return;
		for (MethodNode m : c.methods) {
			Set<String> calls = new LinkedHashSet<>();
			for (AbstractInsnNode in : m.instructions)
				if (in instanceof MethodInsnNode mi && (mi.owner.startsWith("com/mojang") || mi.owner.startsWith("net/minecraft")))
					calls.add(mi.owner.substring(mi.owner.lastIndexOf('/') + 1) + "." + mi.name + mi.desc.replaceAll("L[a-z/]*/([A-Za-z$]+);", "$1;"));
			String s = String.join(" ", calls);
			log("MIXINCHECK class {} method {}{}{} calls: {}", c.name, (m.access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0 ? "static " : "", m.name, m.desc, s.length() > 900 ? s.substring(0, 900) + " …" : s);
		}
	}

	private static List<String> targets(ClassNode mixin) {
		List<String> out = new ArrayList<>();
		for (AnnotationNode a : annotations(mixin.invisibleAnnotations, mixin.visibleAnnotations)) {
			if (!a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) continue;
			Object v = value(a, "value");
			if (v instanceof List<?> l) for (Object o : l) if (o instanceof Type t) out.add(t.getInternalName());
			for (String s : strings(value(a, "targets"))) out.add(s.replace('.', '/'));
		}
		return out;
	}

	private static List<AnnotationNode> annotations(MethodNode m) {
		return annotations(m.invisibleAnnotations, m.visibleAnnotations);
	}

	private static List<AnnotationNode> annotations(List<AnnotationNode> a, List<AnnotationNode> b) {
		List<AnnotationNode> out = new ArrayList<>();
		if (a != null) out.addAll(a);
		if (b != null) out.addAll(b);
		return out;
	}

	private static Object value(AnnotationNode a, String key) {
		if (a.values == null) return null;
		for (int i = 0; i + 1 < a.values.size(); i += 2) if (key.equals(a.values.get(i))) return a.values.get(i + 1);
		return null;
	}

	private static List<String> strings(Object v) {
		List<String> out = new ArrayList<>();
		if (v instanceof String s) out.add(s);
		else if (v instanceof List<?> l) for (Object o : l) if (o instanceof String s) out.add(s);
		return out;
	}

	private static ClassNode node(String internalName) {
		try {
			byte[] b = read(internalName + ".class");
			if (b == null) return null;
			ClassNode n = new ClassNode();
			new ClassReader(b).accept(n, 0);
			return n;
		} catch (Exception e) {
			return null;
		}
	}

	private static byte[] read(String path) throws java.io.IOException {
		ClassLoader cl = MixinCheck.class.getClassLoader();
		try (InputStream in = cl.getResourceAsStream(path)) {
			return in == null ? null : in.readAllBytes();
		}
	}

	private static void log(String msg, Object... args) {
		PackMixerClient.LOGGER.info("autotest: " + msg, args);
	}

	private MixinCheck() {
	}
}
