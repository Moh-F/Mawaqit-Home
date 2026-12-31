import com.sun.source.tree.*;
import com.sun.source.util.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import javax.tools.*;

/**
 * Checks the languages of the Android app:  java tools/i18n/Check.java   (in the repository root)
 * Every Arabic text in the code must be inside I18n.t / ctx / table (or marked with I18n.ar), and assets/i18n/*.json
 * must translate each of them with the same placeholders and the same marks that the menus read.
 * With "list" it prints the texts as JSON instead: the keys for a new translation file.
 */
public class Check {
    static final Pattern AR = Pattern.compile("[\u0620-\u063F\u0641-\u064A]");
    /** Constants that hold no text of the app: page scripts, the Arabic surah names sent to Home Assistant. */
    static final Set<String> SKIP = new HashSet<>(Arrays.asList("JS_STATE", "SURAHS_AR"));
    static final Map<String, String> keys = new LinkedHashMap<>();       // key -> where
    static final List<String> errors = new ArrayList<>();

    static String text(Tree t) {
        while (t instanceof ParenthesizedTree) t = ((ParenthesizedTree) t).getExpression();
        if (t instanceof LiteralTree) return String.valueOf(((LiteralTree) t).getValue());
        if (t.getKind() == Tree.Kind.PLUS) {
            String a = text(((BinaryTree) t).getLeftOperand()), b = text(((BinaryTree) t).getRightOperand());
            return a == null || b == null ? null : a + b;
        }
        return null;
    }

    static class V extends TreeScanner<Void, String> {
        final String file; final LineMap lines; final CompilationUnitTree cu; final SourcePositions pos;
        V(CompilationUnitTree cu, SourcePositions pos) {
            this.cu = cu; this.pos = pos; lines = cu.getLineMap();
            file = Paths.get(cu.getSourceFile().toUri()).getFileName().toString();
        }
        String at(Tree t) { return file + ":" + lines.getLineNumber(pos.getStartPosition(cu, t)); }
        void key(String k, Tree t) { if (AR.matcher(k).find()) keys.putIfAbsent(k, at(t)); }

        @Override public Void visitVariable(VariableTree t, String c) {
            return SKIP.contains(t.getName().toString()) ? null : super.visitVariable(t, c);
        }

        /** c = null: plain code; else inside I18n.table, with its context before the "|". */
        @Override public Void visitMethodInvocation(MethodInvocationTree t, String c) {
            String f = t.getMethodSelect().toString();
            List<? extends ExpressionTree> a = t.getArguments();
            if (f.equals("I18n.ar") || f.equals("ar") || f.startsWith("AppLog.")) return null;
            if (f.equals("I18n.t") || f.equals("I18n.ctx")) {
                int i = f.equals("I18n.t") ? 0 : 1;
                String k = text(a.get(i));
                if (k == null) errors.add(at(t) + " the text is not a constant");
                else key(i == 0 ? k : text(a.get(0)) + "|" + k, t);
                for (ExpressionTree e : a.subList(i + 1, a.size())) scan(e, c);
                return null;
            }
            if (f.equals("I18n.table")) {
                String x = a.size() == 2 ? text(a.get(0)) + "|" : "";
                if (x.equals("surah|")) surahs(x, t); else scan(a.get(a.size() - 1), x);
                return null;
            }
            return super.visitMethodInvocation(t, c);
        }

        void surahs(String x, Tree at) {
            cu.accept(new TreeScanner<Void, Void>() {
                @Override public Void visitVariable(VariableTree v, Void n) {
                    if (v.getName().contentEquals("SURAHS_AR"))
                        for (ExpressionTree e : ((NewArrayTree) v.getInitializer()).getInitializers()) key(x + text(e), at);
                    return super.visitVariable(v, n);
                }
            }, null);
        }

        @Override public Void visitBinary(BinaryTree t, String c) {
            String s = c == null ? null : text(t);
            if (s == null) return super.visitBinary(t, c);
            key(c + s, t);
            return null;
        }

        @Override public Void visitLiteral(LiteralTree t, String c) {
            if (!(t.getValue() instanceof String) || !AR.matcher((String) t.getValue()).find()) return null;
            if (c == null) errors.add(at(t) + " not wrapped in I18n.t: " + t.getValue());
            else key(c + t.getValue(), t);
            return null;
        }
    }

    static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    static Map<String, String> read(Path p) throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        Matcher x = Pattern.compile("^\\s*\"((?:[^\"\\\\]|\\\\.)*)\": \"((?:[^\"\\\\]|\\\\.)*)\",?$").matcher("");
        for (String l : Files.readAllLines(p, StandardCharsets.UTF_8)) {
            if (l.equals("{") || l.equals("}")) continue;
            if (!x.reset(l).matches()) { errors.add(p.getFileName() + " cannot read: " + l); continue; }
            if (m.put(plain(x.group(1)), plain(x.group(2))) != null) errors.add(p.getFileName() + " twice: " + x.group(1));
        }
        return m;
    }

    static String plain(String s) { return s.replaceAll("\\\\n", "\n").replaceAll("\\\\([\"\\\\/])", "$1"); }

    static List<String> all(String re, String s) {
        List<String> l = new ArrayList<>();
        for (Matcher m = Pattern.compile(re).matcher(s); m.find(); ) l.add(m.group());
        Collections.sort(l);
        return l;
    }

    public static void main(String[] args) throws Exception {
        Path src = Paths.get("app/src/main/java"), assets = Paths.get("app/src/main/assets/i18n");
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        StandardJavaFileManager fm = jc.getStandardFileManager(null, null, StandardCharsets.UTF_8);
        List<java.io.File> files;
        try (Stream<Path> w = Files.walk(src)) {
            files = w.filter(p -> p.toString().endsWith(".java")).sorted().map(Path::toFile).collect(Collectors.toList());
        }
        JavacTask task = (JavacTask) jc.getTask(null, fm, null, Arrays.asList("-proc:none"), null, fm.getJavaFileObjectsFromFiles(files));
        SourcePositions pos = Trees.instance(task).getSourcePositions();
        for (CompilationUnitTree cu : task.parse()) new V(cu, pos).scan(cu, null);
        if (args.length > 0 && args[0].equals("list")) {
            System.out.write(keys.keySet().stream().map(k -> "  " + quote(k)).collect(Collectors.joining(",\n", "[\n", "\n]\n"))
                    .getBytes(StandardCharsets.UTF_8));
            System.out.flush();
            return;
        }
        for (String code : new String[]{"de", "en"}) {
            Map<String, String> m = read(assets.resolve(code + ".json"));
            for (Map.Entry<String, String> e : keys.entrySet()) {
                String k = e.getKey(), v = m.remove(k), where = code + " " + e.getValue() + " ";
                if (v == null || v.trim().isEmpty()) { errors.add(where + "no translation: " + k); continue; }
                if (AR.matcher(v).find() && !k.contains("Language")) errors.add(where + "still Arabic: " + v);
                if (!all("\\{\\d+\\}", k).equals(all("\\{\\d+\\}", v)))
                    errors.add(where + "other placeholders: " + k + " -> " + v);
                if (!all("%[.\\d]*[a-zA-Z]", k).equals(all("%[.\\d]*[a-zA-Z]", v))) errors.add(where + "other % formats: " + v);
                if (all(":  ", k).size() != all(":  ", v).size()) errors.add(where + "\":  \" splits a menu row: " + k + " -> " + v);
                if (k.startsWith("  (") != v.startsWith("  (")) errors.add(where + "must begin with \"  (\": " + v);
            }
            for (String k : m.keySet()) errors.add(code + " unused: " + k);
        }
        java.io.PrintStream out = new java.io.PrintStream(System.out, true, "UTF-8");
        for (String e : errors) out.println(e.replace("\n", "\\n"));
        out.println(keys.size() + " texts, " + errors.size() + " problems");
        if (!errors.isEmpty()) System.exit(1);
    }
}
