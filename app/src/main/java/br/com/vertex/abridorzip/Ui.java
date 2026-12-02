package br.com.vertex.abridorzip;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

final class Ui {
    static final int BG = 0xFF101114;
    static final int CARD = 0xFF1B1D22;
    static final int CARD2 = 0xFF2A2D34;
    static final int ACCENT = 0xFF3D7BFF;
    static final int PERIGO = 0xFFD93F4B;
    static final int TEXT = 0xFFFFFFFF;
    static final int SUB = 0xFF9AA0A6;

    interface Escolha {
        void aoEscolher(int i);
    }

    interface Texto {
        void aoSalvar(String s);
    }

    private Ui() {
    }

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable fundo(Context c, int cor, float raioDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(c, raioDp));
        return g;
    }

    static TextView txt(Context c, String s, float sp, int cor) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(cor);
        return t;
    }

    static Button btn(Context c, String s, int cor) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(13);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
        b.setBackground(fundo(c, cor, 10));
        b.setStateListAnimator(null);
        return b;
    }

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

    private static LinearLayout cartao(Activity a, String titulo) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = fundo(a, CARD, 20);
        g.setStroke(dp(a, 1), 0xFF2E3138);
        l.setBackground(g);
        int p = dp(a, 20);
        l.setPadding(p, p, p, p);
        TextView t = txt(a, titulo, 18, TEXT);
        t.setTypeface(null, Typeface.BOLD);
        l.addView(t);
        return l;
    }

    private static Button botaoDialogo(Activity a, String s, int cor) {
        Button b = btn(a, s, cor);
        b.setTextSize(14);
        b.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        return b;
    }

    private static LinearLayout linhaDupla(Activity a, Button esq, Button dir) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f);
        p1.rightMargin = dp(a, 5);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f);
        p2.leftMargin = dp(a, 5);
        l.addView(esq, p1);
        l.addView(dir, p2);
        return l;
    }

    static void confirmar(Activity a, String titulo, String msg, String txtOk, int corOk, final Runnable ok) {
        LinearLayout l = cartao(a, titulo);
        TextView m = txt(a, msg, 14, SUB);
        m.setPadding(0, dp(a, 10), 0, dp(a, 20));
        l.addView(m);
        final Dialog d = base(a, l);
        Button n = botaoDialogo(a, "Cancelar", CARD2);
        Button o = botaoDialogo(a, txtOk, corOk);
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
        l.addView(linhaDupla(a, n, o));
        d.show();
    }

    static void mensagem(Activity a, String titulo, String msg) {
        LinearLayout l = cartao(a, titulo);
        TextView m = txt(a, msg, 14, SUB);
        m.setPadding(0, dp(a, 10), 0, dp(a, 20));
        l.addView(m);
        final Dialog d = base(a, l);
        Button o = botaoDialogo(a, "OK", ACCENT);
        o.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        l.addView(o, new LinearLayout.LayoutParams(-1, -2));
        d.show();
    }

    static void entrada(Activity a, String titulo, String inicial, String txtOk, final Texto cb) {
        LinearLayout l = cartao(a, titulo);
        final EditText e = new EditText(a);
        e.setText(inicial);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setBackground(fundo(a, BG, 10));
        e.setPadding(dp(a, 12), dp(a, 11), dp(a, 12), dp(a, 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(a, 12);
        lp.bottomMargin = dp(a, 20);
        l.addView(e, lp);
        final Dialog d = base(a, l);
        Button n = botaoDialogo(a, "Cancelar", CARD2);
        Button o = botaoDialogo(a, txtOk, ACCENT);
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
        l.addView(linhaDupla(a, n, o));
        Window w = d.getWindow();
        if (w != null) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
        e.selectAll();
    }

    static void escolha(Activity a, String titulo, String[] ops, int sel, final Escolha cb) {
        LinearLayout l = cartao(a, titulo);
        final Dialog d = base(a, l);
        LinearLayout lista = new LinearLayout(a);
        lista.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < ops.length; i++) {
            final int idx = i;
            TextView t = txt(a, (i == sel ? "✓   " : "      ") + ops[i], 15, TEXT);
            t.setBackground(fundo(a, i == sel ? 0xFF24407A : CARD2, 12));
            t.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    cb.aoEscolher(idx);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(a, 8);
            lista.addView(t, lp);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(lista, new ViewGroup.LayoutParams(-1, -2));
        l.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        d.show();
    }
}
