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
import android.widget.Button;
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
    private Button bAnt, bProx;
    private VideoView video;
    private WebView web;
    private PdfRenderer pdf;
    private ParcelFileDescriptor pfd;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        if (LISTA == null || LISTA.isEmpty()) {
            finish();
            return;
        }
        idx = getIntent().getIntExtra("idx", 0);
        if (idx < 0 || idx >= LISTA.size()) idx = 0;
        montar();
        mostrar();
    }

    private void montar() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Ui.BG);

        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        topo.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        tvTitulo = Ui.txt(this, "", 14, Ui.TEXT);
        tvTitulo.setSingleLine(true);
        tvTitulo.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        topo.addView(tvTitulo, new LinearLayout.LayoutParams(0, -2, 1f));
        Button bCom = Ui.btn(this, "Abrir com…", Ui.CARD);
        LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(-2, -2);
        lpc.leftMargin = Ui.dp(this, 8);
        topo.addView(bCom, lpc);
        raiz.addView(topo, new LinearLayout.LayoutParams(-1, -2));

        area = new FrameLayout(this);
        area.setBackgroundColor(Color.BLACK);
        raiz.addView(area, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        barra.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        Button bVoltar = Ui.btn(this, "Voltar", Ui.CARD);
        bAnt = Ui.btn(this, "‹ Anterior", Ui.CARD);
        bProx = Ui.btn(this, "Próximo ›", Ui.CARD);
        tvPos = Ui.txt(this, "", 12, Ui.SUB);
        tvPos.setGravity(Gravity.END);
        barra.addView(bVoltar, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams lpa = new LinearLayout.LayoutParams(-2, -2);
        lpa.leftMargin = Ui.dp(this, 8);
        barra.addView(bAnt, lpa);
        LinearLayout.LayoutParams lpp = new LinearLayout.LayoutParams(-2, -2);
        lpp.leftMargin = Ui.dp(this, 8);
        barra.addView(bProx, lpp);
        barra.addView(tvPos, new LinearLayout.LayoutParams(0, -2, 1f));
        raiz.addView(barra, new LinearLayout.LayoutParams(-1, -2));

        setContentView(raiz);

        bVoltar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bAnt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (idx > 0) {
                    idx--;
                    mostrar();
                }
            }
        });
        bProx.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (idx < LISTA.size() - 1) {
                    idx++;
                    mostrar();
                }
            }
        });
        bCom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                abrirCom();
            }
        });
    }

    private void mostrar() {
        limpar();
        File f = LISTA.get(idx);
        tvTitulo.setText(f.getName());
        tvPos.setText((idx + 1) + "/" + LISTA.size());
        bAnt.setAlpha(idx > 0 ? 1f : 0.4f);
        bProx.setAlpha(idx < LISTA.size() - 1 ? 1f : 0.4f);
        try {
            if (Tipos.imagem(f)) {
                mostrarWeb(f, false);
            } else if (Tipos.html(f)) {
                mostrarWeb(f, true);
            } else if (Tipos.video(f) || Tipos.audio(f)) {
                mostrarVideo(f);
            } else if (Tipos.pdf(f)) {
                mostrarPdf(f);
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
        lv.setDivider(new ColorDrawable(0xFF333333));
        lv.setDividerHeight(Ui.dp(this, 2));
        lv.setBackgroundColor(0xFF222222);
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
