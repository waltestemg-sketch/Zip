package br.com.vertex.abridorzip;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity {
    private static final int REQ_ZIP = 11;
    private static final int MAX_BUSCA = 500;

    private File root;
    private File atual;
    private List<File> itens = new ArrayList<>();
    private Adapter adapter;
    private ListView lista;
    private TextView tvCaminho, tvInfo, tvProgresso, tvVazio;
    private EditText busca;
    private Button btnVoltar, btnOrdem;
    private boolean ordemData = false;
    private boolean modoBusca = false;
    private volatile boolean ocupado = false;
    private volatile int versao = 0;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable buscaRun = new Runnable() {
        @Override
        public void run() {
            atualizarLista();
        }
    };

    // contadores da extração (só a thread de extração escreve)
    private volatile int contArq = 0;
    private volatile long contBytes = 0;
    private volatile long ultimoUpdate = 0;
    private volatile String erroExtracao = null;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        root = new File(getFilesDir(), "conteudo");
        root.mkdirs();
        atual = root;
        montar();
        atualizarLista();
        calcularUso();
        tratarIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        tratarIntent(i);
    }

    private void tratarIntent(Intent i) {
        if (i == null) return;
        if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null
                && !i.getBooleanExtra("tratado", false)) {
            i.putExtra("tratado", true);
            List<Uri> us = new ArrayList<>();
            us.add(i.getData());
            extrair(us);
        }
    }

    // ---------------------------------------------------------------- interface

    private void montar() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Ui.BG);
        raiz.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 8));

        TextView titulo = Ui.txt(this, "Abridor de ZIP", 20, Ui.TEXT);
        titulo.setTypeface(null, Typeface.BOLD);
        raiz.addView(titulo);

        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Button bAbrir = Ui.btn(this, "Abrir ZIP", Ui.ACCENT);
        btnOrdem = Ui.btn(this, "Ordem: Nome", Ui.CARD);
        Button bApagar = Ui.btn(this, "Apagar tudo", Ui.CARD);
        linha.addView(bAbrir, margemDir());
        linha.addView(btnOrdem, margemDir());
        linha.addView(bApagar, margemDir());
        raiz.addView(linha);

        busca = new EditText(this);
        busca.setHint("Buscar por nome em todos os arquivos");
        busca.setHintTextColor(Ui.SUB);
        busca.setTextColor(Ui.TEXT);
        busca.setTextSize(14);
        busca.setSingleLine(true);
        busca.setBackground(Ui.fundo(this, Ui.CARD, 10));
        busca.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        busca.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                h.removeCallbacks(buscaRun);
                h.postDelayed(buscaRun, 350);
            }
        });
        raiz.addView(busca, new LinearLayout.LayoutParams(-1, -2));

        tvProgresso = Ui.txt(this, "", 13, Ui.TEXT);
        tvProgresso.setBackground(Ui.fundo(this, Ui.ACCENT, 10));
        tvProgresso.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        tvProgresso.setVisibility(View.GONE);
        LinearLayout.LayoutParams lpP = new LinearLayout.LayoutParams(-1, -2);
        lpP.topMargin = Ui.dp(this, 8);
        raiz.addView(tvProgresso, lpP);

        tvCaminho = Ui.txt(this, "", 12, Ui.SUB);
        tvCaminho.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        tvCaminho.setSingleLine(true);
        tvCaminho.setEllipsize(TextUtils.TruncateAt.START);
        raiz.addView(tvCaminho);

        FrameLayout frame = new FrameLayout(this);
        lista = new ListView(this);
        lista.setDivider(null);
        lista.setDividerHeight(0);
        lista.setSelector(android.R.color.transparent);
        adapter = new Adapter();
        lista.setAdapter(adapter);
        frame.addView(lista, new FrameLayout.LayoutParams(-1, -1));
        tvVazio = Ui.txt(this, "Nada aqui ainda.\nToque em \"Abrir ZIP\" e escolha o arquivo do Takeout.", 14, Ui.SUB);
        tvVazio.setGravity(Gravity.CENTER);
        frame.addView(tvVazio, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        lista.setEmptyView(tvVazio);
        raiz.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        barra.setPadding(0, Ui.dp(this, 8), 0, 0);
        btnVoltar = Ui.btn(this, "Voltar", Ui.CARD);
        barra.addView(btnVoltar, new LinearLayout.LayoutParams(-2, -2));
        tvInfo = Ui.txt(this, "", 12, Ui.SUB);
        tvInfo.setGravity(Gravity.END);
        barra.addView(tvInfo, new LinearLayout.LayoutParams(0, -2, 1f));
        raiz.addView(barra, new LinearLayout.LayoutParams(-1, -2));

        setContentView(raiz);

        bAbrir.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selecionarZip();
            }
        });
        btnOrdem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ordemData = !ordemData;
                btnOrdem.setText(ordemData ? "Ordem: Data" : "Ordem: Nome");
                atualizarLista();
            }
        });
        bApagar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmarApagarTudo();
            }
        });
        btnVoltar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                voltar();
            }
        });
        lista.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= itens.size()) return;
                File f = itens.get(pos);
                if (f.isDirectory()) {
                    atual = f;
                    busca.setText("");
                    atualizarLista();
                } else {
                    abrirArquivo(f);
                }
            }
        });
        lista.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= itens.size()) return true;
                confirmarApagar(itens.get(pos));
                return true;
            }
        });
    }

    private LinearLayout.LayoutParams margemDir() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Ui.dp(this, 8);
        return lp;
    }

    // ---------------------------------------------------------------- lista

    private String rel(File f) {
        String r = f.getAbsolutePath().substring(root.getAbsolutePath().length());
        return r.isEmpty() ? "Início" : "Início" + r;
    }

    private void atualizarLista() {
        final String q = busca.getText().toString().trim().toLowerCase(Locale.ROOT);
        final int v = ++versao;
        final File pasta = atual;
        final boolean porData = ordemData;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> res = new ArrayList<>();
                final boolean porBusca = q.length() >= 2;
                if (porBusca) {
                    buscar(root, q, res, v);
                } else {
                    File[] fs = pasta.listFiles();
                    if (fs != null) res.addAll(Arrays.asList(fs));
                }
                if (v != versao) return;
                ordenar(res, porData);
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (v != versao) return;
                        itens = res;
                        modoBusca = porBusca;
                        adapter.notifyDataSetChanged();
                        lista.setSelection(0);
                        if (porBusca) {
                            tvCaminho.setText("Resultados da busca: " + res.size()
                                    + (res.size() >= MAX_BUSCA ? " (mostrando os primeiros " + MAX_BUSCA + ")" : ""));
                        } else {
                            tvCaminho.setText(rel(pasta) + "  ·  " + res.size() + " itens");
                        }
                        boolean noInicio = !porBusca && pasta.equals(root);
                        btnVoltar.setAlpha(noInicio ? 0.4f : 1f);
                    }
                });
            }
        }).start();
    }

    private void buscar(File dir, String q, List<File> res, int v) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (v != versao || res.size() >= MAX_BUSCA) return;
            if (f.getName().toLowerCase(Locale.ROOT).contains(q)) res.add(f);
            if (f.isDirectory()) buscar(f, q, res, v);
        }
    }

    private void ordenar(List<File> res, final boolean porData) {
        Collections.sort(res, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                if (porData) {
                    int c = Long.compare(b.lastModified(), a.lastModified());
                    if (c != 0) return c;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
    }

    private void voltar() {
        if (busca.getText().length() > 0) {
            busca.setText("");
            atualizarLista();
            return;
        }
        if (!atual.equals(root)) {
            File pai = atual.getParentFile();
            atual = pai == null ? root : pai;
            atualizarLista();
        }
    }

    @Override
    public void onBackPressed() {
        if (busca.getText().length() > 0 || !atual.equals(root)) {
            voltar();
        } else {
            super.onBackPressed();
        }
    }

    private void abrirArquivo(File f) {
        List<File> arqs = new ArrayList<>();
        int idx = 0;
        for (File x : itens) {
            if (x.isFile()) {
                if (x.equals(f)) idx = arqs.size();
                arqs.add(x);
            }
        }
        ViewerActivity.LISTA = arqs;
        Intent i = new Intent(this, ViewerActivity.class);
        i.putExtra("idx", idx);
        startActivity(i);
    }

    private class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return itens.size();
        }

        @Override
        public Object getItem(int p) {
            return itens.get(p);
        }

        @Override
        public long getItemId(int p) {
            return p;
        }

        @Override
        public View getView(int pos, View conv, ViewGroup parent) {
            Linha l;
            if (conv == null) {
                l = new Linha(MainActivity.this);
                conv = l.raiz;
                conv.setTag(l);
            } else {
                l = (Linha) conv.getTag();
            }
            File f = itens.get(pos);
            l.nome.setText(f.getName());
            l.emoji.setText(Tipos.emoji(f));
            String local = modoBusca ? "  ·  " + rel(f.getParentFile()) : "";
            if (f.isDirectory()) {
                l.sub.setText("Pasta" + local);
                l.img.setTag(null);
                l.img.setVisibility(View.GONE);
            } else {
                l.sub.setText(Ui.tam(f.length()) + "  ·  " + Ui.data(f.lastModified()) + local);
                boolean img = Tipos.imagem(f) && !Tipos.ext(f.getName()).equals("svg");
                boolean vid = Tipos.video(f);
                if (img || vid) {
                    Miniaturas.carregar(f, l.img, vid, h);
                } else {
                    l.img.setTag(null);
                    l.img.setVisibility(View.GONE);
                }
            }
            return conv;
        }
    }

    private static class Linha {
        final LinearLayout raiz;
        final TextView emoji, nome, sub;
        final ImageView img;

        Linha(Context c) {
            raiz = new LinearLayout(c);
            raiz.setOrientation(LinearLayout.HORIZONTAL);
            raiz.setGravity(Gravity.CENTER_VERTICAL);
            int p = Ui.dp(c, 8);
            raiz.setPadding(p, p, p, p);
            FrameLayout ico = new FrameLayout(c);
            ico.setBackground(Ui.fundo(c, Ui.CARD, 10));
            ico.setClipToOutline(true);
            emoji = new TextView(c);
            emoji.setTextSize(24);
            emoji.setGravity(Gravity.CENTER);
            ico.addView(emoji, new FrameLayout.LayoutParams(-1, -1));
            img = new ImageView(c);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setVisibility(View.GONE);
            ico.addView(img, new FrameLayout.LayoutParams(-1, -1));
            int s = Ui.dp(c, 56);
            raiz.addView(ico, new LinearLayout.LayoutParams(s, s));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(c, 12), 0, 0, 0);
            nome = Ui.txt(c, "", 15, Ui.TEXT);
            nome.setSingleLine(true);
            nome.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            sub = Ui.txt(c, "", 12, Ui.SUB);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(nome);
            col.addView(sub);
            raiz.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        }
    }

    // ---------------------------------------------------------------- apagar

    private void confirmarApagar(final File f) {
        new AlertDialog.Builder(this)
                .setTitle("Apagar?")
                .setMessage(f.getName())
                .setPositiveButton("Apagar", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                apagarRec(f);
                                h.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        atualizarLista();
                                        calcularUso();
                                    }
                                });
                            }
                        }).start();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmarApagarTudo() {
        if (ocupado) {
            Toast.makeText(this, "Espere a extração terminar.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Apagar tudo?")
                .setMessage("Remove todos os arquivos extraídos de dentro do app. Os ZIPs originais não são mexidos.")
                .setPositiveButton("Apagar tudo", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                File[] fs = root.listFiles();
                                if (fs != null) for (File f : fs) apagarRec(f);
                                h.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        atual = root;
                                        busca.setText("");
                                        atualizarLista();
                                        calcularUso();
                                    }
                                });
                            }
                        }).start();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private static void apagarRec(File f) {
        if (f.isDirectory()) {
            File[] fs = f.listFiles();
            if (fs != null) for (File x : fs) apagarRec(x);
        }
        f.delete();
    }

    private static long tamanho(File f) {
        if (f.isFile()) return f.length();
        long t = 0;
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) t += tamanho(x);
        return t;
    }

    private void calcularUso() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long t = tamanho(root);
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        tvInfo.setText("Usando " + Ui.tam(t) + " dentro do app");
                    }
                });
            }
        }).start();
    }

    // ---------------------------------------------------------------- ZIP

    private void selecionarZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/zip", "application/x-zip-compressed", "application/octet-stream"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_ZIP);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_ZIP || res != RESULT_OK || data == null) return;
        List<Uri> us = new ArrayList<>();
        ClipData cd = data.getClipData();
        if (cd != null) {
            for (int k = 0; k < cd.getItemCount(); k++) us.add(cd.getItemAt(k).getUri());
        } else if (data.getData() != null) {
            us.add(data.getData());
        }
        if (!us.isEmpty()) extrair(us);
    }

    private String nomeDe(Uri u) {
        String n = null;
        Cursor c = null;
        try {
            c = getContentResolver().query(u, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (ix >= 0) n = c.getString(ix);
            }
        } catch (Throwable ignorado) {
        } finally {
            if (c != null) c.close();
        }
        if (n == null || n.trim().isEmpty()) n = u.getLastPathSegment();
        if (n == null || n.trim().isEmpty()) n = "zip";
        n = n.replace('/', '_').replace('\\', '_').trim();
        if (n.toLowerCase(Locale.ROOT).endsWith(".zip") && n.length() > 4) n = n.substring(0, n.length() - 4);
        return n;
    }

    private File destinoUnico(String nome) {
        File d = new File(root, nome);
        int n = 2;
        while (d.exists()) {
            d = new File(root, nome + "_" + n);
            n++;
        }
        return d;
    }

    private void extrair(final List<Uri> uris) {
        if (ocupado) {
            Toast.makeText(this, "Já tem uma extração em andamento.", Toast.LENGTH_SHORT).show();
            return;
        }
        ocupado = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        tvProgresso.setVisibility(View.VISIBLE);
        tvProgresso.setText("Preparando…  (deixe o app aberto)");
        contArq = 0;
        contBytes = 0;
        erroExtracao = null;
        new Thread(new Runnable() {
            @Override
            public void run() {
                for (Uri u : uris) {
                    String nome = nomeDe(u);
                    File dest = destinoUnico(nome);
                    int a0 = contArq;
                    long b0 = contBytes;
                    try {
                        extrairStream(u, dest, nome);
                    } catch (Throwable t1) {
                        apagarRec(dest);
                        contArq = a0;
                        contBytes = b0;
                        try {
                            extrairViaArquivo(u, dest, nome);
                        } catch (Throwable t2) {
                            apagarRec(dest);
                            erroExtracao = nome + ": " + t2.getMessage();
                        }
                    }
                }
                final int arq = contArq;
                final long bytes = contBytes;
                final String erro = erroExtracao;
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        ocupado = false;
                        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        tvProgresso.setVisibility(View.GONE);
                        if (erro != null) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Erro ao extrair")
                                    .setMessage(erro)
                                    .setPositiveButton("OK", null)
                                    .show();
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "Pronto: " + arq + " arquivos (" + Ui.tam(bytes) + ")",
                                    Toast.LENGTH_LONG).show();
                        }
                        atualizarLista();
                        calcularUso();
                    }
                });
            }
        }).start();
    }

    private void extrairStream(Uri u, File dest, String nome) throws Exception {
        dest.mkdirs();
        InputStream raw = getContentResolver().openInputStream(u);
        if (raw == null) throw new IOException("Não consegui abrir o arquivo.");
        ZipInputStream zin = new ZipInputStream(new BufferedInputStream(raw, 1 << 16));
        try {
            String base = dest.getCanonicalPath() + File.separator;
            byte[] buf = new byte[1 << 16];
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                File f = new File(dest, e.getName());
                if (!f.getCanonicalPath().startsWith(base)) continue;
                if (e.isDirectory()) {
                    f.mkdirs();
                    continue;
                }
                gravar(zin, f, buf, e.getTime(), nome);
            }
        } finally {
            try {
                zin.close();
            } catch (Exception ignorado) {
            }
        }
    }

    private void extrairViaArquivo(Uri u, File dest, String nome) throws Exception {
        File tmp = new File(getCacheDir(), "importando.zip");
        try {
            publicar(nome + "\nCopiando o ZIP para extrair…");
            InputStream raw = getContentResolver().openInputStream(u);
            if (raw == null) throw new IOException("Não consegui abrir o arquivo.");
            byte[] buf = new byte[1 << 16];
            try {
                OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
                try {
                    int n;
                    while ((n = raw.read(buf)) != -1) out.write(buf, 0, n);
                } finally {
                    out.close();
                }
            } finally {
                raw.close();
            }
            dest.mkdirs();
            String base = dest.getCanonicalPath() + File.separator;
            ZipFile zf = new ZipFile(tmp);
            try {
                Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    File f = new File(dest, e.getName());
                    if (!f.getCanonicalPath().startsWith(base)) continue;
                    if (e.isDirectory()) {
                        f.mkdirs();
                        continue;
                    }
                    InputStream in = zf.getInputStream(e);
                    try {
                        gravar(in, f, buf, e.getTime(), nome);
                    } finally {
                        in.close();
                    }
                }
            } finally {
                zf.close();
            }
        } finally {
            tmp.delete();
        }
    }

    private void gravar(InputStream in, File f, byte[] buf, long tempo, String nome) throws IOException {
        File pai = f.getParentFile();
        if (pai != null) pai.mkdirs();
        OutputStream out = new BufferedOutputStream(new FileOutputStream(f), 1 << 16);
        try {
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                contBytes += n;
            }
        } finally {
            out.close();
        }
        if (tempo > 0) f.setLastModified(tempo);
        contArq++;
        long agora = System.currentTimeMillis();
        if (agora - ultimoUpdate > 400) {
            ultimoUpdate = agora;
            publicar(nome + "\n" + contArq + " arquivos  ·  " + Ui.tam(contBytes));
        }
    }

    private void publicar(final String msg) {
        h.post(new Runnable() {
            @Override
            public void run() {
                tvProgresso.setText(msg);
            }
        });
    }
}
