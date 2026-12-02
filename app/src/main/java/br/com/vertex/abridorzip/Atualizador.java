package br.com.vertex.abridorzip;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Confere se existe versão nova na Release do GitHub e baixa sozinho. */
final class Atualizador {
    private static final String API =
            "https://api.github.com/repos/waltestemg-sketch/Zip/releases/tags/apk-latest";

    private Atualizador() {
    }

    static void verificar(final Activity a, final Handler h, final boolean manual) {
        new Thread(new Runnable() {
            @Override
            @SuppressWarnings("deprecation")
            public void run() {
                try {
                    int atual = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                    File dir = new File(a.getCacheDir(), "update");

                    HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(15000);
                    c.setRequestProperty("User-Agent", "AbridorZip");
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    if (c.getResponseCode() != 200) {
                        if (manual) aviso(a, h, "Não consegui conferir agora (sem internet ou repositório privado).");
                        return;
                    }
                    JSONObject o = new JSONObject(lerTudo(c.getInputStream()));

                    int nova = 0;
                    Matcher m = Pattern.compile("versionCode=(\\d+)").matcher(o.optString("body", ""));
                    if (m.find()) nova = Integer.parseInt(m.group(1));
                    if (nova <= atual) {
                        apagar(dir);
                        if (manual) aviso(a, h, "Você já está na versão mais recente.");
                        return;
                    }

                    String url = null;
                    JSONArray as = o.getJSONArray("assets");
                    for (int i = 0; i < as.length(); i++) {
                        JSONObject x = as.getJSONObject(i);
                        if (x.getString("name").endsWith(".apk")) url = x.getString("browser_download_url");
                    }
                    if (url == null) return;

                    dir.mkdirs();
                    final File apk = new File(dir, "AbridorZip.apk");
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(a, "Baixando a versão nova do app…", Toast.LENGTH_LONG).show();
                        }
                    });
                    baixar(url, apk);
                    if (apk.length() < 100000) return;
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            instalar(a, apk);
                        }
                    });
                } catch (Throwable ignorado) {
                    if (manual) aviso(a, h, "Não consegui conferir agora (sem internet ou repositório privado).");
                }
            }
        }).start();
    }

    private static void aviso(final Activity a, Handler h, final String msg) {
        h.post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static void instalar(Activity a, File apk) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(a, "Ative \"Permitir desta fonte\" para o app se atualizar sozinho.",
                        Toast.LENGTH_LONG).show();
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
                return;
            }
            Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".fp", apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(a, "Não consegui abrir o instalador: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void baixar(String url, File destino) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "AbridorZip");
        if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
        InputStream in = c.getInputStream();
        try {
            OutputStream out = new FileOutputStream(destino);
            try {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private static String lerTudo(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    private static void apagar(File f) {
        if (!f.exists()) return;
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) apagar(x);
        f.delete();
    }
}
