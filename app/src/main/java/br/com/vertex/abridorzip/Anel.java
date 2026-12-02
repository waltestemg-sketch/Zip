package br.com.vertex.abridorzip;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Anel de progresso com a porcentagem no meio. */
final class Anel extends View {
    private final Paint trilho = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint texto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int pct = -1;

    Anel(Context c) {
        super(c);
        float espessura = Ui.dp(c, 12);
        trilho.setStyle(Paint.Style.STROKE);
        trilho.setStrokeWidth(espessura);
        trilho.setColor(0xFF0F2A4A);
        arco.setStyle(Paint.Style.STROKE);
        arco.setStrokeWidth(espessura);
        arco.setStrokeCap(Paint.Cap.ROUND);
        arco.setColor(Ui.CIAN);
        texto.setColor(Ui.TEXT);
        texto.setTextAlign(Paint.Align.CENTER);
        texto.setTypeface(Typeface.DEFAULT_BOLD);
        texto.setTextSize(c.getResources().getDisplayMetrics().scaledDensity * 38f);
    }

    void definir(int porcento) {
        pct = porcento;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float m = trilho.getStrokeWidth() / 2f + 2f;
        r.set(m, m, getWidth() - m, getHeight() - m);
        c.drawArc(r, 0f, 360f, false, trilho);
        if (pct >= 0) c.drawArc(r, -90f, 360f * Math.min(100, pct) / 100f, false, arco);
        String t = pct >= 0 ? pct + "%" : "…";
        c.drawText(t, getWidth() / 2f, getHeight() / 2f + texto.getTextSize() * 0.35f, texto);
    }
}
