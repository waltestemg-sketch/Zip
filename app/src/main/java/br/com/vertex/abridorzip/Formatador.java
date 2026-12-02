package br.com.vertex.abridorzip;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Transforma .ics (agenda) e .vcf (contatos) do Google Takeout em blocos legíveis. */
final class Formatador {
    static final class Bloco {
        String titulo = "";
        String corpo = "";
        long ordem = Long.MAX_VALUE;
        String dia;
        int cor;
        String busca = "";
    }

    private Formatador() {
    }

    static boolean suporta(File f) {
        String e = Tipos.ext(f.getName());
        return e.equals("ics") || e.equals("vcf") || e.equals("json") || ehZap(f);
    }

    static List<Bloco> ler(File f) throws Exception {
        if (ehZap(f)) return lerZap(f);
        byte[] b = lerTudo(f, 30L * 1024 * 1024);
        String s = new String(b, "UTF-8").replace("\r\n", "\n").replace('\r', '\n');
        // junta linhas dobradas (começam com espaço ou tab)
        s = s.replace("\n ", "").replace("\n\t", "");
        String[] linhas = s.split("\n");
        boolean ics = Tipos.ext(f.getName()).equals("ics");
        List<Bloco> out = new ArrayList<>();
        List<String[]> campos = null;
        for (String ln : linhas) {
            String u = ln.trim().toUpperCase(Locale.ROOT);
            if (u.equals("BEGIN:VEVENT") || u.equals("BEGIN:VCARD") || u.equals("BEGIN:VTODO")) {
                campos = new ArrayList<>();
            } else if (u.equals("END:VEVENT") || u.equals("END:VCARD") || u.equals("END:VTODO")) {
                if (campos != null) {
                    Bloco bl = ics ? evento(campos) : contato(campos);
                    if (bl != null) out.add(bl);
                }
                campos = null;
            } else if (campos != null) {
                int i = ln.indexOf(':');
                if (i > 0) campos.add(new String[]{ln.substring(0, i), ln.substring(i + 1)});
            }
        }
        if (ics) {
            Collections.sort(out, new Comparator<Bloco>() {
                @Override
                public int compare(Bloco a, Bloco b) {
                    return a.ordem < b.ordem ? -1 : (a.ordem > b.ordem ? 1 : 0);
                }
            });
        } else {
            Collections.sort(out, new Comparator<Bloco>() {
                @Override
                public int compare(Bloco a, Bloco b) {
                    return a.titulo.compareToIgnoreCase(b.titulo);
                }
            });
        }
        return out;
    }

    private static byte[] lerTudo(File f, long max) throws Exception {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0 && o.size() < max) o.write(buf, 0, n);
        } finally {
            in.close();
        }
        return o.toByteArray();
    }

    private static String grupo(String chave) {
        int dot = chave.indexOf('.');
        int semi = chave.indexOf(';');
        return dot >= 0 && (semi < 0 || dot < semi) ? chave.substring(0, dot) : "";
    }

    private static String semGrupo(String chave) {
        String g = grupo(chave);
        return g.isEmpty() ? chave : chave.substring(g.length() + 1);
    }

    private static String nome(String chave) {
        chave = semGrupo(chave);
        int i = chave.indexOf(';');
        return (i < 0 ? chave : chave.substring(0, i)).toUpperCase(Locale.ROOT);
    }

    private static String param(String chave) {
        chave = semGrupo(chave);
        int i = chave.indexOf(';');
        return i < 0 ? "" : chave.substring(i + 1);
    }

    private static String limpa(String v) {
        return v.replace("\\n", "\n").replace("\\N", "\n").replace("\\,", ",")
                .replace("\\;", ";").replace("\\\\", "\\").trim();
    }

    private static String tipoTel(String p) {
        String u = p.toUpperCase(Locale.ROOT);
        if (u.contains("CELL") || u.contains("MOBILE")) return "Celular";
        if (u.contains("HOME")) return "Casa";
        if (u.contains("WORK")) return "Trabalho";
        if (u.contains("FAX")) return "Fax";
        return "Telefone";
    }

    /** Converte 20200528T070000Z ou 20200528 em texto no fuso do aparelho. */
    static String data(String chave, String v, long[] ordemOut) {
        try {
            String d = v.trim();
            boolean diaInteiro = d.length() == 8 || param(chave).toUpperCase(Locale.ROOT).contains("VALUE=DATE")
                    && d.indexOf('T') < 0;
            if (diaInteiro) {
                SimpleDateFormat in = new SimpleDateFormat("yyyyMMdd", Locale.ROOT);
                Date dt = in.parse(d.substring(0, 8));
                if (ordemOut != null) ordemOut[0] = dt.getTime();
                return new SimpleDateFormat("dd/MM/yyyy", new Locale("pt", "BR")).format(dt) + " (dia inteiro)";
            }
            boolean utc = d.endsWith("Z");
            SimpleDateFormat in = new SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.ROOT);
            if (utc) in.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dt = in.parse(d.replace("Z", ""));
            if (ordemOut != null) ordemOut[0] = dt.getTime();
            return new SimpleDateFormat("EEE, dd/MM/yyyy 'às' HH:mm", new Locale("pt", "BR")).format(dt);
        } catch (Throwable t) {
            return v;
        }
    }

    private static Bloco evento(List<String[]> c) {
        Bloco b = new Bloco();
        StringBuilder sb = new StringBuilder();
        String ini = null, fim = null, local = null, desc = null, status = null, criado = null;
        long[] ord = new long[]{Long.MAX_VALUE};
        for (String[] kv : c) {
            String n = nome(kv[0]);
            String v = kv[1];
            if (n.equals("SUMMARY")) b.titulo = limpa(v);
            else if (n.equals("DTSTART")) ini = data(kv[0], v, ord);
            else if (n.equals("DTEND")) fim = data(kv[0], v, null);
            else if (n.equals("LOCATION")) local = limpa(v);
            else if (n.equals("DESCRIPTION")) desc = limpa(v);
            else if (n.equals("STATUS")) status = limpa(v);
            else if (n.equals("CREATED")) criado = data(kv[0], v, null);
        }
        if (b.titulo.isEmpty()) b.titulo = "(sem título)";
        if (ini != null) sb.append("Início: ").append(ini).append('\n');
        if (fim != null) sb.append("Fim: ").append(fim).append('\n');
        if (local != null && !local.isEmpty()) sb.append("Local: ").append(local).append('\n');
        if (desc != null && !desc.isEmpty()) sb.append("Descrição: ").append(desc).append('\n');
        if (status != null && !status.isEmpty()) sb.append("Situação: ").append(status).append('\n');
        if (criado != null) sb.append("Criado em: ").append(criado).append('\n');
        b.corpo = sb.toString().trim();
        b.ordem = ord[0];
        b.busca = (b.titulo + " " + b.corpo).toLowerCase(Locale.ROOT);
        return b;
    }

    private static Bloco contato(List<String[]> c) {
        Bloco b = new Bloco();
        StringBuilder sb = new StringBuilder();
        StringBuilder digitos = new StringBuilder();
        String fn = null, n = null;
        java.util.Map<String, String> rotulos = new java.util.HashMap<>();
        for (String[] kv : c) {
            if (nome(kv[0]).equals("X-ABLABEL")) {
                String r = limpa(kv[1]).replace("_$!<", "").replace(">!$_", "");
                rotulos.put(grupo(kv[0]), r);
            }
        }
        for (String[] kv : c) {
            String k = nome(kv[0]);
            String v = limpa(kv[1]);
            if (v.isEmpty()) continue;
            String rot = rotulos.get(grupo(kv[0]));
            if (k.equals("FN")) fn = v;
            else if (k.equals("N")) n = v.replace(";", " ").trim();
            else if (k.equals("TEL")) {
                sb.append(rot != null && !rot.isEmpty() ? rot : tipoTel(param(kv[0]))).append(": ").append(v).append('\n');
                digitos.append(' ').append(v.replaceAll("\\D", ""));
            } else if (k.equals("EMAIL")) sb.append("E-mail: ").append(v).append('\n');
            else if (k.equals("ORG")) sb.append("Empresa: ").append(v.replace(";", " ").trim()).append('\n');
            else if (k.equals("ADR")) sb.append("Endereço: ").append(v.replace(";", " ").replaceAll(" +", " ").trim()).append('\n');
            else if (k.equals("BDAY")) sb.append("Aniversário: ").append(v).append('\n');
            else if (k.equals("NOTE")) sb.append("Nota: ").append(v).append('\n');
        }
        b.titulo = fn != null ? fn : (n != null && !n.isEmpty() ? n : "(sem nome)");
        b.corpo = sb.toString().trim();
        b.busca = (b.titulo + " " + b.corpo + digitos).toLowerCase(Locale.ROOT);
        return b;
    }

    // ---------- conversas do WhatsApp (.txt) ----------
    private static final java.util.regex.Pattern ZAP_A = java.util.regex.Pattern.compile(
            "^\\u200e?(\\d{1,2}/\\d{1,2}/\\d{2,4}),? (\\d{1,2}:\\d{2}(?::\\d{2})?(?: ?[AaPp]\\.? ?[Mm]\\.?)?) - (.*)$");
    private static final java.util.regex.Pattern ZAP_B = java.util.regex.Pattern.compile(
            "^\\u200e?\\[(\\d{1,2}/\\d{1,2}/\\d{2,4}),? (\\d{1,2}:\\d{2}(?::\\d{2})?(?: ?[AaPp][Mm])?)\\] (.*)$");

    private static java.util.regex.Matcher casaZap(String ln) {
        java.util.regex.Matcher m = ZAP_A.matcher(ln);
        if (m.matches()) return m;
        m = ZAP_B.matcher(ln);
        return m.matches() ? m : null;
    }

    static boolean ehZap(File f) {
        if (!Tipos.ext(f.getName()).equals("txt")) return false;
        try {
            FileInputStream in = new FileInputStream(f);
            try {
                byte[] b = new byte[8192];
                int n = in.read(b);
                if (n <= 0) return false;
                String[] ls = new String(b, 0, n, "UTF-8").split("\n");
                int ok = 0;
                for (int i = 0; i < ls.length && i < 40; i++) {
                    if (casaZap(ls[i].replace("\r", "")) != null) ok++;
                }
                return ok >= 2;
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return false;
        }
    }

    static List<Bloco> lerZap(File f) throws Exception {
        List<Bloco> out = new ArrayList<>();
        java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(new FileInputStream(f), "UTF-8"), 1 << 16);
        java.util.Map<String, Integer> cores = new java.util.HashMap<>();
        int[] paleta = {Ui.CIAN, Ui.VERDE, 0xFFFFB84D, 0xFFFF7AA8, 0xFFB69CFF};
        Bloco cur = null;
        StringBuilder corpo = null;
        try {
            String ln;
            while ((ln = br.readLine()) != null) {
                ln = ln.replace("\u200e", "").replace("\u200f", "");
                java.util.regex.Matcher m = casaZap(ln);
                if (m != null) {
                    if (cur != null) {
                        cur.corpo = corpo.toString().trim();
                        cur.busca = null;
                    }
                    if (out.size() >= 300000) {
                        cur = null;
                        break;
                    }
                    String dia = m.group(1), hora = m.group(2), resto = m.group(3);
                    cur = new Bloco();
                    cur.dia = dia;
                    int i = resto.indexOf(": ");
                    if (i > 0 && i < 60) {
                        String quem = resto.substring(0, i);
                        corpo = new StringBuilder(resto.substring(i + 2));
                        Integer c = cores.get(quem);
                        if (c == null) {
                            c = paleta[cores.size() % paleta.length];
                            cores.put(quem, c);
                        }
                        cur.titulo = quem + "  " + hora;
                        cur.cor = c;
                    } else {
                        cur.titulo = hora;
                        corpo = new StringBuilder(resto);
                        cur.cor = Ui.SUB;
                    }
                    out.add(cur);
                } else if (cur != null) {
                    corpo.append('\n').append(ln);
                }
            }
            if (cur != null) {
                cur.corpo = corpo.toString().trim();
                cur.busca = null;
            }
        } finally {
            br.close();
        }
        return out;
    }
}
