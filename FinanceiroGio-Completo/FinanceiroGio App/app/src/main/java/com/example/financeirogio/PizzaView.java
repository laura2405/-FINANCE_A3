package com.example.financeirogio;


import java.util.LinkedHashMap;
import java.util.Map;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;



public class PizzaView extends View {

    private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area = new RectF();
    private Map<String, Double> dados = new LinkedHashMap<>();

    private final int[] cores = {
            Color.parseColor("#34D399"),  // verde
            Color.parseColor("#FACC15"),  // amarelo
            Color.parseColor("#A78BFA"),  // roxo
            Color.parseColor("#F87171"),  // vermelho
            Color.parseColor("#9CA3AF")   // cinza
    };

    public PizzaView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    // chama isso sempre que os valores mudam
    public void setDados(Map<String, Double> dados) {
        this.dados = dados;
        invalidate(); // manda redesenhar
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;

        double total = 0;
        for (double valor : dados.values()) total += valor;

        if (total <= 0) {
            tinta.setColor(Color.GRAY);
            tinta.setTextSize(14 * d);
            canvas.drawText("Nenhuma despesa ainda", 8 * d, 30 * d, tinta);
            return;
        }

        // Pizza do lado esquerdo
        float diametro = Math.min(getHeight(), getWidth() / 2f) - 8 * d;
        area.set(4 * d, 4 * d, 4 * d + diametro, 4 * d + diametro);

        float inicio = -90; // começa no topo
        int i = 0;
        for (Map.Entry<String, Double> item : dados.entrySet()) {
            if (item.getValue() > 0) {
                float angulo = (float) (item.getValue() / total * 360);
                tinta.setColor(cores[i % cores.length]);
                canvas.drawArc(area, inicio, angulo, true, tinta);
                inicio += angulo;
            }
            i++;
        }

        // Legenda do lado direito
        tinta.setTextSize(13 * d);
        float x = diametro + 24 * d;
        float y = 24 * d;
        i = 0;
        for (Map.Entry<String, Double> item : dados.entrySet()) {
            if (item.getValue() > 0) {
                tinta.setColor(cores[i % cores.length]);
                canvas.drawCircle(x, y - 4 * d, 5 * d, tinta);
                tinta.setColor(Color.DKGRAY);
                canvas.drawText(item.getKey(), x + 14 * d, y, tinta);
                y += 26 * d;
            }
            i++;
        }
    }
}