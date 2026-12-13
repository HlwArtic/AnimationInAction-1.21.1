package com.artic.aia;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tiny reader/writer for the same "category { S:key=value }" layout the Forge version used. */
public final class CfgFile {
    private final File file;
    private final Map<String, Map<String, String>> values = new LinkedHashMap<String, Map<String, String>>();
    private final Map<String, Map<String, String>> comments = new HashMap<String, Map<String, String>>();

    CfgFile(File file) {
        this.file = file;
        read();
    }

    private void read() {
        if (!file.isFile()) return;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8));
            String section = null;
            String line;
            while ((line = r.readLine()) != null) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                if (t.endsWith("{")) {
                    section = t.substring(0, t.length() - 1).trim();
                    if (!values.containsKey(section)) values.put(section, new LinkedHashMap<String, String>());
                    continue;
                }
                if (t.equals("}")) { section = null; continue; }
                if (section == null) continue;
                int eq = t.indexOf('=');
                if (eq < 0) continue;
                String k = t.substring(0, eq).trim();
                if (k.length() >= 2 && k.charAt(1) == ':') k = k.substring(2);
                values.get(section).put(k, t.substring(eq + 1).trim());
            }
        } catch (IOException ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (IOException ignored) {}
        }
    }

    synchronized String getString(String category, String key, String def, String comment) {
        Map<String, String> m = values.get(category);
        if (m == null) { m = new LinkedHashMap<String, String>(); values.put(category, m); }
        String v = m.get(key);
        if (v == null) { v = def; m.put(key, v); }
        if (comment != null) {
            Map<String, String> c = comments.get(category);
            if (c == null) { c = new HashMap<String, String>(); comments.put(category, c); }
            c.put(key, comment);
        }
        return v;
    }

    synchronized void set(String category, String key, String value) {
        Map<String, String> m = values.get(category);
        if (m == null) { m = new LinkedHashMap<String, String>(); values.put(category, m); }
        m.put(key, value);
    }

    synchronized void save() {
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        Writer w = null;
        try {
            w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);
            w.write("# Configuration file\n\n");
            for (Map.Entry<String, Map<String, String>> sec : values.entrySet()) {
                w.write(sec.getKey() + " {\n");
                Map<String, String> c = comments.get(sec.getKey());
                for (Map.Entry<String, String> e : sec.getValue().entrySet()) {
                    String cm = c == null ? null : c.get(e.getKey());
                    if (cm != null) w.write("    # " + cm.replace('\n', ' ') + "\n");
                    w.write("    S:" + e.getKey() + "=" + e.getValue() + "\n");
                }
                w.write("}\n\n");
            }
        } catch (IOException ignored) {
        } finally {
            if (w != null) try { w.close(); } catch (IOException ignored) {}
        }
    }
}
