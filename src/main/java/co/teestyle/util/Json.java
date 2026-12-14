package co.teestyle.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lector y escritor JSON mínimo (sin librerías externas).
 * Convierte texto JSON en Map, List, String, Long, Double, Boolean o null, y al revés.
 */
public final class Json {

    private Json() { }

    // ------------------------------------------------------------ escritura
    public static String escribir(Object valor) {
        StringBuilder sb = new StringBuilder();
        escribir(valor, sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void escribir(Object v, StringBuilder sb) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof JsonSerializable js) {
            escribir(js.aJson(), sb);
        } else if (v instanceof String s) {
            cadena(s, sb);
        } else if (v instanceof Enum<?> e) {
            cadena(e instanceof ConCodigo c ? c.codigo() : e.name(), sb);
        } else if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d)) sb.append((long) d); else sb.append(d);
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Map<?, ?> m) {
            sb.append('{');
            boolean primero = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!primero) sb.append(',');
                primero = false;
                cadena(String.valueOf(e.getKey()), sb);
                sb.append(':');
                escribir(e.getValue(), sb);
            }
            sb.append('}');
        } else if (v instanceof Iterable<?> it) {
            sb.append('[');
            boolean primero = true;
            for (Object o : it) {
                if (!primero) sb.append(',');
                primero = false;
                escribir(o, sb);
            }
            sb.append(']');
        } else {
            cadena(v.toString(), sb);
        }
    }

    private static void cadena(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c);
                }
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------ lectura
    public static Object leer(String texto) {
        Lector l = new Lector(texto);
        l.espacios();
        Object v = l.valor();
        l.espacios();
        if (l.pos != texto.length()) throw new IllegalArgumentException("JSON inválido: sobra texto en la posición " + l.pos);
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> leerObjeto(String texto) {
        if (texto == null || texto.isBlank()) return new LinkedHashMap<>();
        Object v = leer(texto);
        if (!(v instanceof Map)) throw new IllegalArgumentException("Se esperaba un objeto JSON");
        return (Map<String, Object>) v;
    }

    private static final class Lector {
        private final String s;
        private int pos;

        Lector(String s) { this.s = s; }

        void espacios() { while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++; }

        Object valor() {
            if (pos >= s.length()) throw error("fin inesperado");
            char c = s.charAt(pos);
            return switch (c) {
                case '{' -> objeto();
                case '[' -> arreglo();
                case '"' -> texto();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> numero();
            };
        }

        Map<String, Object> objeto() {
            Map<String, Object> m = new LinkedHashMap<>();
            pos++;
            espacios();
            if (s.charAt(pos) == '}') { pos++; return m; }
            while (true) {
                espacios();
                String k = texto();
                espacios();
                esperar(':');
                espacios();
                m.put(k, valor());
                espacios();
                char c = s.charAt(pos++);
                if (c == '}') return m;
                if (c != ',') throw error("se esperaba , o }");
            }
        }

        List<Object> arreglo() {
            List<Object> l = new ArrayList<>();
            pos++;
            espacios();
            if (s.charAt(pos) == ']') { pos++; return l; }
            while (true) {
                espacios();
                l.add(valor());
                espacios();
                char c = s.charAt(pos++);
                if (c == ']') return l;
                if (c != ',') throw error("se esperaba , o ]");
            }
        }

        String texto() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= s.length()) throw error("cadena sin cerrar");
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char e = s.charAt(pos++);
                    switch (e) {
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> { sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16)); pos += 4; }
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        Object numero() {
            int ini = pos;
            while (pos < s.length() && "+-0123456789.eE".indexOf(s.charAt(pos)) >= 0) pos++;
            String n = s.substring(ini, pos);
            if (n.isEmpty()) throw error("valor no reconocido");
            if (n.contains(".") || n.contains("e") || n.contains("E")) return Double.parseDouble(n);
            return Long.parseLong(n);
        }

        Object literal(String palabra, Object valor) {
            if (!s.startsWith(palabra, pos)) throw error("valor no reconocido");
            pos += palabra.length();
            return valor;
        }

        void esperar(char c) {
            if (pos >= s.length() || s.charAt(pos) != c) throw error("se esperaba '" + c + "'");
            pos++;
        }

        IllegalArgumentException error(String m) { return new IllegalArgumentException("JSON inválido: " + m + " (posición " + pos + ")"); }
    }

    // ------------------------------------------------------------ ayudas de lectura tipada
    public static String texto(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : String.valueOf(v);
    }

    public static String texto(Map<String, Object> m, String k, String porDefecto) {
        String v = texto(m, k);
        return v == null ? porDefecto : v;
    }

    public static long largo(Map<String, Object> m, String k, long porDefecto) {
        Object v = m.get(k);
        if (v instanceof Number n) return n.longValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return Long.MIN_VALUE; }
        }
        return porDefecto;
    }

    public static Long largoONulo(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v instanceof Number n ? n.longValue() : null;
    }

    public static boolean booleano(Map<String, Object> m, String k) {
        return Boolean.TRUE.equals(m.get(k));
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> objeto(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> lista(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v instanceof List ? (List<Map<String, Object>>) v : new ArrayList<>();
    }

    /** Construye un mapa ordenado: Json.mapa("a", 1, "b", 2). */
    public static Map<String, Object> mapa(Object... pares) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) m.put((String) pares[i], pares[i + 1]);
        return m;
    }
}
