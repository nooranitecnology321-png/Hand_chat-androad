package com.noorani.haandchat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON parser/writer (pure Java, no Android) so it can be unit-tested
 * on the JVM. Objects -> LinkedHashMap<String,Object>, arrays -> List<Object>,
 * strings -> String, numbers -> Long or Double, true/false -> Boolean, null -> null.
 */
public final class Json {
    private Json() {}

    public static final class ParseException extends Exception {
        public ParseException(String msg) { super(msg); }
    }

    // ---------- parsing ----------
    private static final class P {
        final String s; int i;
        P(String s) { this.s = s; }
        void ws() { while (i < s.length() && s.charAt(i) <= ' ') i++; }
        char peek() throws ParseException {
            ws();
            if (i >= s.length()) throw new ParseException("unexpected end");
            return s.charAt(i);
        }
        char next() throws ParseException { char c = peek(); i++; return c; }
        void expect(char c) throws ParseException {
            if (next() != c) throw new ParseException("expected " + c + " at " + i);
        }
    }

    public static Object parse(String text) throws ParseException {
        if (text == null) throw new ParseException("null text");
        P p = new P(text);
        Object v = value(p);
        p.ws();
        if (p.i != text.length()) throw new ParseException("trailing data at " + p.i);
        return v;
    }

    private static Object value(P p) throws ParseException {
        char c = p.peek();
        if (c == '{') return object(p);
        if (c == '[') return array(p);
        if (c == '"') return string(p);
        if (c == 't') { literal(p, "true"); return Boolean.TRUE; }
        if (c == 'f') { literal(p, "false"); return Boolean.FALSE; }
        if (c == 'n') { literal(p, "null"); return null; }
        return number(p);
    }

    private static void literal(P p, String lit) throws ParseException {
        if (!p.s.startsWith(lit, p.i)) throw new ParseException("bad literal at " + p.i);
        p.i += lit.length();
    }

    private static Map<String, Object> object(P p) throws ParseException {
        p.expect('{');
        Map<String, Object> m = new LinkedHashMap<>();
        if (p.peek() == '}') { p.i++; return m; }
        while (true) {
            String k = string(p);
            p.expect(':');
            m.put(k, value(p));
            char c = p.next();
            if (c == '}') return m;
            if (c != ',') throw new ParseException("expected , or } at " + p.i);
        }
    }

    private static List<Object> array(P p) throws ParseException {
        p.expect('[');
        List<Object> l = new ArrayList<>();
        if (p.peek() == ']') { p.i++; return l; }
        while (true) {
            l.add(value(p));
            char c = p.next();
            if (c == ']') return l;
            if (c != ',') throw new ParseException("expected , or ] at " + p.i);
        }
    }

    private static String string(P p) throws ParseException {
        p.expect('"');
        StringBuilder b = new StringBuilder();
        while (true) {
            if (p.i >= p.s.length()) throw new ParseException("unterminated string");
            char c = p.s.charAt(p.i++);
            if (c == '"') return b.toString();
            if (c == '\\') {
                if (p.i >= p.s.length()) throw new ParseException("bad escape");
                char e = p.s.charAt(p.i++);
                switch (e) {
                    case '"': b.append('"'); break;
                    case '\\': b.append('\\'); break;
                    case '/': b.append('/'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'n': b.append('\n'); break;
                    case 'r': b.append('\r'); break;
                    case 't': b.append('\t'); break;
                    case 'u': {
                        if (p.i + 4 > p.s.length()) throw new ParseException("bad \\u");
                        int code;
                        try { code = Integer.parseInt(p.s.substring(p.i, p.i + 4), 16); }
                        catch (NumberFormatException ex) { throw new ParseException("bad \\u"); }
                        p.i += 4;
                        // surrogate pair
                        if (Character.isHighSurrogate((char) code)
                                && p.i + 6 <= p.s.length()
                                && p.s.charAt(p.i) == '\\' && p.s.charAt(p.i + 1) == 'u') {
                            try {
                                int lo = Integer.parseInt(p.s.substring(p.i + 2, p.i + 6), 16);
                                if (Character.isLowSurrogate((char) lo)) {
                                    b.append((char) code).append((char) lo);
                                    p.i += 6;
                                    break;
                                }
                            } catch (NumberFormatException ignored) { }
                        }
                        b.append((char) code);
                        break;
                    }
                    default: throw new ParseException("bad escape \\" + e);
                }
            } else {
                b.append(c);
            }
        }
    }

    private static Object number(P p) throws ParseException {
        int start = p.i;
        if (p.i < p.s.length() && p.s.charAt(p.i) == '-') p.i++;
        boolean dbl = false;
        while (p.i < p.s.length()) {
            char c = p.s.charAt(p.i);
            if (c >= '0' && c <= '9') { p.i++; }
            else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                if (c == '.' || c == 'e' || c == 'E') dbl = true;
                p.i++;
            } else break;
        }
        if (start == p.i) throw new ParseException("bad value at " + start);
        String n = p.s.substring(start, p.i);
        try {
            return dbl ? (Object) Double.valueOf(n) : (Object) Long.valueOf(n);
        } catch (NumberFormatException e) {
            try { return Double.valueOf(n); }
            catch (NumberFormatException e2) { throw new ParseException("bad number " + n); }
        }
    }

    // ---------- writing ----------
    public static String write(Object v) {
        StringBuilder b = new StringBuilder();
        writeInto(b, v);
        return b.toString();
    }

    private static void writeInto(StringBuilder b, Object v) {
        if (v == null) { b.append("null"); return; }
        if (v instanceof String) { writeString(b, (String) v); return; }
        if (v instanceof Boolean || v instanceof Number) { b.append(v.toString()); return; }
        if (v instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) b.append(',');
                first = false;
                writeString(b, String.valueOf(e.getKey()));
                b.append(':');
                writeInto(b, e.getValue());
            }
            b.append('}');
            return;
        }
        if (v instanceof List) {
            b.append('[');
            boolean first = true;
            for (Object o : (List<?>) v) {
                if (!first) b.append(',');
                first = false;
                writeInto(b, o);
            }
            b.append(']');
            return;
        }
        writeString(b, String.valueOf(v));
    }

    private static void writeString(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        b.append('"');
    }

    // ---------- typed accessors (tolerant of missing/wrong types) ----------
    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object v) {
        return v instanceof Map ? (Map<String, Object>) v : new LinkedHashMap<String, Object>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object v) {
        return v instanceof List ? (List<Object>) v : new ArrayList<Object>();
    }

    public static String str(Map<String, Object> m, String key) {
        Object v = m == null ? null : m.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    /** First non-empty string among keys (for server fields with several possible names). */
    public static String strAny(Map<String, Object> m, String... keys) {
        for (String k : keys) {
            String v = str(m, k);
            if (!v.isEmpty() && !"null".equals(v)) return v;
        }
        return "";
    }

    public static boolean bool(Map<String, Object> m, String key) {
        Object v = m == null ? null : m.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        if (v instanceof String) {
            String s = ((String) v).trim().toLowerCase();
            return s.equals("true") || s.equals("1") || s.equals("yes")
                    || s.equals("manual") || s.equals("on");
        }
        return false;
    }

    public static boolean has(Map<String, Object> m, String key) {
        return m != null && m.get(key) != null;
    }

    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
