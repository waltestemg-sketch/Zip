package br.com.vertex.abridorzip;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity {
    private static final int REQ_ZIP = 11;
    private static final int MAX_BUSCA = 500;
    private static final String[] ORDENS = {
            "Nome (A → Z)", "Nome (Z → A)", "Mais recentes", "Mais antigos",
            "Maior tamanho", "Por categoria"};
    private static final String[] FILTROS = {"Tudo", "Fotos", "Vídeos", "Documentos", "Áudios"};

    private File root;
    private File atual;
    private List<File> itens = new ArrayList<>();
    private Adapter adapter;
    private ListView lista;
    private final Handler h = new Handler(Looper.getMainLooper());

    // estado
    private int aba = 0;
    private int ordem = 0;
    private int filtro = 0;
    private boolean modoBusca = false;
    private volatile boolean ocupado = false;
    private volatile int versao = 0;

    // abas
    private ScrollView abaInicio, abaAjustes;
    private LinearLayout abaArquivos;
    private final ImageView[] navIco = new ImageView[3];
    private final TextView[] navTxt = new TextView[3];
    private final View[] navInd = new View[3];
    private static final int[] NAV_ICONES = {Icones.HOME, Icones.PASTA, Icones.ENGR};
    private static final String[] NAV_NOMES = {"Início", "Arquivos", "Ajustes"};

    // início
    private TextView tvArmaz, tvUsoApp;
    private Barra barraArmaz;
    private LinearLayout listaRecentes;
    private List<File> recentes = new ArrayList<>();
    private final Map<String, Long> tamPasta = new HashMap<>();
    private long usoTotal = 0;

    // arquivos
    private ImageView icCab;
    private TextView tvCaminho, tvVazio;
    private EditText busca;
    private LinearLayout linhaBusca;
    private final TextView[] chips = new TextView[5];
    private final Runnable buscaRun = this::atualizarLista;

    // ajustes
    private TextView tvOrdemAtual, tvVersao, tvUsoAjustes;

    // progresso da extração
    private FrameLayout telaProg;
    private Anel anel;
    private Barra barraProg;
    private TextView tvProgNome, tvProgInfo;
    private volatile boolean cancelar = false;
    private volatile boolean cancelado = false;
    private volatile int contArq = 0;
    private volatile long contBytes = 0;
    private volatile long ultimoUpdate = 0;
    private volatile String erroExtracao = null;
    private volatile Contador contAtual = null;
    private volatile long baseZip = 0;
    private volatile long totalZip = -1;
    private volatile boolean modoDescomp = false;
    private volatile long somaDescomp = 0;
    private volatile long byteIni = 0;
    private volatile String nomeAtual = "";
    private volatile File ultimoDestino = null;

    private static class Cancelado extends IOException {
        Cancelado() {
            super("cancelado");
        }
    }

    private static class Contador extends FilterInputStream {
        volatile long lidos = 0;

        Contador(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) lidos++;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) lidos += n;
            return n;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new File(getFilesDir(), "conteudo");
        root.mkdirs();
        atual = root;
        montar();
        atualizarLista();
        calcularUso();
        tratarIntent(getIntent());
        if (!ocupado) Atualizador.verificar(this, h, false);
    }

    private String versaoApp() {
        try {
            return "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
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

    // ================================================================ montagem

    private LinearLayout.LayoutParams lp(int w, int hh) {
        return new LinearLayout.LayoutParams(w, hh);
    }

    private LinearLayout.LayoutParams lpMargem(int w, int hh, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, hh);
        p.topMargin = Ui.dp(this, topDp);
        return p;
    }

    private void montar() {
        FrameLayout raizFrame = new FrameLayout(this);
        raizFrame.setBackground(Ui.fundoTela());

        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);

        FrameLayout abas = new FrameLayout(this);
        abaInicio = criarInicio();
        abaArquivos = criarArquivos();
        abaAjustes = criarAjustes();
        abas.addView(abaInicio, new FrameLayout.LayoutParams(-1, -1));
        abas.addView(abaArquivos, new FrameLayout.LayoutParams(-1, -1));
        abas.addView(abaAjustes, new FrameLayout.LayoutParams(-1, -1));
        coluna.addView(abas, new LinearLayout.LayoutParams(-1, 0, 1f));
        coluna.addView(criarNav(), lp(-1, -2));
        raizFrame.addView(coluna, new FrameLayout.LayoutParams(-1, -1));

        telaProg = criarProgresso();
        telaProg.setVisibility(View.GONE);
        raizFrame.addView(telaProg, new FrameLayout.LayoutParams(-1, -1));

        setContentView(raizFrame);
        mostrarAba(0);
    }

    // ---------------------------------------------------------------- início

    private ScrollView criarInicio() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 20);
        col.setPadding(p, Ui.dp(this, 22), p, Ui.dp(this, 16));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        col.addView(logo, lp(Ui.dp(this, 112), Ui.dp(this, 112)));

        SpannableString nome = new SpannableString("ABRIDOR ZIP");
        nome.setSpan(new ForegroundColorSpan(Ui.VERDE), 8, 11, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView titulo = Ui.negrito(this, "", 30, Ui.TEXT);
        titulo.setText(nome);
        titulo.setGravity(Gravity.CENTER);
        col.addView(titulo, lpMargem(-2, -2, 10));

        TextView sub = Ui.txt(this, "Seus arquivos,\nem um só lugar", 16, Ui.TEXT);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub, lpMargem(-2, -2, 6));

        LinearLayout abrir = Ui.botaoPrimario(this, "Abrir arquivo ZIP", Icones.PASTA);
        abrir.setOnClickListener(v -> selecionarZip());
        col.addView(abrir, lpMargem(-1, -2, 22));

        TextView dica = Ui.txt(this, "Tudo fica só dentro do app. Nada vai para a galeria.", 12, Ui.SUB);
        dica.setGravity(Gravity.CENTER);
        col.addView(dica, lpMargem(-2, -2, 8));

        // armazenamento
        LinearLayout cartao = Ui.cartao(this);
        LinearLayout topo = new LinearLayout(this);
        topo.setOrientation(LinearLayout.HORIZONTAL);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.fundo(this, Ui.CARD2, 12));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(Icones.de(Icones.PASTA, Ui.CIAN));
        FrameLayout.LayoutParams lpi = new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER);
        tile.addView(ic, lpi);
        topo.addView(tile, lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(Ui.dp(this, 12), 0, 0, 0);
        tx.addView(Ui.negrito(this, "Armazenamento interno", 15, Ui.TEXT));
        tvArmaz = Ui.txt(this, "", 13, Ui.SUB);
        tx.addView(tvArmaz);
        topo.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        cartao.addView(topo);
        barraArmaz = new Barra(this, 0xFF0F2A4A, Ui.VERDE);
        cartao.addView(barraArmaz, lpMargem(-1, Ui.dp(this, 7), 12));
        tvUsoApp = Ui.txt(this, "", 12, Ui.SUB);
        cartao.addView(tvUsoApp, lpMargem(-2, -2, 8));
        col.addView(cartao, lpMargem(-1, -2, 20));

        // recentes
        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.HORIZONTAL);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        TextView tr = Ui.negrito(this, "Arquivos recentes", 16, Ui.TEXT);
        cab.addView(tr, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ver = Ui.txt(this, "Ver todos", 13, Ui.CIAN);
        ver.setOnClickListener(v -> {
            atual = root;
            mostrarAba(1);
        });
        cab.addView(ver);
        ImageView ch = new ImageView(this);
        ch.setImageDrawable(Icones.de(Icones.CHEV_D, Ui.CIAN));
        cab.addView(ch, lp(Ui.dp(this, 16), Ui.dp(this, 16)));
        col.addView(cab, lpMargem(-1, -2, 22));

        listaRecentes = new LinearLayout(this);
        listaRecentes.setOrientation(LinearLayout.VERTICAL);
        col.addView(listaRecentes, lpMargem(-1, -2, 8));
        return sv;
    }

    private void atualizarInicio() {
        long total = 0;
        long livre = 0;
        try {
            StatFs sf = new StatFs(getFilesDir().getAbsolutePath());
            total = sf.getTotalBytes();
            livre = sf.getAvailableBytes();
        } catch (Throwable ignorado) {
        }
        tvArmaz.setText(Ui.tam(livre) + " livre de " + Ui.tam(total));
        barraArmaz.definir(total > 0 ? (float) (total - livre) / total : 0f);
        tvUsoApp.setText("Usando " + Ui.tam(usoTotal) + " dentro do app");
        if (tvUsoAjustes != null) tvUsoAjustes.setText("Usando " + Ui.tam(usoTotal) + " dentro do app");

        listaRecentes.removeAllViews();
        if (recentes.isEmpty()) {
            TextView v = Ui.txt(this, "Nenhum ZIP aberto ainda.\nToque em \"Abrir arquivo ZIP\" para começar.", 13, Ui.SUB);
            v.setGravity(Gravity.CENTER);
            v.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            listaRecentes.addView(v, lp(-1, -2));
            return;
        }
        int n = Math.min(3, recentes.size());
        for (int i = 0; i < n; i++) {
            final File f = recentes.get(i);
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            linha.setBackground(Ui.borda(this, Ui.CARD, 14, Ui.LINHA, 1f));
            linha.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
            TextView tile = Ui.negrito(this, "ZIP", 12, Ui.TEXT);
            tile.setGravity(Gravity.CENTER);
            tile.setBackground(Ui.gradiente(this, 0xFF0A72F2, Ui.PRIM2, 10));
            linha.addView(tile, lp(Ui.dp(this, 44), Ui.dp(this, 44)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(this, 12), 0, 0, 0);
            TextView nome = Ui.negrito(this, f.getName(), 14, Ui.TEXT);
            nome.setSingleLine(true);
            nome.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            Long t = tamPasta.get(f.getAbsolutePath());
            TextView meta = Ui.txt(this, Ui.dataRecente(f.lastModified()) + (t != null ? "  ·  " + Ui.tam(t) : ""), 12, Ui.SUB);
            meta.setSingleLine(true);
            col.addView(nome);
            col.addView(meta);
            linha.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            linha.setOnClickListener(v -> {
                if (f.isDirectory()) {
                    atual = f;
                    mostrarAba(1);
                } else {
                    abrirArquivoSozinho(f);
                }
            });
            Ui.toque(linha);
            listaRecentes.addView(linha, lpMargem(-1, -2, 8));
        }
    }

    // ---------------------------------------------------------------- arquivos

    private LinearLayout criarArquivos() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        col.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 4));

        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.HORIZONTAL);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        icCab = new ImageView(this);
        icCab.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        icCab.setOnClickListener(v -> voltar());
        cab.addView(icCab, lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        TextView titulo = Ui.negrito(this, "Meus arquivos", 20, Ui.TEXT);
        titulo.setPadding(Ui.dp(this, 6), 0, 0, 0);
        cab.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView bBusca = new ImageView(this);
        bBusca.setImageDrawable(Icones.de(Icones.BUSCA, Ui.TEXT));
        bBusca.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        bBusca.setOnClickListener(v -> alternarBusca());
        cab.addView(bBusca, lp(Ui.dp(this, 42), Ui.dp(this, 42)));
        ImageView bOrdem = new ImageView(this);
        bOrdem.setImageDrawable(Icones.de(Icones.ORDEM, Ui.TEXT));
        bOrdem.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        bOrdem.setOnClickListener(v -> escolherOrdem());
        cab.addView(bOrdem, lp(Ui.dp(this, 42), Ui.dp(this, 42)));
        col.addView(cab, lp(-1, -2));

        linhaBusca = new LinearLayout(this);
        linhaBusca.setOrientation(LinearLayout.HORIZONTAL);
        linhaBusca.setVisibility(View.GONE);
        busca = new EditText(this);
        busca.setHint("Buscar por nome em todos os arquivos");
        busca.setHintTextColor(0xFF6F8BAE);
        busca.setTextColor(Ui.TEXT);
        busca.setTextSize(14);
        busca.setSingleLine(true);
        busca.setBackground(Ui.borda(this, Ui.BG, 14, Ui.LINHA, 1f));
        busca.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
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
        linhaBusca.addView(busca, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(linhaBusca, lpMargem(-1, -2, 8));

        LinearLayout caminho = new LinearLayout(this);
        caminho.setOrientation(LinearLayout.HORIZONTAL);
        caminho.setGravity(Gravity.CENTER_VERTICAL);
        ImageView casa = new ImageView(this);
        casa.setImageDrawable(Icones.de(Icones.HOME, Ui.CIAN));
        caminho.addView(casa, lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        tvCaminho = Ui.txt(this, "", 13, Ui.SUB);
        tvCaminho.setSingleLine(true);
        tvCaminho.setEllipsize(TextUtils.TruncateAt.START);
        tvCaminho.setPadding(Ui.dp(this, 8), 0, 0, 0);
        caminho.addView(tvCaminho, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(caminho, lpMargem(-1, -2, 10));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout linhaChips = new LinearLayout(this);
        linhaChips.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < FILTROS.length; i++) {
            final int idx = i;
            chips[i] = Ui.chip(this, FILTROS[i], i == 0);
            chips[i].setOnClickListener(v -> {
                filtro = idx;
                atualizarChips();
                atualizarLista();
            });
            LinearLayout.LayoutParams pc = lp(-2, -2);
            pc.rightMargin = Ui.dp(this, 8);
            linhaChips.addView(chips[i], pc);
        }
        hs.addView(linhaChips);
        col.addView(hs, lpMargem(-1, -2, 10));

        FrameLayout frame = new FrameLayout(this);
        lista = new ListView(this);
        lista.setDivider(new ColorDrawable(Color.TRANSPARENT));
        lista.setDividerHeight(Ui.dp(this, 8));
        lista.setSelector(android.R.color.transparent);
        lista.setClipToPadding(false);
        lista.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        adapter = new Adapter();
        lista.setAdapter(adapter);
        frame.addView(lista, new FrameLayout.LayoutParams(-1, -1));
        tvVazio = Ui.txt(this, "Nada por aqui.", 14, Ui.SUB);
        tvVazio.setGravity(Gravity.CENTER);
        frame.addView(tvVazio, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        lista.setEmptyView(tvVazio);
        col.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1f));

        lista.setOnItemClickListener((pai, v, pos, id) -> {
            if (pos < 0 || pos >= itens.size()) return;
            File f = itens.get(pos);
            if (f.isDirectory()) {
                atual = f;
                fecharBusca();
                atualizarLista();
            } else {
                abrirArquivo(f);
            }
        });
        return col;
    }

    private void atualizarChips() {
        for (int i = 0; i < chips.length; i++) {
            boolean sel = i == filtro;
            chips[i].setTextColor(sel ? Ui.TEXT : Ui.SUB);
            chips[i].setTypeface(null, sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            chips[i].setBackground(sel ? Ui.gradiente(this, 0xFF0A72F2, Ui.PRIM2, 18)
                    : Ui.borda(this, Ui.CARD, 18, Ui.LINHA, 1f));
        }
    }

    private void alternarBusca() {
        if (linhaBusca.getVisibility() == View.VISIBLE) {
            fecharBusca();
            atualizarLista();
        } else {
            linhaBusca.setVisibility(View.VISIBLE);
            busca.requestFocus();
        }
    }

    private void fecharBusca() {
        if (busca.getText().length() > 0) busca.setText("");
        linhaBusca.setVisibility(View.GONE);
    }

    private void escolherOrdem() {
        Ui.escolha(this, "Ordenar por", ORDENS, null, null, ordem, i -> {
            ordem = i;
            if (tvOrdemAtual != null) tvOrdemAtual.setText(ORDENS[ordem]);
            atualizarLista();
        });
    }

    // ---------------------------------------------------------------- ajustes

    private ScrollView criarAjustes() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        col.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 16));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));

        col.addView(Ui.negrito(this, "Ajustes", 22, Ui.TEXT));

        // ordenação
        LinearLayout c1 = Ui.cartao(this);
        c1.setOnClickListener(v -> escolherOrdem());
        c1.addView(Ui.negrito(this, "Ordenar arquivos", 15, Ui.TEXT));
        tvOrdemAtual = Ui.txt(this, ORDENS[ordem], 13, Ui.CIAN);
        c1.addView(tvOrdemAtual, lpMargem(-2, -2, 4));
        col.addView(c1, lpMargem(-1, -2, 16));

        // atualização
        LinearLayout c2 = Ui.cartao(this);
        c2.addView(Ui.negrito(this, "Atualização do app", 15, Ui.TEXT));
        tvVersao = Ui.txt(this, "Versão " + versaoApp() + ". O app confere sozinho quando você abre.", 13, Ui.SUB);
        c2.addView(tvVersao, lpMargem(-2, -2, 4));
        LinearLayout bAtual = Ui.botaoSec(this, "Verificar agora", Icones.ABRIR, Ui.CIAN, Ui.TEXT, Ui.LINHA);
        bAtual.setOnClickListener(v -> {
            Toast.makeText(this, "Conferindo…", Toast.LENGTH_SHORT).show();
            Atualizador.verificar(this, h, true);
        });
        c2.addView(bAtual, lpMargem(-1, -2, 12));
        col.addView(c2, lpMargem(-1, -2, 12));

        // espaço
        LinearLayout c3 = Ui.cartao(this);
        c3.addView(Ui.negrito(this, "Espaço do app", 15, Ui.TEXT));
        tvUsoAjustes = Ui.txt(this, "", 13, Ui.SUB);
        c3.addView(tvUsoAjustes, lpMargem(-2, -2, 4));
        LinearLayout bApagar = Ui.botaoSec(this, "Apagar tudo", Icones.LIXO, Ui.PERIGO, Ui.PERIGO, 0xFF7A2A35);
        bApagar.setOnClickListener(v -> confirmarApagarTudo());
        c3.addView(bApagar, lpMargem(-1, -2, 12));
        col.addView(c3, lpMargem(-1, -2, 12));

        // sobre
        LinearLayout c4 = Ui.cartao(this);
        c4.addView(Ui.negrito(this, "Privacidade", 15, Ui.TEXT));
        TextView t4 = Ui.txt(this, "Os arquivos extraídos ficam só na pasta privada do app. Nada vai para a galeria nem para outros apps.", 13, Ui.SUB);
        c4.addView(t4, lpMargem(-2, -2, 4));
        col.addView(c4, lpMargem(-1, -2, 12));
        return sv;
    }

    // ---------------------------------------------------------------- navegação inferior

    private LinearLayout criarNav() {
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setBackground(Ui.borda(this, Ui.CARD, 20, Ui.LINHA, 1.5f));
        barra.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            navIco[i] = new ImageView(this);
            item.addView(navIco[i], lp(Ui.dp(this, 26), Ui.dp(this, 26)));
            navTxt[i] = Ui.txt(this, NAV_NOMES[i], 12, Ui.SUB);
            item.addView(navTxt[i], lpMargem(-2, -2, 2));
            navInd[i] = new View(this);
            navInd[i].setBackground(Ui.fundo(this, Ui.CIAN, 2));
            item.addView(navInd[i], lpMargem(Ui.dp(this, 30), Ui.dp(this, 3), 4));
            item.setOnClickListener(v -> {
                if (idx == 1) atual = atual == null ? root : atual;
                mostrarAba(idx);
            });
            Ui.toque(item);
            barra.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        LinearLayout externo = new LinearLayout(this);
        externo.setOrientation(LinearLayout.VERTICAL);
        int m = Ui.dp(this, 10);
        externo.setPadding(m, Ui.dp(this, 4), m, m);
        externo.addView(barra, lp(-1, -2));
        return externo;
    }

    private void mostrarAba(int i) {
        aba = i;
        abaInicio.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        abaArquivos.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        abaAjustes.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        for (int k = 0; k < 3; k++) {
            boolean sel = k == i;
            int cor = sel ? Ui.CIAN : Ui.SUB;
            navIco[k].setImageDrawable(Icones.de(NAV_ICONES[k], cor));
            navTxt[k].setTextColor(cor);
            navInd[k].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
        }
        if (i == 0) calcularUso();
        if (i == 1) atualizarLista();
        if (i == 2 && tvVersao != null) tvOrdemAtual.setText(ORDENS[ordem]);
    }

    // ================================================================ lista de arquivos

    private String rel(File f) {
        String r = f.getAbsolutePath().substring(root.getAbsolutePath().length());
        return ("Início" + r).replace(File.separator, "  ›  ");
    }

    private boolean passaFiltro(File f, int fl) {
        if (fl == 0 || f.isDirectory()) return true;
        switch (fl) {
            case 1:
                return Tipos.imagem(f);
            case 2:
                return Tipos.video(f);
            case 3:
                return Tipos.pdf(f) || Tipos.html(f) || Tipos.texto(f);
            case 4:
                return Tipos.audio(f);
            default:
                return true;
        }
    }

    private void atualizarLista() {
        if (!atual.exists()) atual = root;
        final String q = busca.getText().toString().trim().toLowerCase(Locale.ROOT);
        final int v = ++versao;
        final File pasta = atual;
        final int modo = ordem;
        final int fl = filtro;
        new Thread(() -> {
            List<File> bruto = new ArrayList<>();
            final boolean porBusca = q.length() >= 2;
            if (porBusca) {
                buscar(root, q, bruto, v);
            } else {
                File[] fs = pasta.listFiles();
                if (fs != null) bruto.addAll(Arrays.asList(fs));
            }
            if (v != versao) return;
            final List<File> res = new ArrayList<>();
            for (File f : bruto) if (passaFiltro(f, fl)) res.add(f);
            ordenar(res, modo);
            h.post(() -> {
                if (v != versao) return;
                itens = res;
                modoBusca = porBusca;
                adapter.notifyDataSetChanged();
                lista.setSelection(0);
                boolean noInicio = !porBusca && pasta.equals(root);
                icCab.setImageDrawable(Icones.de(noInicio ? Icones.PASTA : Icones.VOLTAR, Ui.CIAN));
                if (porBusca) {
                    tvCaminho.setText("Resultados da busca: " + res.size()
                            + (bruto.size() >= MAX_BUSCA ? " (primeiros " + MAX_BUSCA + ")" : ""));
                } else {
                    tvCaminho.setText(rel(pasta) + "   ·   " + res.size() + " itens");
                }
                tvVazio.setText(fl != 0 ? "Nenhum item nesse filtro." : "Nada por aqui ainda.\nToque em Início e abra um ZIP.");
            });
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

    private void ordenar(List<File> res, final int modo) {
        Collections.sort(res, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                int c = 0;
                switch (modo) {
                    case 1:
                        return b.getName().compareToIgnoreCase(a.getName());
                    case 2:
                        c = Long.compare(b.lastModified(), a.lastModified());
                        break;
                    case 3:
                        c = Long.compare(a.lastModified(), b.lastModified());
                        break;
                    case 4:
                        c = a.isDirectory() ? 0 : Long.compare(b.length(), a.length());
                        break;
                    case 5:
                        c = Integer.compare(Tipos.categoria(a), Tipos.categoria(b));
                        break;
                    default:
                        break;
                }
                if (c != 0) return c;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
    }

    private void voltar() {
        if (linhaBusca.getVisibility() == View.VISIBLE || busca.getText().length() > 0) {
            fecharBusca();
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
        if (ocupado) return;
        if (aba == 1) {
            if (linhaBusca.getVisibility() == View.VISIBLE || busca.getText().length() > 0
                    || !atual.equals(root)) {
                voltar();
            } else {
                mostrarAba(0);
            }
            return;
        }
        if (aba != 0) {
            mostrarAba(0);
            return;
        }
        super.onBackPressed();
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

    private void abrirArquivoSozinho(File f) {
        List<File> arqs = new ArrayList<>();
        arqs.add(f);
        ViewerActivity.LISTA = arqs;
        startActivity(new Intent(this, ViewerActivity.class).putExtra("idx", 0));
    }

    private void menuItem(final File f) {
        String[] ops = {f.isDirectory() ? "Abrir pasta" : "Abrir", "Renomear", "Apagar"};
        int[] ic = {Icones.ABRIR, Icones.LAPIS, Icones.LIXO};
        int[] cor = {Ui.CIAN, Ui.CIAN, Ui.PERIGO};
        Ui.escolha(this, f.getName(), ops, ic, cor, -1, i -> {
            if (i == 0) {
                if (f.isDirectory()) {
                    atual = f;
                    fecharBusca();
                    atualizarLista();
                } else {
                    abrirArquivo(f);
                }
            } else if (i == 1) {
                renomear(f);
            } else {
                confirmarApagar(f);
            }
        });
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
            final File f = itens.get(pos);
            l.nome.setText(f.getName());
            l.tile.setBackground(Ui.fundo(MainActivity.this, Tipos.cor(f), 12));
            String local = modoBusca ? "  ·  " + rel(f.getParentFile()) : "";
            if (f.isDirectory()) {
                l.rot.setVisibility(View.GONE);
                l.pasta.setVisibility(View.VISIBLE);
                l.sub.setText("Pasta" + local);
                l.img.setTag(null);
                l.img.setVisibility(View.GONE);
            } else {
                l.pasta.setVisibility(View.GONE);
                l.rot.setVisibility(View.VISIBLE);
                l.rot.setText(Tipos.rotulo(f));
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
            l.mais.setOnClickListener(v -> menuItem(f));
            return conv;
        }
    }

    private static class Linha {
        final LinearLayout raiz;
        final FrameLayout tile;
        final TextView rot, nome, sub;
        final ImageView pasta, img, mais;

        Linha(Context c) {
            raiz = new LinearLayout(c);
            raiz.setOrientation(LinearLayout.HORIZONTAL);
            raiz.setGravity(Gravity.CENTER_VERTICAL);
            raiz.setBackground(Ui.borda(c, Ui.CARD, 14, Ui.LINHA, 1f));
            int p = Ui.dp(c, 9);
            raiz.setPadding(p, p, Ui.dp(c, 4), p);
            tile = new FrameLayout(c);
            tile.setClipToOutline(true);
            rot = Ui.negrito(c, "", 12, Ui.TEXT);
            rot.setGravity(Gravity.CENTER);
            tile.addView(rot, new FrameLayout.LayoutParams(-1, -1));
            pasta = new ImageView(c);
            pasta.setImageDrawable(Icones.de(Icones.PASTA, Ui.CIAN));
            tile.addView(pasta, new FrameLayout.LayoutParams(Ui.dp(c, 26), Ui.dp(c, 26), Gravity.CENTER));
            img = new ImageView(c);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setVisibility(View.GONE);
            tile.addView(img, new FrameLayout.LayoutParams(-1, -1));
            int s = Ui.dp(c, 50);
            raiz.addView(tile, new LinearLayout.LayoutParams(s, s));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 4), 0);
            nome = Ui.negrito(c, "", 14, Ui.TEXT);
            nome.setSingleLine(true);
            nome.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            sub = Ui.txt(c, "", 12, Ui.SUB);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(nome);
            col.addView(sub);
            raiz.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            mais = new ImageView(c);
            mais.setImageDrawable(Icones.de(Icones.MAIS, Ui.SUB));
            mais.setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10));
            raiz.addView(mais, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
        }
    }

    // ---------------------------------------------------------------- renomear / apagar

    private void renomear(final File f) {
        Ui.entrada(this, "Renomear", f.getName(), "Salvar", s -> {
            String novo = s.trim();
            if (novo.isEmpty() || novo.contains("/") || novo.contains("\\")) {
                Toast.makeText(this, "Nome inválido.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (novo.equals(f.getName())) return;
            File dest = new File(f.getParentFile(), novo);
            if (dest.exists()) {
                Toast.makeText(this, "Já existe um item com esse nome.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!f.renameTo(dest)) {
                Toast.makeText(this, "Não consegui renomear.", Toast.LENGTH_SHORT).show();
            }
            atualizarLista();
            calcularUso();
        });
    }

    private void confirmarApagar(final File f) {
        String tipo = f.isDirectory() ? "a pasta e tudo que está dentro dela" : "o arquivo";
        Ui.confirmar(this, "Apagar este item?", "Vai apagar " + tipo + ":\n" + f.getName()
                + "\n\nEssa ação não pode ser desfeita.", "Apagar", Ui.PERIGO, () ->
                new Thread(() -> {
                    apagarRec(f);
                    h.post(() -> {
                        atualizarLista();
                        calcularUso();
                    });
                }).start());
    }

    private void confirmarApagarTudo() {
        if (ocupado) {
            Toast.makeText(this, "Espere a extração terminar.", Toast.LENGTH_SHORT).show();
            return;
        }
        Ui.confirmar(this, "Apagar tudo?",
                "Remove todos os arquivos extraídos de dentro do app e libera o espaço. "
                        + "Os ZIPs originais não são mexidos.",
                "Apagar tudo", Ui.PERIGO, () ->
                        new Thread(() -> {
                            File[] fs = root.listFiles();
                            if (fs != null) for (File f : fs) apagarRec(f);
                            h.post(() -> {
                                atual = root;
                                fecharBusca();
                                atualizarLista();
                                calcularUso();
                            });
                        }).start());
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
        new Thread(() -> {
            long total = 0;
            final Map<String, Long> mapa = new HashMap<>();
            final List<File> lista2 = new ArrayList<>();
            File[] fs = root.listFiles();
            if (fs != null) {
                for (File f : fs) {
                    long t = tamanho(f);
                    total += t;
                    mapa.put(f.getAbsolutePath(), t);
                    lista2.add(f);
                }
            }
            Collections.sort(lista2, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            final long tt = total;
            h.post(() -> {
                usoTotal = tt;
                recentes = lista2;
                tamPasta.clear();
                tamPasta.putAll(mapa);
                atualizarInicio();
            });
        }).start();
    }

    // ================================================================ progresso da extração

    private FrameLayout criarProgresso() {
        FrameLayout tela = new FrameLayout(this);
        tela.setBackground(Ui.fundoTela());
        tela.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 22);
        col.setPadding(p, Ui.dp(this, 26), p, Ui.dp(this, 22));

        col.addView(Ui.negrito(this, "Extraindo arquivos", 19, Ui.TEXT));

        anel = new Anel(this);
        col.addView(anel, lpMargem(Ui.dp(this, 190), Ui.dp(this, 190), 26));

        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        TextView tile = Ui.negrito(this, "ZIP", 11, Ui.TEXT);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(Ui.gradiente(this, 0xFF0A72F2, Ui.PRIM2, 8));
        linha.addView(tile, lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        tvProgNome = Ui.negrito(this, "", 16, Ui.TEXT);
        tvProgNome.setSingleLine(true);
        tvProgNome.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        tvProgNome.setPadding(Ui.dp(this, 10), 0, 0, 0);
        linha.addView(tvProgNome, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(linha, lpMargem(-1, -2, 24));

        tvProgInfo = Ui.txt(this, "Preparando…", 14, Ui.SUB);
        tvProgInfo.setGravity(Gravity.CENTER);
        col.addView(tvProgInfo, lpMargem(-1, -2, 8));

        barraProg = new Barra(this, 0xFF0F2A4A, Ui.PRIM2);
        col.addView(barraProg, lpMargem(-1, Ui.dp(this, 8), 20));

        LinearLayout aviso = new LinearLayout(this);
        aviso.setOrientation(LinearLayout.HORIZONTAL);
        aviso.setGravity(Gravity.CENTER_VERTICAL);
        aviso.setBackground(Ui.borda(this, Ui.CARD, 18, Ui.LINHA, 1f));
        int pa = Ui.dp(this, 14);
        aviso.setPadding(pa, pa, pa, pa);
        ImageView esc = new ImageView(this);
        esc.setImageDrawable(Icones.de(Icones.ESCUDO, Ui.VERDE));
        aviso.addView(esc, lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        TextView ta = Ui.txt(this, "Os arquivos são salvos apenas na pasta privada do aplicativo. Deixe o app aberto até terminar.", 13, Ui.TEXT);
        ta.setPadding(Ui.dp(this, 12), 0, 0, 0);
        aviso.addView(ta, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(aviso, lpMargem(-1, -2, 22));

        View espaco = new View(this);
        col.addView(espaco, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout cancelar = Ui.botaoSec(this, "Cancelar", -1, Ui.TEXT, Ui.TEXT, Ui.LINHA);
        cancelar.setOnClickListener(v -> {
            this.cancelar = true;
            tvProgInfo.setText("Cancelando…");
        });
        col.addView(cancelar, lp(-1, -2));

        tela.addView(col, new FrameLayout.LayoutParams(-1, -1));
        return tela;
    }

    private int calcPct() {
        if (modoDescomp) {
            return somaDescomp > 0 ? (int) Math.min(99, (contBytes - byteIni) * 100 / somaDescomp) : -1;
        }
        if (totalZip > 0) {
            Contador c = contAtual;
            long l = baseZip + (c == null ? 0 : c.lidos);
            return (int) Math.min(99, l * 100 / totalZip);
        }
        return -1;
    }

    private void atualizarProgresso(final String info) {
        final int pct = calcPct();
        final String nome = nomeAtual;
        h.post(() -> {
            anel.definir(pct);
            barraProg.definir(pct >= 0 ? pct / 100f : 0f);
            tvProgNome.setText(nome);
            tvProgInfo.setText(info != null ? info : contArq + " arquivos  ·  " + Ui.tam(contBytes));
        });
    }

    // ================================================================ ZIP

    private void selecionarZip() {
        if (ocupado) {
            Toast.makeText(this, "Já tem uma extração em andamento.", Toast.LENGTH_SHORT).show();
            return;
        }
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

    private long tamanhoDe(Uri u) {
        Cursor c = null;
        try {
            c = getContentResolver().query(u, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int ix = c.getColumnIndex(OpenableColumns.SIZE);
                if (ix >= 0 && !c.isNull(ix)) return c.getLong(ix);
            }
        } catch (Throwable ignorado) {
        } finally {
            if (c != null) c.close();
        }
        return -1;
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
        cancelar = false;
        cancelado = false;
        contArq = 0;
        contBytes = 0;
        baseZip = 0;
        totalZip = -1;
        modoDescomp = false;
        somaDescomp = 0;
        contAtual = null;
        erroExtracao = null;
        ultimoDestino = null;
        nomeAtual = "";
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        anel.definir(0);
        barraProg.definir(0f);
        tvProgNome.setText("");
        tvProgInfo.setText("Preparando…");
        telaProg.setVisibility(View.VISIBLE);
        new Thread(() -> {
            long total = 0;
            boolean conhecido = true;
            for (Uri u : uris) {
                long s = tamanhoDe(u);
                if (s < 0) conhecido = false;
                else total += s;
            }
            long livre = getFilesDir().getUsableSpace();
            int zipsOk = 0;
            if (conhecido && total > livre) {
                erroExtracao = "Espaço insuficiente no celular.\n\nZIP: " + Ui.tam(total)
                        + "\nLivre: " + Ui.tam(livre)
                        + "\n\nOs arquivos extraídos ocupam quase o mesmo tamanho do ZIP. "
                        + "Libere espaço e tente de novo.";
            } else {
                totalZip = conhecido ? total : -1;
                for (Uri u : uris) {
                    String nome = nomeDe(u);
                    nomeAtual = nome + ".zip";
                    File dest = destinoUnico(nome);
                    long tamZip = tamanhoDe(u);
                    int a0 = contArq;
                    long b0 = contBytes;
                    boolean ok = false;
                    try {
                        modoDescomp = false;
                        extrairStream(u, dest, nome);
                        ok = true;
                    } catch (Cancelado cx) {
                        apagarRec(dest);
                        cancelado = true;
                        break;
                    } catch (Throwable t1) {
                        apagarRec(dest);
                        contArq = a0;
                        contBytes = b0;
                        try {
                            extrairViaArquivo(u, dest, nome);
                            ok = true;
                        } catch (Cancelado cx2) {
                            apagarRec(dest);
                            cancelado = true;
                            break;
                        } catch (Throwable t2) {
                            apagarRec(dest);
                            erroExtracao = nome + ": " + t2.getMessage();
                        }
                    }
                    if (ok) {
                        zipsOk++;
                        ultimoDestino = dest;
                        dest.setLastModified(System.currentTimeMillis());
                    }
                    if (tamZip > 0) baseZip += tamZip;
                }
            }
            final int arq = contArq;
            final long bytes = contBytes;
            final String erro = erroExtracao;
            final boolean foiCancelado = cancelado;
            final File alvo = zipsOk == 1 ? ultimoDestino : null;
            h.post(() -> {
                ocupado = false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                telaProg.setVisibility(View.GONE);
                if (foiCancelado) {
                    Toast.makeText(this, "Extração cancelada.", Toast.LENGTH_SHORT).show();
                } else if (erro != null) {
                    Ui.erro(this, "Não deu pra extrair", erro);
                } else {
                    Ui.sucesso(this, "Arquivo extraído!",
                            "Os arquivos foram salvos com sucesso na pasta do app.\n"
                                    + arq + " arquivos  ·  " + Ui.tam(bytes),
                            "Ver arquivos", () -> {
                                atual = alvo != null && alvo.exists() ? alvo : root;
                                mostrarAba(1);
                            });
                }
                atualizarLista();
                calcularUso();
            });
        }).start();
    }

    private void extrairStream(Uri u, File dest, String nome) throws Exception {
        dest.mkdirs();
        InputStream raw = getContentResolver().openInputStream(u);
        if (raw == null) throw new IOException("Não consegui abrir o arquivo.");
        Contador ct = new Contador(raw);
        contAtual = ct;
        ZipInputStream zin = new ZipInputStream(new BufferedInputStream(ct, 1 << 16));
        try {
            String base = dest.getCanonicalPath() + File.separator;
            byte[] buf = new byte[1 << 16];
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (cancelar) throw new Cancelado();
                File f = new File(dest, e.getName());
                if (!f.getCanonicalPath().startsWith(base)) continue;
                if (e.isDirectory()) {
                    f.mkdirs();
                    continue;
                }
                gravar(zin, f, buf, e.getTime());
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
            modoDescomp = true;
            somaDescomp = 0;
            atualizarProgresso("Copiando o ZIP para extrair…");
            InputStream raw = getContentResolver().openInputStream(u);
            if (raw == null) throw new IOException("Não consegui abrir o arquivo.");
            byte[] buf = new byte[1 << 16];
            try {
                OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
                try {
                    int n;
                    while ((n = raw.read(buf)) != -1) {
                        if (cancelar) throw new Cancelado();
                        out.write(buf, 0, n);
                    }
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
                long soma = 0;
                Enumeration<? extends ZipEntry> en0 = zf.entries();
                while (en0.hasMoreElements()) {
                    long s = en0.nextElement().getSize();
                    if (s > 0) soma += s;
                }
                byteIni = contBytes;
                somaDescomp = soma;
                Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    if (cancelar) throw new Cancelado();
                    ZipEntry e = en.nextElement();
                    File f = new File(dest, e.getName());
                    if (!f.getCanonicalPath().startsWith(base)) continue;
                    if (e.isDirectory()) {
                        f.mkdirs();
                        continue;
                    }
                    InputStream in = zf.getInputStream(e);
                    try {
                        gravar(in, f, buf, e.getTime());
                    } finally {
                        in.close();
                    }
                }
            } finally {
                zf.close();
            }
        } finally {
            modoDescomp = false;
            tmp.delete();
        }
    }

    private void gravar(InputStream in, File f, byte[] buf, long tempo) throws IOException {
        File pai = f.getParentFile();
        if (pai != null) pai.mkdirs();
        OutputStream out = new BufferedOutputStream(new FileOutputStream(f), 1 << 16);
        try {
            int n;
            while ((n = in.read(buf)) != -1) {
                if (cancelar) throw new Cancelado();
                out.write(buf, 0, n);
                contBytes += n;
                long agora = System.currentTimeMillis();
                if (agora - ultimoUpdate > 300) {
                    ultimoUpdate = agora;
                    atualizarProgresso(null);
                }
            }
        } finally {
            out.close();
        }
        if (tempo > 0) f.setLastModified(tempo);
        contArq++;
    }
}
