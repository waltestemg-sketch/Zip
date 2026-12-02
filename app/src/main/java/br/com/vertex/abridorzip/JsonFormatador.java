package br.com.vertex.abridorzip;

import android.util.JsonReader;
import android.util.JsonToken;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Transforma JSON (Takeout) em blocos "Chave: valor" fáceis de ler. Lê em fluxo, aguenta arquivos grandes. */
final class JsonFormatador {
    interface Prog {
        boolean ao(int itens, int pct);
    }

    static final int MAX_ITENS = 100000;
    private static final int MAX_CORPO = 1500;

    private static final class Cont extends FilterInputStream {
        long n;

        Cont(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) n++;
            return b;
        }

        @Override
        public int read(byte[] b, int o, int l) throws IOException {
            int r = super.read(b, o, l);
            if (r > 0) n += r;
            return r;
        }
    }

    private JsonFormatador() {
    }

    static List<Formatador.Bloco> ler(File f, Prog p) throws Exception {
        List<Formatador.Bloco> out = new ArrayList<>();
        Cont ct = new Cont(new BufferedInputStream(new FileInputStream(f), 1 << 16));
        long total = Math.max(1, f.length());
        JsonReader r = new JsonReader(new InputStreamReader(ct, "UTF-8"));
        r.setLenient(true);
        try {
            JsonToken t = r.peek();
            if (t == JsonToken.BEGIN_ARRAY) {
                r.beginArray();
                int i = 0;
                while (r.hasNext() && out.size() < MAX_ITENS) {
                    i++;
                    adicionar(out, "Item " + i, tree(r, 0));
                    if (!avisa(p, out.size(), ct.n, total)) return out;
                }
            } else if (t == JsonToken.BEGIN_OBJECT) {
                r.beginObject();
                while (r.hasNext() && out.size() < MAX_ITENS) {
                    String nome = r.nextName();
                    if (r.peek() == JsonToken.BEGIN_ARRAY) {
                        r.beginArray();
                        int i = 0;
                        while (r.hasNext() && out.size() < MAX_ITENS) {
                            i++;
                            adicionar(out, nome + " " + i, tree(r, 0));
                            if (!avisa(p, out.size(), ct.n, total)) return out;
                        }
                        if (r.hasNext() == false && out.size() < MAX_ITENS) r.endArray();
                        else break;
                    } else {
                        Object v = tree(r, 0);
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put(nome, v);
                        Formatador.Bloco b = bloco(nome, m);
                        if (b != null) out.add(b);
                    }
                }
            } else {
                adicionar(out, "Valor", tree(r, 0));
            }
        } finally {
            try {
                r.close();
            } catch (Throwable ignorado) {
            }
        }
        return out;
    }

    private static boolean avisa(Prog p, int n, long pos, long total) {
        if (p == null || n % 500 != 0) return true;
        return p.ao(n, (int) (pos * 100 / total));
    }

    private static void adicionar(List<Formatador.Bloco> out, String padrao, Object v) {
        Formatador.Bloco b = bloco(padrao, v);
        if (b != null) out.add(b);
    }

    // ---------- árvore ----------
    private static Object tree(JsonReader r, int prof) throws IOException {
        JsonToken t = r.peek();
        switch (t) {
            case BEGIN_OBJECT: {
                Map<String, Object> m = new LinkedHashMap<>();
                r.beginObject();
                while (r.hasNext()) {
                    String k = r.nextName();
                    Object v = tree(r, prof + 1);
                    m.put(k, v);
                }
                r.endObject();
                return m;
            }
            case BEGIN_ARRAY: {
                List<Object> l = new ArrayList<>();
                r.beginArray();
                while (r.hasNext()) l.add(tree(r, prof + 1));
                r.endArray();
                return l;
            }
            case STRING:
                return r.nextString();
            case NUMBER:
                return new Num(r.nextString());
            case BOOLEAN:
                return r.nextBoolean() ? "sim" : "não";
            default:
                r.nextNull();
                return null;
        }
    }

    private static final class Num {
        final String s;

        Num(String s) {
            this.s = s;
        }
    }

    // ---------- texto ----------
    private static final String[] CHAVES_TITULO = {"title", "titulo", "name", "name_full", "display_name",
            "query", "page_title", "url", "text", "value", "subject", "address", "email"};

    private static Formatador.Bloco bloco(String padrao, Object v) {
        StringBuilder sb = new StringBuilder();
        String titulo = null;
        if (v instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) v;
            for (String k : CHAVES_TITULO) {
                String s = escalar(m.get(k));
                if (s != null && !s.isEmpty()) {
                    titulo = s;
                    break;
                }
            }
        }
        emitir(v, null, 0, sb);
        String corpo = sb.toString().trim();
        if (corpo.isEmpty()) return null;
        if (corpo.length() > MAX_CORPO) corpo = corpo.substring(0, MAX_CORPO) + "\n…";
        if (titulo == null) {
            titulo = padrao;
        } else if (titulo.length() > 120) {
            titulo = titulo.substring(0, 120) + "…";
        }
        Formatador.Bloco b = new Formatador.Bloco();
        b.titulo = titulo;
        b.corpo = corpo;
        b.busca = null;
        return b;
    }

    /** Valor simples (texto) de um nó, entendendo o formato {"value": ..., "metadata": ...}. */
    private static String escalar(Object o) {
        if (o instanceof String) return ((String) o).trim();
        if (o instanceof Num) return ((Num) o).s;
        if (o instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) o;
            if (m.containsKey("value")) return escalar(m.get("value"));
        }
        return null;
    }

    private static String bonito(String k) {
        String s = k.replace('_', ' ').trim();
        if (s.isEmpty()) return k;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static boolean pareceTempo(String k) {
        String s = k.toLowerCase(Locale.ROOT);
        return s.contains("time") || s.contains("date") || s.contains("epoch") || s.contains("usec")
                || s.contains("stamp") || s.endsWith("_at") || s.contains("modified") || s.contains("created");
    }

    private static String tempo(String num) {
        try {
            double d = Double.parseDouble(num);
            long ms;
            double a = Math.abs(d);
            if (a >= 1e9 && a < 1e11) ms = (long) (d * 1000);
            else if (a >= 1e11 && a < 1e14) ms = (long) d;
            else if (a >= 1e14 && a < 1e17) ms = (long) (d / 1000);
            else return num;
            return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", new Locale("pt", "BR")).format(new Date(ms));
        } catch (Throwable t) {
            return num;
        }
    }

    private static void ind(StringBuilder sb, int n) {
        for (int i = 0; i < n; i++) sb.append("   ");
    }

    private static void emitir(Object v, String chave, int n, StringBuilder sb) {
        if (sb.length() > MAX_CORPO * 2) return;
        if (v == null) return;
        if (v instanceof String || v instanceof Num) {
            String s = v instanceof Num ? ((Num) v).s : ((String) v).trim();
            if (s.isEmpty()) return;
            if (v instanceof Num && chave != null && pareceTempo(chave)) s = tempo(s);
            ind(sb, n);
            if (chave != null) sb.append(bonito(chave)).append(": ");
            else sb.append("• ");
            sb.append(s).append('\n');
            return;
        }
        if (v instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) v;
            if (m.containsKey("value") && (m.size() == 1 || m.containsKey("metadata"))) {
                emitir(m.get("value"), chave, n, sb);
                return;
            }
            StringBuilder filho = new StringBuilder();
            int n2 = chave != null ? n + 1 : n;
            for (Map.Entry<String, Object> e : m.entrySet()) {
                if (e.getKey().equals("metadata")) continue;
                emitir(e.getValue(), e.getKey(), n2, filho);
            }
            if (filho.length() == 0) return;
            if (chave != null) {
                ind(sb, n);
                sb.append(bonito(chave)).append(":\n");
            }
            sb.append(filho);
            return;
        }
        if (v instanceof List) {
            @SuppressWarnings("unchecked")
            List<Object> l = (List<Object>) v;
            StringBuilder filho = new StringBuilder();
            int n2 = chave != null ? n + 1 : n;
            for (Object o : l) emitir(o, null, n2, filho);
            if (filho.length() == 0) return;
            if (chave != null) {
                ind(sb, n);
                sb.append(bonito(chave)).append(":\n");
            }
            sb.append(filho);
        }
    }
}
