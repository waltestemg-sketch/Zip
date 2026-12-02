package br.com.vertex.abridorzip;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.MimeTypeMap;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.util.List;

public class ViewerActivity extends Activity {
    static List<File> LISTA;

    private int idx;
    private FrameLayout area;
    private TextView tvTitulo, tvPos;
    private ImageView icAnt, icProx;
    private TextView txAnt, txProx;
    private VideoView video;
    private WebView web;
    private PdfRenderer pdf;
    private ParcelFileDescriptor pfd;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (LISTA == null || LISTA.isEmpty()) {
            finish();
            return;
        }
        idx = getIntent().getIntExtra("idx", 0);
        if (idx < 0 || idx >= LISTA.size()) idx = 0;
        montar();
        mostrar();
    }

    private LinearLayout itemBarra(int icone, String texto, View.OnClickListener ao, ImageView[] icOut, TextView[] txOut) {
        LinearLayout it = new LinearLayout(this);
        it.setOrientation(LinearLayout.VERTICAL);
        it.setGravity(Gravity.CENTER_HORIZONTAL);
        it.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(Icones.de(icone, Ui.TEXT));
        it.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView tx = Ui.txt(this, texto, 12, Ui.TEXT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Ui.dp(this, 2);
        it.addView(tx, lp);
        it.setOnClickListener(ao);
        Ui.toque(it);
        if (icOut != null) icOut[0] = ic;
        if (txOut != null) txOut[0] = tx;
        return it;
    }

    private void montar() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackground(Ui.fundoTela());

        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        ImageView bVoltar = new ImageView(this);
        bVoltar.setImageDrawable(Icones.de(Icones.VOLTAR, Ui.TEXT));
        bVoltar.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        bVoltar.setOnClickListener(v -> finish());
        topo.addView(bVoltar, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout tit = new LinearLayout(this);
        tit.setOrientation(LinearLayout.VERTICAL);
        tit.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        tvTitulo = Ui.negrito(this, "", 15, Ui.TEXT);
        tvTitulo.setSingleLine(true);
        tvTitulo.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        tvPos = Ui.txt(this, "", 12, Ui.SUB);
        tit.addView(tvTitulo);
        tit.addView(tvPos);
        topo.addView(tit, new LinearLayout.LayoutParams(0, -2, 1f));
        raiz.addView(topo, new LinearLayout.LayoutParams(-1, -2));

        area = new FrameLayout(this);
        area.setBackgroundColor(0xFF02060D);
        raiz.addView(area, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setBackground(Ui.borda(this, Ui.CARD, 20, Ui.LINHA, 1.5f));
        barra.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        ImageView[] i1 = new ImageView[1];
        TextView[] t1 = new TextView[1];
        ImageView[] i2 = new ImageView[1];
        TextView[] t2 = new TextView[1];
        LinearLayout bAnt = itemBarra(Icones.CHEV_E, "Anterior", v -> {
            if (idx > 0) {
                idx--;
                mostrar();
            }
        }, i1, t1);
        icAnt = i1[0];
        txAnt = t1[0];
        LinearLayout bDet = itemBarra(Icones.INFO, "Detalhes", v -> detalhes(), null, null);
        LinearLayout bCom = itemBarra(Icones.ABRIR, "Abrir com…", v -> abrirCom(), null, null);
        LinearLayout bProx = itemBarra(Icones.CHEV_D, "Próximo", v -> {
            if (idx < LISTA.size() - 1) {
                idx++;
                mostrar();
            }
        }, i2, t2);
        icProx = i2[0];
        txProx = t2[0];
        barra.addView(bAnt, new LinearLayout.LayoutParams(0, -2, 1f));
        barra.addView(bDet, new LinearLayout.LayoutParams(0, -2, 1f));
        barra.addView(bCom, new LinearLayout.LayoutParams(0, -2, 1f));
        barra.addView(bProx, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout externo = new LinearLayout(this);
        externo.setOrientation(LinearLayout.VERTICAL);
        int m = Ui.dp(this, 10);
        externo.setPadding(m, Ui.dp(this, 6), m, m);
        externo.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        raiz.addView(externo, new LinearLayout.LayoutParams(-1, -2));

        setContentView(raiz);
    }

    private void detalhes() {
        File f = LISTA.get(idx);
        String base = new File(getFilesDir(), "conteudo").getAbsolutePath();
        String local = f.getParentFile() == null ? "" : f.getParentFile().getAbsolutePath();
        if (local.startsWith(base)) local = "Início" + local.substring(base.length());
        Ui.info(this, "Detalhes", "Nome: " + f.getName() + "\nLocal: " + local
                + "\nTamanho: " + Ui.tam(f.length()) + "\nModificado: " + Ui.dataHora(f.lastModified()));
    }

    private void mostrar() {
        limpar();
        File f = LISTA.get(idx);
        tvTitulo.setText(f.getName());
        tvPos.setText((idx + 1) + " de " + LISTA.size());
        float a1 = idx > 0 ? 1f : 0.35f;
        float a2 = idx < LISTA.size() - 1 ? 1f : 0.35f;
        icAnt.setAlpha(a1);
        txAnt.setAlpha(a1);
        icProx.setAlpha(a2);
        txProx.setAlpha(a2);
        try {
            if (f.length() == 0) {
                mostrarMsg("Este arquivo está vazio (0 B) dentro do próprio ZIP.\nNão há nada para mostrar.");
            } else if (Tipos.ext(f.getName()).equals("mbox")) {
                mostrarMbox(f);
            } else if (Tipos.ext(f.getName()).equals("heic") || Tipos.ext(f.getName()).equals("heif")) {
                mostrarHeic(f);
            } else if (Tipos.imagem(f)) {
                mostrarWeb(f, false);
            } else if (Tipos.html(f)) {
                mostrarWeb(f, true);
            } else if (Tipos.video(f) || Tipos.audio(f)) {
                mostrarVideo(f);
            } else if (Tipos.pdf(f)) {
                mostrarPdf(f);
            } else if (Formatador.suporta(f)) {
                mostrarFormatado(f);
            } else if (Tipos.texto(f)) {
                mostrarTexto(f);
            } else {
                mostrarMsg("Esse tipo de arquivo não abre dentro do app.\nToque em \"Abrir com…\" no topo.");
            }
        } catch (Throwable t) {
            mostrarMsg("Não consegui abrir: " + t.getMessage() + "\nTente \"Abrir com…\" no topo.");
        }
    }

    private void limpar() {
        mboxToken++;
        voltarLista = null;
        if (video != null) {
            try {
                video.stopPlayback();
            } catch (Throwable ignorado) {
            }
            video = null;
        }
        area.removeAllViews();
        if (web != null) {
            web.destroy();
            web = null;
        }
        if (pdf != null) {
            try {
                pdf.close();
            } catch (Throwable ignorado) {
            }
            pdf = null;
        }
        if (pfd != null) {
            try {
                pfd.close();
            } catch (Throwable ignorado) {
            }
            pfd = null;
        }
    }

    private int mboxToken = 0;
    private Runnable voltarLista;

    @Override
    public void onBackPressed() {
        if (voltarLista != null) {
            Runnable r = voltarLista;
            voltarLista = null;
            r.run();
            return;
        }
        super.onBackPressed();
    }

    private void mostrarHeic(File f) throws Exception {
        Bitmap bm;
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            bm = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(f),
                    (dec, info, src) -> {
                        int maior = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        if (maior > 2600) {
                            float k = 2600f / maior;
                            dec.setTargetSize(Math.round(info.getSize().getWidth() * k), Math.round(info.getSize().getHeight() * k));
                        }
                        dec.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
        } else {
            android.graphics.BitmapFactory.Options op = new android.graphics.BitmapFactory.Options();
            op.inSampleSize = 2;
            bm = android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), op);
        }
        if (bm == null) {
            mostrarMsg("Este aparelho não consegue abrir esta foto HEIC.\nToque em \"Abrir com…\".");
            return;
        }
        File dir = new File(getCacheDir(), "update");
        dir.mkdirs();
        File tmp = new File(dir, "heic_view.jpg");
        java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
        try {
            bm.compress(Bitmap.CompressFormat.JPEG, 92, o);
        } finally {
            o.close();
        }
        mostrarWeb(tmp, false);
    }

    private void mostrarMbox(final File f) throws Exception {
        limpar();
        final int token = mboxToken;
        final android.os.Handler hd = new android.os.Handler(android.os.Looper.getMainLooper());
        final LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Ui.BG);
        final android.widget.EditText busca = new android.widget.EditText(this);
        busca.setHint("Buscar assunto, remetente ou destinatário");
        busca.setHintTextColor(Ui.SUB);
        busca.setTextColor(Ui.TEXT);
        busca.setTextSize(15);
        busca.setSingleLine(true);
        busca.setBackground(Ui.borda(this, Ui.CARD, 12, Ui.LINHA, 1));
        busca.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(-1, -2);
        lpb.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 4));
        raiz.addView(busca, lpb);
        final TextView status = Ui.txt(this, "Lendo os e-mails…", 12, Ui.SUB);
        status.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 4));
        raiz.addView(status);
        final ListView lv = new ListView(this);
        lv.setDivider(new ColorDrawable(Ui.LINHA));
        lv.setDividerHeight(1);
        raiz.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        area.addView(raiz, new FrameLayout.LayoutParams(-1, -1));
        final java.util.ArrayList<Mbox.Msg> todos = new java.util.ArrayList<>();
        final java.util.ArrayList<Mbox.Msg> vis = new java.util.ArrayList<>();
        final BaseAdapter ad = new BaseAdapter() {
            public int getCount() {
                return vis.size();
            }

            public Object getItem(int i) {
                return vis.get(i);
            }

            public long getItemId(int i) {
                return i;
            }

            public View getView(int i, View v, ViewGroup g) {
                Mbox.Msg m = vis.get(i);
                LinearLayout l = new LinearLayout(ViewerActivity.this);
                l.setOrientation(LinearLayout.VERTICAL);
                l.setPadding(Ui.dp(ViewerActivity.this, 16), Ui.dp(ViewerActivity.this, 10), Ui.dp(ViewerActivity.this, 16), Ui.dp(ViewerActivity.this, 10));
                TextView a = Ui.negrito(ViewerActivity.this, m.assunto.isEmpty() ? "(sem assunto)" : m.assunto, 14, Ui.TEXT);
                a.setMaxLines(2);
                a.setEllipsize(android.text.TextUtils.TruncateAt.END);
                TextView b = Ui.txt(ViewerActivity.this, m.de + (m.data.isEmpty() ? "" : "  ·  " + m.data), 12, Ui.SUB);
                b.setMaxLines(1);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                l.addView(a);
                l.addView(b);
                return l;
            }
        };
        lv.setAdapter(ad);
        final Runnable filtrar = new Runnable() {
            @Override
            public void run() {
                String q = busca.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                vis.clear();
                for (Mbox.Msg m : todos) if (q.isEmpty() || m.busca.contains(q)) vis.add(m);
                ad.notifyDataSetChanged();
                status.setText(vis.size() + " de " + todos.size() + " e-mails");
            }
        };
        busca.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filtrar.run();
            }

            public void afterTextChanged(android.text.Editable e) {
            }
        });
        lv.setOnItemClickListener((p, v, pos, id) -> {
            final Mbox.Msg m = vis.get(pos);
            new Thread(() -> {
                Mbox.Conteudo c;
                try {
                    c = Mbox.ler(f, m);
                } catch (Throwable t) {
                    c = new Mbox.Conteudo();
                    c.corpo = "Não consegui ler este e-mail.";
                }
                final Mbox.Conteudo cc = c;
                hd.post(() -> {
                    if (token != mboxToken) return;
                    abrirEmail(raiz, m, cc);
                });
            }).start();
        });
        final long total = Math.max(1, f.length());
        new Thread(() -> {
            try {
                final java.util.List<Mbox.Msg> r = Mbox.indexar(f, (n, pos) -> {
                    if (token != mboxToken) return false;
                    final int pct = (int) (pos * 100 / total);
                    hd.post(() -> {
                        if (token == mboxToken) status.setText("Lendo os e-mails… " + n + " (" + pct + "%)");
                    });
                    return true;
                });
                hd.post(() -> {
                    if (token != mboxToken) return;
                    if (r.isEmpty()) {
                        try {
                            mostrarTexto(f);
                        } catch (Throwable t) {
                            mostrarMsg("Não encontrei e-mails neste arquivo.");
                        }
                        return;
                    }
                    todos.addAll(r);
                    filtrar.run();
                });
            } catch (Throwable t) {
                hd.post(() -> {
                    if (token == mboxToken) mostrarMsg("Não consegui ler este arquivo: " + t.getMessage());
                });
            }
        }).start();
    }

    private void abrirEmail(final View lista, Mbox.Msg m, Mbox.Conteudo c) {
        area.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Ui.BG);
        TextView ass = Ui.negrito(this, m.assunto.isEmpty() ? "(sem assunto)" : m.assunto, 17, Ui.CIAN);
        ass.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        col.addView(ass);
        TextView cab = Ui.txt(this, c.cabecalho, 12, Ui.SUB);
        cab.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        col.addView(cab);
        StringBuilder sb = new StringBuilder(c.corpo.isEmpty() ? "(sem texto)" : c.corpo);
        if (!c.anexos.isEmpty()) {
            sb.append("\n\n— Anexos (").append(c.anexos.size()).append(") —");
            for (String a : c.anexos) sb.append("\n• ").append(a);
        }
        if (c.cortado) sb.append("\n\n… (e-mail muito grande, mostrando só o começo)");
        TextView t = Ui.txt(this, sb.toString(), 14, Ui.TEXT);
        t.setTextIsSelectable(true);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 24));
        ScrollView sv = new ScrollView(this);
        sv.addView(t, new ViewGroup.LayoutParams(-1, -2));
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        area.addView(col, new FrameLayout.LayoutParams(-1, -1));
        voltarLista = () -> {
            area.removeAllViews();
            area.addView(lista, new FrameLayout.LayoutParams(-1, -1));
        };
    }

    private void mostrarMsg(String s) {
        limpar();
        TextView t = Ui.txt(this, s, 14, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
        area.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    private void mostrarWeb(File f, boolean html) {
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setDefaultTextEncodingName("utf-8");
        web.setBackgroundColor(html ? Color.WHITE : Color.BLACK);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return !url.startsWith("file:");
            }
        });
        area.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(Uri.fromFile(f).toString());
    }

    private void mostrarVideo(File f) {
        video = new VideoView(this);
        MediaController mc = new MediaController(this);
        mc.setAnchorView(video);
        video.setMediaController(mc);
        video.setKeepScreenOn(true);
        video.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                mostrarMsg("Não deu pra reproduzir esse arquivo aqui.\nTente \"Abrir com…\" no topo.");
                return true;
            }
        });
        area.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        video.setVideoPath(f.getAbsolutePath());
        video.start();
    }

    private void mostrarPdf(File f) throws Exception {
        pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        final PdfRenderer r = new PdfRenderer(pfd);
        pdf = r;
        final int n = r.getPageCount();
        final int w = getResources().getDisplayMetrics().widthPixels;
        final LruCache<Integer, Bitmap> cache = new LruCache<>(6);
        ListView lv = new ListView(this);
        lv.setDivider(new ColorDrawable(0xFF0B1A2E));
        lv.setDividerHeight(Ui.dp(this, 2));
        lv.setBackgroundColor(0xFF0B1A2E);
        lv.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return n;
            }

            @Override
            public Object getItem(int p) {
                return null;
            }

            @Override
            public long getItemId(int p) {
                return p;
            }

            @Override
            public View getView(int pos, View conv, ViewGroup parent) {
                ImageView iv = conv instanceof ImageView ? (ImageView) conv : new ImageView(ViewerActivity.this);
                iv.setAdjustViewBounds(true);
                iv.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
                Bitmap b = cache.get(pos);
                if (b == null) {
                    try {
                        PdfRenderer.Page p = r.openPage(pos);
                        int bh = Math.max(1, (int) ((long) w * p.getHeight() / Math.max(1, p.getWidth())));
                        b = Bitmap.createBitmap(w, bh, Bitmap.Config.ARGB_8888);
                        b.eraseColor(Color.WHITE);
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        p.close();
                        cache.put(pos, b);
                    } catch (Throwable t) {
                        b = null;
                    }
                }
                iv.setImageBitmap(b);
                return iv;
            }
        });
        area.addView(lv, new FrameLayout.LayoutParams(-1, -1));
    }

    private void mostrarFormatado(final File f) throws Exception {
        final java.util.List<Formatador.Bloco> todos = new java.util.ArrayList<>();
        final String ext = Tipos.ext(f.getName());
        final boolean ics = ext.equals("ics");
        final boolean json = ext.equals("json");
        final boolean zap = ext.equals("txt");
        final boolean csv = ext.equals("csv") || ext.equals("tsv");
        final int[] limite = {zap ? 3000 : 800};
        limpar();
        final int token = mboxToken;
        final android.os.Handler hd = new android.os.Handler(android.os.Looper.getMainLooper());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Ui.BG);
        final android.widget.EditText busca = new android.widget.EditText(this);
        busca.setHint(ics ? "Buscar evento, data ou local" : (json || csv ? "Buscar nome ou telefone" : zap ? "Buscar nas mensagens" : "Buscar nome ou número de telefone"));
        busca.setHintTextColor(Ui.SUB);
        busca.setTextColor(Ui.TEXT);
        busca.setTextSize(15);
        busca.setSingleLine(true);
        busca.setBackground(Ui.borda(this, Ui.CARD, 12, Ui.LINHA, 1));
        busca.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(-1, -2);
        lpb.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 4));
        col.addView(busca, lpb);
        final TextView cont = Ui.txt(this, "", 12, Ui.SUB);
        cont.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 4));
        col.addView(cont);
        final TextView t = Ui.txt(this, "", 14, Ui.TEXT);
        t.setTextIsSelectable(true);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 24));
        ScrollView sv = new ScrollView(this);
        sv.addView(t, new ViewGroup.LayoutParams(-1, -2));
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        area.addView(col, new FrameLayout.LayoutParams(-1, -1));
        final TextView mais = Ui.negrito(this, "Mostrar mais", 14, Ui.CIAN);
        mais.setGravity(Gravity.CENTER);
        mais.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        mais.setVisibility(View.GONE);
        col.addView(mais, new LinearLayout.LayoutParams(-1, -2));
        final Runnable render = new Runnable() {
            @Override
            public void run() {
                String q = busca.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                String qd = q.replaceAll("\\D", "");
                android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
                int n = 0, lim = limite[0];
                String diaAnt = null;
                for (Formatador.Bloco b : todos) {
                    boolean ok;
                    if (b.busca == null) {
                        ok = q.isEmpty() || contem(b.titulo, q) || contem(b.corpo, q)
                                || (qd.length() >= 3 && b.dig != null && b.dig.contains(qd));
                    } else {
                        ok = q.isEmpty() || b.busca.contains(q)
                                || (qd.length() >= 3 && b.busca.replaceAll("\\D", "").contains(qd));
                    }
                    if (!ok) continue;
                    n++;
                    if (n > lim) continue;
                    if (b.dia != null && !b.dia.equals(diaAnt)) {
                        diaAnt = b.dia;
                        int d0 = sb.length();
                        sb.append("──  ").append(b.dia).append("  ──\n");
                        sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.SUB), d0, sb.length() - 1, 0);
                        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), d0, sb.length() - 1, 0);
                        sb.setSpan(new android.text.style.AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER), d0, sb.length(), 0);
                    }
                    int a = sb.length();
                    sb.append(b.titulo).append('\n');
                    sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), a, sb.length() - 1, 0);
                    sb.setSpan(new android.text.style.ForegroundColorSpan(b.cor != 0 ? b.cor : Ui.CIAN), a, sb.length() - 1, 0);
                    if (!b.corpo.isEmpty()) sb.append(b.corpo).append('\n');
                    sb.append(zap ? "\n" : "\n");
                }
                t.setText(sb);
                cont.setText(n + " de " + todos.size() + (ics ? " eventos" : (json || csv ? " itens" : (zap ? " mensagens" : " contatos")))
                        + (n > lim ? " (mostrando " + lim + ")" : ""));
                mais.setVisibility(n > lim ? View.VISIBLE : View.GONE);
            }
        };
        mais.setOnClickListener(vv -> {
            limite[0] += zap ? 3000 : 800;
            render.run();
        });
        busca.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                limite[0] = zap ? 3000 : 800;
                render.run();
            }

            public void afterTextChanged(android.text.Editable e) {
            }
        });
        cont.setText("Lendo o arquivo…");
        new Thread(() -> {
            try {
                final java.util.List<Formatador.Bloco> r;
                if (json) {
                    r = JsonFormatador.ler(f, (n, pct) -> {
                        if (token != mboxToken) return false;
                        hd.post(() -> {
                            if (token == mboxToken) cont.setText("Lendo o arquivo… " + n + " itens (" + pct + "%)");
                        });
                        return true;
                    });
                } else {
                    r = Formatador.ler(f);
                }
                hd.post(() -> {
                    if (token != mboxToken) return;
                    if (r.isEmpty()) {
                        try {
                            mostrarTexto(f);
                        } catch (Throwable e1) {
                            mostrarMsg("Não há nada para mostrar neste arquivo.");
                        }
                        return;
                    }
                    todos.addAll(r);
                    render.run();
                    if (json && r.size() >= JsonFormatador.MAX_ITENS) {
                        cont.setText(cont.getText() + "  (só os primeiros " + JsonFormatador.MAX_ITENS + ")");
                    }
                });
            } catch (Throwable e0) {
                hd.post(() -> {
                    if (token != mboxToken) return;
                    try {
                        mostrarTexto(f);
                    } catch (Throwable e2) {
                        mostrarMsg("Não consegui abrir: " + e0.getMessage());
                    }
                });
            }
        }).start();
    }

    private static boolean contem(String hay, String ndl) {
        int n = ndl.length();
        for (int i = 0, m = hay.length() - n; i <= m; i++) {
            if (hay.regionMatches(true, i, ndl, 0, n)) return true;
        }
        return false;
    }

    private void mostrarTexto(File f) throws Exception {
        int max = (int) Math.min(f.length(), 1000000L);
        byte[] buf = new byte[max];
        int off = 0;
        FileInputStream in = new FileInputStream(f);
        try {
            while (off < max) {
                int n = in.read(buf, off, max - off);
                if (n < 0) break;
                off += n;
            }
        } finally {
            in.close();
        }
        String s = new String(buf, 0, off, "UTF-8");
        if (f.length() > max) s += "\n\n… (arquivo grande, mostrando só o começo)";
        TextView t = Ui.txt(this, s, 13, Ui.TEXT);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(t, new ViewGroup.LayoutParams(-1, -2));
        area.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    }

    private void abrirCom() {
        File f = LISTA.get(idx);
        try {
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fp", f);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(Tipos.ext(f.getName()));
            if (mime == null) mime = "*/*";
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Nenhum app no celular abre esse tipo de arquivo.", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Não consegui abrir: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null) {
            try {
                video.pause();
            } catch (Throwable ignorado) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (area != null) limpar();
        super.onDestroy();
    }
}
