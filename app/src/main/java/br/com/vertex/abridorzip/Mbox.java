package br.com.vertex.abridorzip;

import android.text.Html;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Leitor de arquivos .mbox (e-mails do Gmail no Google Takeout). */
final class Mbox {
    static final class Msg {
        long ini, fim, ts;
        String de = "", para = "", assunto = "", data = "", busca = "";
    }

    interface Prog {
        /** Retorna false para parar a leitura. */
        boolean ao(int n, long pos);
    }

    private static final Charset L1 = Charset.forName("ISO-8859-1");
    private static final long MAX_LER = 8L * 1024 * 1024;

    private Mbox() {
    }

    // ---------- índice ----------
    static List<Msg> indexar(File f, Prog p) throws Exception {
        List<Msg> out = new ArrayList<>();
        InputStream in = new java.io.FileInputStream(f);
        try {
            byte[] buf = new byte[1 << 16];
            int bl = 0, bp = 0;
            byte[] lb = new byte[8192];
            long pos = 0;
            Msg cur = null;
            boolean ant = true, emHeader = false;
            String hk = null;
            StringBuilder hv = null;
            boolean acabou = false;
            while (!acabou) {
                int len = 0;
                long lineStart = pos;
                boolean viuNl = false;
                while (true) {
                    if (bp >= bl) {
                        bl = in.read(buf, 0, buf.length);
                        bp = 0;
                        if (bl <= 0) {
                            acabou = true;
                            bl = 0;
                            break;
                        }
                    }
                    byte c = buf[bp++];
                    pos++;
                    if (c == '\n') {
                        viuNl = true;
                        break;
                    }
                    if (len < lb.length) lb[len++] = c;
                }
                if (acabou && len == 0 && !viuNl) break;
                if (len > 0 && lb[len - 1] == '\r') len--;
                boolean vazia = len == 0;
                boolean isFrom = ant && len >= 5 && lb[0] == 'F' && lb[1] == 'r' && lb[2] == 'o'
                        && lb[3] == 'm' && lb[4] == ' ';
                if (isFrom) {
                    if (cur != null) {
                        guardar(cur, hk, hv);
                        cur.fim = lineStart;
                    }
                    cur = new Msg();
                    cur.ini = lineStart;
                    out.add(cur);
                    emHeader = true;
                    hk = null;
                    hv = null;
                    if (p != null && out.size() % 200 == 0 && !p.ao(out.size(), pos)) return out;
                } else if (cur != null && emHeader) {
                    if (vazia) {
                        guardar(cur, hk, hv);
                        hk = null;
                        hv = null;
                        emHeader = false;
                    } else {
                        String ln = new String(lb, 0, len, L1);
                        if ((ln.charAt(0) == ' ' || ln.charAt(0) == '\t') && hv != null) {
                            hv.append(' ').append(ln.trim());
                        } else {
                            guardar(cur, hk, hv);
                            int i = ln.indexOf(':');
                            if (i > 0) {
                                hk = ln.substring(0, i).toLowerCase(Locale.ROOT);
                                hv = new StringBuilder(ln.substring(i + 1).trim());
                            } else {
                                hk = null;
                                hv = null;
                            }
                        }
                    }
                }
                ant = vazia;
            }
            if (cur != null) {
                guardar(cur, hk, hv);
                cur.fim = pos;
            }
        } finally {
            in.close();
        }
        for (Msg m : out) {
            m.busca = (m.assunto + " " + m.de + " " + m.para).toLowerCase(Locale.ROOT);
        }
        return out;
    }

    private static void guardar(Msg m, String k, StringBuilder v) {
        if (m == null || k == null || v == null) return;
        String s = v.toString();
        if (k.equals("from")) m.de = limpaCab(s);
        else if (k.equals("to")) m.para = limpaCab(s);
        else if (k.equals("subject")) m.assunto = limpaCab(s);
        else if (k.equals("date")) {
            m.ts = parseData(s);
            m.data = m.ts > 0 ? new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR")).format(new Date(m.ts)) : s;
        }
    }

    private static long parseData(String s) {
        String d = s.replaceAll("\\s*\\(.*\\)\\s*$", "").trim();
        String[] fm = {"EEE, d MMM yyyy HH:mm:ss Z", "d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm Z"};
        for (String f : fm) {
            try {
                Date dt = new SimpleDateFormat(f, Locale.ENGLISH).parse(d);
                if (dt != null) return dt.getTime();
            } catch (Throwable ignorado) {
            }
        }
        return 0;
    }

    // ---------- decodificação ----------
    private static final Pattern PALAVRA = Pattern.compile("=\\?([^?]+)\\?([bBqQ])\\?([^?]*)\\?=");

    static String limpaCab(String s) {
        if (s == null) return "";
        String x = s.replaceAll("(\\?=)\\s+(=\\?)", "$1$2");
        Matcher m = PALAVRA.matcher(x);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String r;
            try {
                Charset cs = charset(m.group(1));
                byte[] bytes;
                if (m.group(2).equalsIgnoreCase("B")) {
                    bytes = Base64.decode(m.group(3), Base64.DEFAULT);
                } else {
                    bytes = qp(m.group(3).replace('_', ' '));
                }
                r = new String(bytes, cs);
            } catch (Throwable t) {
                r = m.group(0);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return utf8Se(sb.toString()).trim();
    }

    private static String utf8Se(String s) {
        boolean alto = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c > 255) return s;
            if (c > 127) alto = true;
        }
        if (!alto) return s;
        String t = new String(s.getBytes(L1), Charset.forName("UTF-8"));
        return t.indexOf('\uFFFD') >= 0 ? s : t;
    }

    private static Charset charset(String n) {
        try {
            if (n == null || n.trim().isEmpty()) return Charset.forName("UTF-8");
            return Charset.forName(n.trim().replace("\"", ""));
        } catch (Throwable t) {
            return Charset.forName("UTF-8");
        }
    }

    private static byte[] qp(String s) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(s.length());
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c == '=' && i + 1 < n) {
                char a = s.charAt(i + 1);
                if (a == '\n') {
                    i += 1;
                    continue;
                }
                if (a == '\r') {
                    i += (i + 2 < n && s.charAt(i + 2) == '\n') ? 2 : 1;
                    continue;
                }
                if (i + 2 < n) {
                    int h = Character.digit(a, 16), l = Character.digit(s.charAt(i + 2), 16);
                    if (h >= 0 && l >= 0) {
                        o.write(h * 16 + l);
                        i += 2;
                        continue;
                    }
                }
            }
            o.write(c & 0xFF);
        }
        return o.toByteArray();
    }

    // ---------- leitura de uma mensagem ----------
    static final class Conteudo {
        String cabecalho = "";
        String corpo = "";
        List<String> anexos = new ArrayList<>();
        boolean cortado;
    }

    private static final class Out {
        StringBuilder plain = new StringBuilder();
        StringBuilder html = new StringBuilder();
        List<String> anexos = new ArrayList<>();
    }

    static Conteudo ler(File f, Msg m) throws Exception {
        long n = Math.min(m.fim - m.ini, MAX_LER);
        byte[] b = new byte[(int) n];
        RandomAccessFile raf = new RandomAccessFile(f, "r");
        try {
            raf.seek(m.ini);
            raf.readFully(b);
        } finally {
            raf.close();
        }
        String s = new String(b, L1);
        int nl = s.indexOf('\n');
        s = nl < 0 ? "" : s.substring(nl + 1);
        Out o = new Out();
        parte(s, o, 0);
        Conteudo c = new Conteudo();
        c.cortado = (m.fim - m.ini) > MAX_LER;
        c.anexos = o.anexos;
        String corpo = o.plain.toString().trim();
        if (corpo.isEmpty()) corpo = o.html.toString().trim();
        c.corpo = corpo;
        StringBuilder cab = new StringBuilder();
        cab.append("De: ").append(m.de).append('\n');
        if (!m.para.isEmpty()) cab.append("Para: ").append(m.para).append('\n');
        if (!m.data.isEmpty()) cab.append("Data: ").append(m.data).append('\n');
        c.cabecalho = cab.toString().trim();
        return c;
    }

    private static int fimCab(String s) {
        if (s.startsWith("\r\n") || s.startsWith("\n")) return 0;
        int a = s.indexOf("\r\n\r\n");
        int b = s.indexOf("\n\n");
        if (a < 0) return b;
        if (b < 0) return a;
        return Math.min(a, b);
    }

    private static String param(String v, String nome) {
        if (v == null) return null;
        Matcher m = Pattern.compile(nome + "\\s*=\\s*(\"([^\"]*)\"|[^;\\s]*)", Pattern.CASE_INSENSITIVE).matcher(v);
        if (!m.find()) return null;
        return m.group(2) != null ? m.group(2) : m.group(1);
    }

    private static void parte(String s, Out o, int prof) {
        if (prof > 8) return;
        int he = fimCab(s);
        String cab = he <= 0 ? "" : s.substring(0, he);
        int bs = he < 0 ? 0 : (he == 0 ? (s.startsWith("\r\n") ? 2 : 1) : he + (s.startsWith("\r\n\r\n", he) ? 4 : 2));
        if (bs > s.length()) bs = s.length();
        String corpo = s.substring(bs);
        Map<String, String> h = new HashMap<>();
        for (String ln : cab.replace("\r\n", "\n").replaceAll("\n[ \t]+", " ").split("\n")) {
            int i = ln.indexOf(':');
            if (i > 0) h.put(ln.substring(0, i).trim().toLowerCase(Locale.ROOT), ln.substring(i + 1).trim());
        }
        String ct = h.get("content-type");
        String tipo = ct == null ? "text/plain" : ct.split(";")[0].trim().toLowerCase(Locale.ROOT);
        String disp = h.get("content-disposition");
        boolean anexo = disp != null && disp.toLowerCase(Locale.ROOT).startsWith("attachment");
        if (tipo.startsWith("multipart/")) {
            String bd = param(ct, "boundary");
            if (bd == null || bd.isEmpty()) return;
            String delim = "--" + bd;
            int p = corpo.indexOf(delim);
            while (p >= 0) {
                int ls = corpo.indexOf('\n', p);
                if (ls < 0) break;
                int next = corpo.indexOf("\n" + delim, ls);
                String pt = next < 0 ? corpo.substring(ls + 1) : corpo.substring(ls + 1, next);
                parte(pt, o, prof + 1);
                if (next < 0) break;
                int fimDelim = next + 1 + delim.length();
                if (corpo.startsWith("--", fimDelim)) break;
                p = next + 1;
            }
            return;
        }
        if (!anexo && (tipo.equals("text/plain") || tipo.equals("text/html"))) {
            String txt = decodifica(corpo, h.get("content-transfer-encoding"), param(ct, "charset"));
            if (tipo.equals("text/html")) {
                try {
                    String t = Html.fromHtml(txt, Html.FROM_HTML_MODE_LEGACY).toString().replace('\uFFFC', ' ');
                    o.html.append(t.replaceAll("\n{3,}", "\n\n").trim()).append("\n\n");
                } catch (Throwable t) {
                    o.html.append(txt);
                }
            } else {
                o.plain.append(txt.trim()).append("\n\n");
            }
            return;
        }
        String nome = param(disp, "filename");
        if (nome == null) nome = param(ct, "name");
        o.anexos.add((nome == null ? "(sem nome)" : limpaCab(nome)) + "  [" + tipo + "]");
    }

    private static String decodifica(String corpo, String enc, String cs) {
        String e = enc == null ? "" : enc.trim().toLowerCase(Locale.ROOT);
        byte[] bytes;
        try {
            if (e.equals("base64")) {
                bytes = Base64.decode(corpo, Base64.DEFAULT);
            } else if (e.equals("quoted-printable")) {
                bytes = qp(corpo);
            } else {
                bytes = corpo.getBytes(L1);
            }
        } catch (Throwable t) {
            bytes = corpo.getBytes(L1);
        }
        return new String(bytes, charset(cs)).replace("\r\n", "\n");
    }
}
