package br.com.vertex.abridorzip;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

final class Ui {
    // paleta do visual aprovado
    static final int BG = 0xFF061326;
    static final int BG2 = 0xFF081B32;
    static final int CARD = 0xFF102947;
    static final int CARD2 = 0xFF15365B;
    static final int PRIM = 0xFF078BFF;
    static final int PRIM2 = 0xFF1AA6FF;
    static final int CIAN = 0xFF16D7F2;
    static final int VERDE = 0xFF8BEA36;
    static final int TEXT = 0xFFF4F8FF;
    static final int SUB = 0xFFA8BED8;
    static final int PERIGO = 0xFFFF4D57;
    static final int LINHA = 0xFF1F4E85;

    interface Escolha {
        void aoEscolher(int i);
    }

    interface Texto {
        void aoSalvar(String s);
    }

    private Ui() {
    }

    // ------------------------------------------------------------ básicos

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable fundo(Context c, int cor, float raioDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(c, raioDp));
        return g;
    }

    static GradientDrawable borda(Context c, int cor, float raioDp, int corBorda, float largDp) {
        GradientDrawable g = fundo(c, cor, raioDp);
        g.setStroke(Math.max(1, dp(c, largDp)), corBorda);
        return g;
    }

    static GradientDrawable gradiente(Context c, int c1, int c2, float raioDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{c1, c2});
        g.setCornerRadius(dp(c, raioDp));
        return g;
    }

    static GradientDrawable fundoTela() {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{BG, BG2});
    }

    static TextView txt(Context c, String s, float sp, int cor) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(cor);
        return t;
    }

    static TextView negrito(Context c, String s, float sp, int cor) {
        TextView t = txt(c, s, sp, cor);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    static ImageView icone(Context c, int tipo, int cor, float tamDp) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(Icones.de(tipo, cor));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, tamDp), dp(c, tamDp)));
        return v;
    }

    /** Dá um leve feedback de toque sem atrapalhar o clique. */
    static void toque(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) view.setAlpha(0.7f);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) view.setAlpha(1f);
                return false;
            }
        });
    }

    private static LinearLayout botaoBase(Context c, String texto, int icone, int corIcone, int corTexto) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setClickable(true);
        if (icone >= 0) {
            ImageView i = icone(c, icone, corIcone, 22);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 22), dp(c, 22));
            lp.rightMargin = dp(c, 10);
            b.addView(i, lp);
        }
        TextView t = negrito(c, texto, 15, corTexto);
        t.setSingleLine(true);
        b.addView(t);
        toque(b);
        return b;
    }

    static LinearLayout botaoPrimario(Context c, String texto, int icone) {
        LinearLayout b = botaoBase(c, texto, icone, TEXT, TEXT);
        b.setBackground(gradiente(c, 0xFF0A72F2, PRIM2, 16));
        b.setPadding(dp(c, 18), dp(c, 15), dp(c, 18), dp(c, 15));
        return b;
    }

    static LinearLayout botaoSec(Context c, String texto, int icone, int corIcone, int corTexto, int corBorda) {
        LinearLayout b = botaoBase(c, texto, icone, corIcone, corTexto);
        b.setBackground(borda(c, 0xFF08203B, 16, corBorda, 1.5f));
        b.setPadding(dp(c, 18), dp(c, 13), dp(c, 18), dp(c, 13));
        return b;
    }

    static TextView chip(Context c, String texto, boolean sel) {
        TextView t = txt(c, texto, 13, sel ? TEXT : SUB);
        t.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        t.setBackground(sel ? gradiente(c, 0xFF0A72F2, PRIM2, 18) : borda(c, CARD, 18, LINHA, 1f));
        toque(t);
        return t;
    }

    static LinearLayout cartao(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(borda(c, CARD, 18, LINHA, 1f));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    // ------------------------------------------------------------ textos

    static String tam(long b) {
        if (b < 1024) return b + " B";
        double k = b / 1024.0;
        if (k < 1024) return String.format(Locale.getDefault(), "%.0f KB", k);
        double m = k / 1024.0;
        if (m < 1024) return String.format(Locale.getDefault(), "%.1f MB", m);
        return String.format(Locale.getDefault(), "%.2f GB", m / 1024.0);
    }

    static String data(long t) {
        return DateFormat.getDateInstance(DateFormat.SHORT).format(new Date(t));
    }

    static String dataHora(long t) {
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(t));
    }

    private static boolean mesmoDia(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    static String dataRecente(long t) {
        Calendar hoje = Calendar.getInstance();
        Calendar x = Calendar.getInstance();
        x.setTimeInMillis(t);
        String hora = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(t));
        if (mesmoDia(hoje, x)) return "Hoje, " + hora;
        hoje.add(Calendar.DAY_OF_YEAR, -1);
        if (mesmoDia(hoje, x)) return "Ontem, " + hora;
        return data(t);
    }

    // ------------------------------------------------------------ pop-ups

    private static Dialog base(Activity a, View conteudo) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(conteudo);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    /** Cartão de pop-up: ícone opcional no topo, título centralizado. */
    private static LinearLayout cartaoDialogo(Activity a, int icone, int corIcone, int corBorda, String titulo) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setBackground(borda(a, CARD, 22, corBorda, 1.5f));
        int p = dp(a, 22);
        l.setPadding(p, p, p, p);
        if (icone >= 0) {
            ImageView i = new ImageView(a);
            i.setImageDrawable(Icones.de(icone, corIcone));
            l.addView(i, new LinearLayout.LayoutParams(dp(a, 52), dp(a, 52)));
        }
        TextView t = negrito(a, titulo, 19, TEXT);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = icone >= 0 ? dp(a, 12) : 0;
        l.addView(t, lp);
        return l;
    }

    private static TextView mensagemCentral(Activity a, String msg) {
        TextView m = txt(a, msg, 14, SUB);
        m.setGravity(Gravity.CENTER);
        m.setPadding(0, dp(a, 8), 0, dp(a, 20));
        return m;
    }

    private static LinearLayout linhaDupla(Activity a, View esq, View dir) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f);
        p1.rightMargin = dp(a, 6);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f);
        p2.leftMargin = dp(a, 6);
        l.addView(esq, p1);
        l.addView(dir, p2);
        return l;
    }

    private static LinearLayout botaoCancelar(Activity a, String texto) {
        LinearLayout b = botaoBase(a, texto, -1, TEXT, CIAN);
        b.setBackground(borda(a, 0xFF08203B, 14, LINHA, 1.5f));
        b.setPadding(dp(a, 14), dp(a, 13), dp(a, 14), dp(a, 13));
        return b;
    }

    private static LinearLayout botaoAcao(Activity a, String texto, int cor) {
        LinearLayout b = botaoBase(a, texto, -1, TEXT, TEXT);
        b.setBackground(fundo(a, cor, 14));
        b.setPadding(dp(a, 14), dp(a, 13), dp(a, 14), dp(a, 13));
        return b;
    }

    static void confirmar(Activity a, String titulo, String msg, String txtOk, int corOk, final Runnable ok) {
        LinearLayout l = cartaoDialogo(a, Icones.ALERTA, 0xFFFFC21A, 0xFF2D5C94, titulo);
        l.addView(mensagemCentral(a, msg));
        final Dialog d = base(a, l);
        View n = botaoCancelar(a, "Cancelar");
        View o = botaoAcao(a, txtOk, corOk);
        n.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        o.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                ok.run();
            }
        });
        l.addView(linhaDupla(a, n, o), new LinearLayout.LayoutParams(-1, -2));
        d.show();
    }

    static void sucesso(Activity a, String titulo, String msg, String txtBotao, final Runnable ao) {
        LinearLayout l = cartaoDialogo(a, Icones.OK, 0xFF2FD36B, 0xFF6BC02B, titulo);
        l.addView(mensagemCentral(a, msg));
        final Dialog d = base(a, l);
        View b = botaoPrimario(a, txtBotao, -1);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                if (ao != null) ao.run();
            }
        });
        l.addView(b, new LinearLayout.LayoutParams(-1, -2));
        d.show();
    }

    static void erro(Activity a, String titulo, String msg) {
        mensagemIcone(a, Icones.ALERTA, 0xFFFFC21A, 0xFF8A4A4F, titulo, msg);
    }

    static void info(Activity a, String titulo, String msg) {
        mensagemIcone(a, Icones.INFO, CIAN, 0xFF2D5C94, titulo, msg);
    }

    private static void mensagemIcone(Activity a, int icone, int corIcone, int corBorda, String titulo, String msg) {
        LinearLayout l = cartaoDialogo(a, icone, corIcone, corBorda, titulo);
        l.addView(mensagemCentral(a, msg));
        final Dialog d = base(a, l);
        View b = botaoPrimario(a, "OK", -1);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        l.addView(b, new LinearLayout.LayoutParams(-1, -2));
        d.show();
    }

    static void entrada(Activity a, String titulo, String inicial, String txtOk, final Texto cb) {
        LinearLayout l = cartaoDialogo(a, Icones.LAPIS, CIAN, 0xFF2D5C94, titulo);
        final EditText e = new EditText(a);
        e.setText(inicial);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setBackground(borda(a, BG, 12, LINHA, 1f));
        e.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(a, 14);
        lp.bottomMargin = dp(a, 20);
        l.addView(e, lp);
        final Dialog d = base(a, l);
        View n = botaoCancelar(a, "Cancelar");
        View o = botaoAcao(a, txtOk, PRIM);
        n.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        o.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                cb.aoSalvar(e.getText().toString());
            }
        });
        l.addView(linhaDupla(a, n, o), new LinearLayout.LayoutParams(-1, -2));
        Window w = d.getWindow();
        if (w != null) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
        e.selectAll();
    }

    /** Lista de opções (ordenar por, menu do item...). */
    static void escolha(Activity a, String titulo, String[] ops, int[] icones, int[] cores, int sel, final Escolha cb) {
        LinearLayout l = cartaoDialogo(a, -1, 0, 0xFF2D5C94, titulo);
        final Dialog d = base(a, l);
        LinearLayout lista = new LinearLayout(a);
        lista.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < ops.length; i++) {
            final int idx = i;
            boolean ativo = i == sel;
            LinearLayout linha = new LinearLayout(a);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            linha.setBackground(ativo ? borda(a, 0xFF0D3B73, 14, PRIM, 1.5f) : borda(a, CARD2, 14, LINHA, 1f));
            linha.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
            if (icones != null && icones[i] >= 0) {
                ImageView ic = new ImageView(a);
                ic.setImageDrawable(Icones.de(icones[i], cores != null ? cores[i] : CIAN));
                LinearLayout.LayoutParams li = new LinearLayout.LayoutParams(dp(a, 22), dp(a, 22));
                li.rightMargin = dp(a, 12);
                linha.addView(ic, li);
            }
            TextView t = txt(a, ops[i], 15, cores != null && icones != null && cores[i] == PERIGO ? PERIGO : TEXT);
            t.setTypeface(null, ativo ? Typeface.BOLD : Typeface.NORMAL);
            linha.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            if (ativo) {
                ImageView ok = new ImageView(a);
                ok.setImageDrawable(Icones.de(Icones.OK, CIAN));
                linha.addView(ok, new LinearLayout.LayoutParams(dp(a, 20), dp(a, 20)));
            }
            linha.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    cb.aoEscolher(idx);
                }
            });
            toque(linha);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(a, 10);
            lista.addView(linha, lp);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(lista, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lps = new LinearLayout.LayoutParams(-1, -2);
        lps.topMargin = dp(a, 4);
        l.addView(sv, lps);
        d.show();
    }
}
