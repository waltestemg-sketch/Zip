package br.com.vertex.abridorzip;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Ícones desenhados em código (sem arquivos de imagem). Grade de 24x24. */
final class Icones {
    static final int HOME = 0, PASTA = 1, ENGR = 2, BUSCA = 3, MAIS = 4, VOLTAR = 5, CHEV_D = 6,
            ESCUDO = 7, LIXO = 8, LAPIS = 9, ABRIR = 10, OK = 11, ALERTA = 12, INFO = 13,
            CHEV_E = 14, ORDEM = 15, FECHAR = 16;

    private Icones() {
    }

    static Drawable de(int tipo, int cor) {
        return new D(tipo, cor);
    }

    private static class D extends Drawable {
        private final int tipo;
        private final int cor;
        private final Paint tr = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pr = new Paint(Paint.ANTI_ALIAS_FLAG);

        D(int tipo, int cor) {
            this.tipo = tipo;
            this.cor = cor;
            tr.setStyle(Paint.Style.STROKE);
            tr.setStrokeCap(Paint.Cap.ROUND);
            tr.setStrokeJoin(Paint.Join.ROUND);
            tr.setStrokeWidth(2f);
            tr.setColor(cor);
            pr.setStyle(Paint.Style.FILL);
            pr.setColor(cor);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            c.save();
            c.translate(b.left, b.top);
            float s = Math.min(b.width(), b.height()) / 24f;
            c.scale(s, s);
            desenhar(c);
            c.restore();
        }

        private void linhas(Canvas c, float... p) {
            Path pa = new Path();
            pa.moveTo(p[0], p[1]);
            for (int i = 2; i < p.length; i += 2) pa.lineTo(p[i], p[i + 1]);
            c.drawPath(pa, tr);
        }

        private void desenhar(Canvas c) {
            switch (tipo) {
                case HOME:
                    linhas(c, 3f, 11.5f, 12f, 4f, 21f, 11.5f);
                    linhas(c, 5.5f, 10f, 5.5f, 20f, 10f, 20f, 10f, 14.5f, 14f, 14.5f, 14f, 20f, 18.5f, 20f, 18.5f, 10f);
                    break;
                case PASTA:
                    c.drawRoundRect(new RectF(2.5f, 4.5f, 11f, 10f), 1.6f, 1.6f, pr);
                    c.drawRoundRect(new RectF(2.5f, 7f, 21.5f, 19.5f), 2.6f, 2.6f, pr);
                    break;
                case ENGR:
                    for (int k = 0; k < 8; k++) {
                        c.save();
                        c.rotate(k * 45f, 12f, 12f);
                        Paint t = new Paint(tr);
                        t.setStrokeWidth(2.8f);
                        c.drawLine(12f, 2.6f, 12f, 5.6f, t);
                        c.restore();
                    }
                    c.drawCircle(12f, 12f, 6.4f, tr);
                    c.drawCircle(12f, 12f, 2.4f, tr);
                    break;
                case BUSCA:
                    c.drawCircle(10.5f, 10.5f, 6f, tr);
                    c.drawLine(15f, 15f, 20.5f, 20.5f, tr);
                    break;
                case MAIS:
                    c.drawCircle(12f, 5f, 1.9f, pr);
                    c.drawCircle(12f, 12f, 1.9f, pr);
                    c.drawCircle(12f, 19f, 1.9f, pr);
                    break;
                case VOLTAR:
                    linhas(c, 19.5f, 12f, 5f, 12f);
                    linhas(c, 11f, 6f, 5f, 12f, 11f, 18f);
                    break;
                case CHEV_D:
                    linhas(c, 9f, 5f, 16f, 12f, 9f, 19f);
                    break;
                case CHEV_E:
                    linhas(c, 15f, 5f, 8f, 12f, 15f, 19f);
                    break;
                case ESCUDO: {
                    Path p = new Path();
                    p.moveTo(12f, 2.5f);
                    p.lineTo(20f, 5.5f);
                    p.lineTo(20f, 12f);
                    p.cubicTo(20f, 17f, 16.5f, 20.5f, 12f, 21.5f);
                    p.cubicTo(7.5f, 20.5f, 4f, 17f, 4f, 12f);
                    p.lineTo(4f, 5.5f);
                    p.close();
                    c.drawPath(p, pr);
                    Paint ck = new Paint(tr);
                    ck.setColor(0xFF061326);
                    ck.setStrokeWidth(2.4f);
                    Path v = new Path();
                    v.moveTo(8.3f, 12f);
                    v.lineTo(10.8f, 14.5f);
                    v.lineTo(15.6f, 9.4f);
                    c.drawPath(v, ck);
                    break;
                }
                case LIXO:
                    linhas(c, 4f, 7f, 20f, 7f);
                    linhas(c, 9f, 7f, 9f, 4.5f, 15f, 4.5f, 15f, 7f);
                    linhas(c, 6f, 7f, 7f, 20f, 17f, 20f, 18f, 7f);
                    linhas(c, 10f, 10.5f, 10f, 16.5f);
                    linhas(c, 14f, 10.5f, 14f, 16.5f);
                    break;
                case LAPIS:
                    linhas(c, 4f, 20f, 8.5f, 19f, 19.5f, 8f, 16f, 4.5f, 5f, 15.5f, 4f, 20f);
                    linhas(c, 13.5f, 7f, 17f, 10.5f);
                    break;
                case ABRIR:
                    linhas(c, 18f, 13f, 18f, 19f, 5f, 19f, 5f, 6f, 11f, 6f);
                    linhas(c, 14f, 4f, 20f, 4f, 20f, 10f);
                    linhas(c, 20f, 4f, 11f, 13f);
                    break;
                case OK: {
                    c.drawCircle(12f, 12f, 10f, pr);
                    Paint ck = new Paint(tr);
                    ck.setColor(0xFFFFFFFF);
                    ck.setStrokeWidth(2.8f);
                    Path v = new Path();
                    v.moveTo(7.3f, 12.6f);
                    v.lineTo(10.4f, 15.6f);
                    v.lineTo(16.8f, 9f);
                    c.drawPath(v, ck);
                    break;
                }
                case ALERTA: {
                    Paint t = new Paint(pr);
                    t.setStrokeJoin(Paint.Join.ROUND);
                    t.setStyle(Paint.Style.FILL_AND_STROKE);
                    t.setStrokeWidth(2.4f);
                    Path p = new Path();
                    p.moveTo(12f, 4f);
                    p.lineTo(21f, 19.5f);
                    p.lineTo(3f, 19.5f);
                    p.close();
                    c.drawPath(p, t);
                    Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
                    d.setColor(0xFF2A2000);
                    d.setStyle(Paint.Style.STROKE);
                    d.setStrokeCap(Paint.Cap.ROUND);
                    d.setStrokeWidth(2.2f);
                    c.drawLine(12f, 9.5f, 12f, 14f, d);
                    d.setStyle(Paint.Style.FILL);
                    c.drawCircle(12f, 16.8f, 1.2f, d);
                    break;
                }
                case INFO:
                    c.drawCircle(12f, 12f, 9f, tr);
                    c.drawCircle(12f, 7.8f, 1.2f, pr);
                    linhas(c, 12f, 11f, 12f, 17f);
                    break;
                case ORDEM:
                    linhas(c, 4f, 7f, 20f, 7f);
                    linhas(c, 4f, 12f, 15f, 12f);
                    linhas(c, 4f, 17f, 10f, 17f);
                    break;
                case FECHAR:
                    linhas(c, 6f, 6f, 18f, 18f);
                    linhas(c, 18f, 6f, 6f, 18f);
                    break;
                default:
                    break;
            }
        }

        @Override
        public void setAlpha(int a) {
            tr.setAlpha(a);
            pr.setAlpha(a);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            tr.setColorFilter(f);
            pr.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
