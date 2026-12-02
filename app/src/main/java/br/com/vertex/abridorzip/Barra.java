package br.com.vertex.abridorzip;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Barra de progresso fina e arredondada. */
final class Barra extends View {
    private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float fr = 0f;

    Barra(Context c, int corTrilho, int corPreenchimento) {
        super(c);
        pt.setColor(corTrilho);
        pf.setColor(corPreenchimento);
    }

    void definir(float fracao) {
        fr = Math.max(0f, Math.min(1f, fracao));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        r.set(0, 0, w, h);
        c.drawRoundRect(r, h / 2f, h / 2f, pt);
        if (fr > 0f) {
            r.set(0, 0, Math.max(h, w * fr), h);
            c.drawRoundRect(r, h / 2f, h / 2f, pf);
        }
    }
}
