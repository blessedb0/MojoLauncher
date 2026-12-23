package git.artdeell.mojo.input.handleview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Compact VOID-branded handle for the in-game side menu.
 */
public class DrawerPullButton extends View {
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DrawerPullButton(Context context) {
        super(context);
        init();
    }

    public DrawerPullButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setAlpha(0.92f);
        setContentDescription("Abrir menu do VOID");
        setClickable(true);
        backgroundPaint.setColor(Color.rgb(18, 18, 18));
        backgroundPaint.setStyle(Paint.Style.FILL);
        markPaint.setColor(Color.WHITE);
        markPaint.setStyle(Paint.Style.STROKE);
        markPaint.setStrokeWidth(Math.max(2f, getResources().getDisplayMetrics().density * 2.4f));
        markPaint.setStrokeCap(Paint.Cap.SQUARE);
        markPaint.setStrokeJoin(Paint.Join.MITER);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float inset = Math.max(2f, getResources().getDisplayMetrics().density * 2f);
        canvas.drawRoundRect(inset, 0, w - inset, h + h * 0.55f,
                h * 0.48f, h * 0.48f, backgroundPaint);

        // Symmetrical angular V mark, matching the VOID app identity.
        float cx = w / 2f;
        float top = h * 0.22f;
        float bottom = h * 0.78f;
        float half = Math.min(h * 0.27f, w * 0.18f);
        Path v = new Path();
        v.moveTo(cx - half, top);
        v.lineTo(cx, bottom);
        v.lineTo(cx + half, top);
        canvas.drawPath(v, markPaint);
    }
}
