package br.com.vertex.abridorzip;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Miniaturas {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(300);
    private static final ExecutorService EX = Executors.newFixedThreadPool(2);

    private Miniaturas() {
    }

    static void carregar(final File f, final ImageView iv, final boolean video, final Handler h) {
        final String key = f.getAbsolutePath() + "|" + f.lastModified();
        iv.setTag(key);
        Bitmap c = CACHE.get(key);
        if (c != null) {
            iv.setImageBitmap(c);
            iv.setVisibility(View.VISIBLE);
            return;
        }
        iv.setImageDrawable(null);
        iv.setVisibility(View.GONE);
        EX.execute(new Runnable() {
            @Override
            public void run() {
                if (!key.equals(iv.getTag())) return;
                Bitmap b = null;
                try {
                    b = video ? doVideo(f) : doImagem(f);
                } catch (Throwable ignorado) {
                }
                if (b == null) return;
                CACHE.put(key, b);
                final Bitmap fb = b;
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        if (key.equals(iv.getTag())) {
                            iv.setImageBitmap(fb);
                            iv.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        });
    }

    private static Bitmap doImagem(File f) {
        String p = f.getAbsolutePath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(p, o);
        int m = Math.max(o.outWidth, o.outHeight);
        if (m <= 0) return null;
        int s = 1;
        while (m / s > 300) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        Bitmap b = BitmapFactory.decodeFile(p, o2);
        if (b == null) return null;
        int rot = 0;
        try {
            int ori = new ExifInterface(p).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            if (ori == 6) rot = 90;
            else if (ori == 3) rot = 180;
            else if (ori == 8) rot = 270;
        } catch (Throwable ignorado) {
        }
        if (rot != 0) {
            Matrix mx = new Matrix();
            mx.postRotate(rot);
            b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), mx, true);
        }
        return b;
    }

    private static Bitmap doVideo(File f) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getAbsolutePath());
            Bitmap b = r.getFrameAtTime(0);
            if (b == null) return null;
            int m = Math.max(b.getWidth(), b.getHeight());
            if (m > 300) {
                float k = 300f / m;
                b = Bitmap.createScaledBitmap(b, Math.max(1, (int) (b.getWidth() * k)),
                        Math.max(1, (int) (b.getHeight() * k)), true);
            }
            return b;
        } finally {
            try {
                r.release();
            } catch (Exception ignorado) {
            }
        }
    }
}
