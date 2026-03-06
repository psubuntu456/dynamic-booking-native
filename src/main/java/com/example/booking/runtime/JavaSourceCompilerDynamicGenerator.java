package com.example.booking.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import javax.tools.StandardJavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// A minimal runtime Java source compiler that emits a POJO class for top-level fields.
public class JavaSourceCompilerDynamicGenerator {

    private final Path compileDir;

    public JavaSourceCompilerDynamicGenerator() throws IOException {
        this.compileDir = Files.createTempDirectory("dyn-src-");
        this.compileDir.toFile().deleteOnExit();
    }

    public Class<?> generateForJson(JsonNode node, String fullClassName) throws Exception {
        // If class already exists in system classloader, return it
        try {
            return Class.forName(fullClassName);
        } catch (ClassNotFoundException ignored) {}

        String packageName = "com.example.runtime";
        String simpleName = fullClassName.substring(fullClassName.lastIndexOf('.') + 1);
        String src = generateSource(packageName, simpleName, node);

        Path srcFile = writeSourceFile(packageName, simpleName, src);
        compileSource(srcFile);
        URLClassLoader loader = new URLClassLoader(new URL[]{compileDir.toUri().toURL()}, getClass().getClassLoader());
        return loader.loadClass(packageName + "." + simpleName);
    }

    private Path writeSourceFile(String pkg, String name, String src) throws IOException {
        Path pkgDir = compileDir.resolve(pkg.replace('.', '/'));
        Files.createDirectories(pkgDir);
        Path f = pkgDir.resolve(name + ".java");
        Files.writeString(f, src);
        return f;
    }

    private void compileSource(Path srcFile) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("No system JavaCompiler available; run with a JDK, not a JRE");
        StandardJavaFileManager fm = compiler.getStandardFileManager(null, Locale.getDefault(), null);
        Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromFiles(List.of(srcFile.toFile()));
        List<String> opts = new ArrayList<>();
        opts.add("-d"); opts.add(compileDir.toAbsolutePath().toString());
        JavaCompiler.CompilationTask task = compiler.getTask(null, fm, null, opts, null, units);
        Boolean ok = task.call();
        fm.close();
        if (!Boolean.TRUE.equals(ok)) throw new IllegalStateException("Compilation failed for " + srcFile);
    }

    private String generateSource(String pkg, String className, JsonNode node) {
        StringBuilder sb = new StringBuilder();
        sb.append("package ").append(pkg).append(";\n\n");
        sb.append("import com.fasterxml.jackson.annotation.JsonProperty;\n");
        sb.append("import com.fasterxml.jackson.databind.JsonNode;\n");
        sb.append("import java.util.Objects;\n\n");
        sb.append("public class ").append(className).append(" {\n\n");

        List<Map.Entry<String, String>> fields = new ArrayList<>();
+        Iterator<String> fn = node.fieldNames();
+        while (fn.hasNext()) {
+            String n = fn.next();
+            fields.add(Map.entry(n, typeFor(node.get(n))));
+        }

        for (var f : fields) {
            sb.append("    @JsonProperty(\"").append(f.getKey()).append("\")\n");
            sb.append("    private ").append(f.getValue()).append(" ").append(f.getKey()).append(";\n\n");
        }

        // getters and setters
        for (var f : fields) {
            String key = f.getKey();
            String type = f.getValue();
            String cap = Character.toUpperCase(key.charAt(0)) + key.substring(1);
            sb.append("    public ").append(type).append(" get").append(cap).append("() { return this.").append(key).append("; }\n\n");
            sb.append("    public void set").append(cap).append("(").append(type).append(" v) { this.").append(key).append(" = v; }\n\n");
        }

        sb.append("}\n");
        return sb.toString();
    }

    private String typeFor(JsonNode n) {
        if (n.isNumber()) return "java.lang.Number";
        if (n.isBoolean()) return "java.lang.Boolean";
        if (n.isTextual()) return "java.lang.String";
        return "com.fasterxml.jackson.databind.JsonNode";
    }
}
