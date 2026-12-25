package com.cobbleversemenu.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Agrupa los items del juego en las categorias del menu segun assets/cobbleverse_menu/menu/categories.json.
 * La primera categoria cuyo patron coincide gana; lo que no coincide va a "bag" (Mochila).
 */
public final class Categories {
    public static final class Node {
        public String name;
        public String icon;
        public String leaf;
        public String tex;
        public final List<String> names = new ArrayList<>();
        public final List<Node> children = new ArrayList<>();
    }

    private record Cat(String id, List<Pattern> match, List<Pattern> exclude) {
        boolean matches(String full) {
            for (Pattern p : exclude) if (p.matcher(full).matches()) return false;
            for (Pattern p : match) if (p.matcher(full).matches()) return true;
            return false;
        }
    }

    private static boolean loaded;
    private static final List<Cat> CATS = new ArrayList<>();
    private static final List<Node> TREE = new ArrayList<>();
    private static final Set<String> NAMESPACES = new HashSet<>();
    private static final Map<String, List<Item>> BY = new HashMap<>();
    private static final List<Item> ALL = new ArrayList<>();
    private static final Map<Item, ItemStack> STACKS = new HashMap<>();

    private Categories() {}

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        JsonObject j = Res.json("menu/categories.json");
        if (j == null) return;
        for (JsonElement e : j.getAsJsonArray("namespaces")) NAMESPACES.add(e.getAsString());
        for (JsonElement e : j.getAsJsonArray("categories")) {
            JsonObject o = e.getAsJsonObject();
            String id = o.get("id").getAsString();
            CATS.add(new Cat(id, globs(o, "match"), globs(o, "exclude")));
            BY.put(id, new ArrayList<>());
        }
        for (JsonElement e : j.getAsJsonArray("tree")) TREE.add(node(e.getAsJsonObject()));

        for (Item item : Registries.ITEM) {
            Identifier id = Registries.ITEM.getId(item);
            if (!NAMESPACES.contains(id.getNamespace())) continue;
            String full = id.toString();
            String cat = "bag";
            for (Cat c : CATS) {
                if (c.matches(full)) {
                    cat = c.id();
                    break;
                }
            }
            BY.computeIfAbsent(cat, k -> new ArrayList<>()).add(item);
            ALL.add(item);
        }
        Comparator<Item> byId = Comparator.comparing(i -> Registries.ITEM.getId(i).toString());
        for (List<Item> l : BY.values()) l.sort(byId);
        ALL.sort(byId);
    }

    private static List<Pattern> globs(JsonObject o, String key) {
        List<Pattern> out = new ArrayList<>();
        if (!o.has(key)) return out;
        JsonArray a = o.getAsJsonArray(key);
        for (JsonElement e : a) out.add(glob(e.getAsString()));
        return out;
    }

    private static Pattern glob(String g) {
        StringBuilder sb = new StringBuilder();
        String[] parts = g.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(".*");
            sb.append(Pattern.quote(parts[i]));
        }
        return Pattern.compile(sb.toString());
    }

    private static Node node(JsonObject o) {
        Node n = new Node();
        n.name = o.get("name").getAsString();
        n.icon = o.has("icon") ? o.get("icon").getAsString() : "minecraft:paper";
        n.tex = o.has("tex") ? o.get("tex").getAsString() : null;
        n.leaf = o.has("leaf") ? o.get("leaf").getAsString() : null;
        if (o.has("names")) for (JsonElement e : o.getAsJsonArray("names")) n.names.add(e.getAsString());
        if (o.has("children")) for (JsonElement e : o.getAsJsonArray("children")) n.children.add(node(e.getAsJsonObject()));
        return n;
    }

    public static List<Node> tree() {
        load();
        return TREE;
    }

    /** Items de una categoria (o de todas sus subcategorias). */
    public static List<Item> items(Node n) {
        load();
        if (n == null) return ALL;
        List<Item> out = new ArrayList<>();
        if (n.leaf != null) out.addAll(BY.getOrDefault(n.leaf, List.of()));
        if (!n.names.isEmpty()) out.addAll(byNames(n));
        for (Node c : n.children) out.addAll(items(c));
        return out;
    }

    private static Map<String, Item> nameIndex;
    private static final Map<Node, List<Item>> NAMED = new HashMap<>();

    private static String key(String s) {
        return Res.norm(s).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static synchronized Map<String, Item> nameIndex() {
        if (nameIndex != null) return nameIndex;
        nameIndex = new HashMap<>();
        List<Item> all = new ArrayList<>();
        for (Item item : Registries.ITEM) if (!Registries.ITEM.getId(item).getNamespace().equals("minecraft")) all.add(item);
        // cobblemon primero, para que gane si hay nombres repetidos en otros mods
        all.sort(Comparator.comparing((Item i) -> !Registries.ITEM.getId(i).getNamespace().equals("cobblemon"))
                .thenComparing(i -> Registries.ITEM.getId(i).toString()));
        for (Item item : all) nameIndex.putIfAbsent(key(stack(item).getName().getString()), item);
        return nameIndex;
    }

    private static int lev(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            }
            prev = cur;
        }
        return prev[b.length()];
    }

    /** "namespace:ruta": exacto o, si el id tiene una errata, el mas parecido del mismo namespace (hasta 3 cambios). */
    private static Item byId(String full) {
        Identifier ident = Identifier.tryParse(full.trim());
        if (ident == null) return null;
        Optional<Item> it = Registries.ITEM.getOrEmpty(ident);
        if (it.isPresent()) return it.get();
        Item best = null;
        int bd = 4;
        for (Item item : Registries.ITEM) {
            Identifier id = Registries.ITEM.getId(item);
            if (!id.getNamespace().equals(ident.getNamespace())) continue;
            int d = lev(id.getPath(), ident.getPath());
            if (d < bd) {
                bd = d;
                best = item;
            }
        }
        return best;
    }

    private static Item resolve(String name) {
        if (name.indexOf(':') > 0) return byId(name);
        Map<String, Item> idx = nameIndex();
        String k = key(name);
        Item it = idx.get(k);
        if (it != null) return it;
        // plurales de la lista ("Bayas X", "Teralitos X") frente al nombre en singular del juego
        int sp = k.indexOf(' ');
        if (sp > 1 && k.charAt(sp - 1) == 's') {
            it = idx.get(k.substring(0, sp - 1) + k.substring(sp));
            if (it != null) return it;
        }
        return null;
    }

    /** Objeto por nombre localizado (admite plural en la ultima palabra); null si no existe. */
    public static Item itemByName(String name) {
        Item it = resolve(name);
        if (it == null) {
            String k = key(name);
            if (k.endsWith("s")) it = nameIndex().get(k.substring(0, k.length() - 1));
        }
        return it;
    }

    private static List<Item> byNames(Node n) {
        return NAMED.computeIfAbsent(n, k -> {
            List<Item> out = new ArrayList<>();
            List<String> miss = new ArrayList<>();
            for (String nm : n.names) {
                Item it = resolve(nm);
                if (it == null) miss.add(nm);
                else if (!out.contains(it)) out.add(it);
            }
            if (!miss.isEmpty()) {
                org.slf4j.LoggerFactory.getLogger("cobbleverse_menu").info("Items sin coincidencia en '{}': {}", n.name, miss);
            }
            return out;
        });
    }

    /** Busqueda global por nombre o id. */
    public static List<Item> search(String query) {
        load();
        String[] terms = Res.norm(query.trim()).split("\\s+");
        List<Item> exact = new ArrayList<>();
        List<Item> rest = new ArrayList<>();
        for (Item item : ALL) {
            String name = Res.norm(stack(item).getName().getString());
            String id = Res.norm(Registries.ITEM.getId(item).getPath());
            boolean inName = true;
            boolean inAny = true;
            for (String t : terms) {
                if (t.isEmpty()) continue;
                if (!name.contains(t)) inName = false;
                if (!name.contains(t) && !id.contains(t)) inAny = false;
            }
            if (inName) exact.add(item);
            else if (inAny) rest.add(item);
        }
        exact.addAll(rest);
        return exact;
    }

    public static ItemStack stack(Item item) {
        return STACKS.computeIfAbsent(item, Item::getDefaultStack);
    }

    /** ItemStack a partir de "namespace:ruta"; si no existe devuelve un papel. */
    public static ItemStack stackOf(String id) {
        for (String alt : id.split("\\|")) {
            Identifier ident = Identifier.tryParse(alt.trim());
            if (ident != null) {
                Optional<Item> it = Registries.ITEM.getOrEmpty(ident);
                if (it.isPresent()) return stack(it.get());
            }
        }
        return stack(Items.PAPER);
    }
}
