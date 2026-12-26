package com.RobinNotBad.BiliClientNE.ui.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.text.SimpleDateFormat;

/**
 * 圆屏适配专用的「弧形时间」：把 HH:mm 沿一段向上凸起的圆弧逐字排开，替代圆屏模式下
 * 顶栏那条被圆角切得别扭的直线 {@link TextClock}。
 *
 * <p>几何：以 (宽/2, 基线圆心) 为圆心画一段顶部圆弧，每个字符按字宽占总宽的比例落在对应的
 * 弧长角度上，并绕自身中心旋转到切线方向，使字脚贴着弧线、字头朝外。
 *
 * <p>半径 R 默认取文字总宽的 1.25 倍（整条弧约 46°），两端比中央低约 3dp——在 240dp 的
 * 圆表上既有明显弧度，又不会把两端甩下去压到标题；也可以用 {@link #setArcRadius(float)}
 * 显式指定（例如直接给窗口半径）。
 *
 * <p>刷新节奏与 {@link TextClock} 一致：对齐到下一分钟整点刷新，不轮询。
 */
public class ArcTimeText extends View {

    public ArcTimeText(Context context) {
        super(context);
        init();
    }

    public ArcTimeText(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ArcTimeText(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public ArcTimeText(Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        init();
    }

    @SuppressLint("SimpleDateFormat")
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm");

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String text = "";
    /** 显式指定的弧半径（px）；<=0 时按文字宽度自适应 */
    private float arcRadius = -1f;
    /** onMeasure 里算好的文字总宽与半径，onDraw 直接复用，避免每帧重复测量 */
    private float measuredLength;
    private float measuredRadius;
    private boolean stopped = false;

    private void init() {
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12,
                getResources().getDisplayMetrics()));
        text = dateFormat.format(System.currentTimeMillis());
    }

    public void setTextColor(int color) {
        if (paint.getColor() == color) return;
        paint.setColor(color);
        invalidate();
    }

    public int getTextColor() {
        return paint.getColor();
    }

    public void setTextSizeSp(float sp) {
        float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp,
                getResources().getDisplayMetrics());
        if (Math.abs(paint.getTextSize() - px) < 0.01f) return;
        paint.setTextSize(px);
        requestLayout();
        invalidate();
    }

    /** 显式指定弧半径（px）；传 <=0 恢复按文字宽度自适应 */
    public void setArcRadius(float radiusPx) {
        if (arcRadius == radiusPx) return;
        arcRadius = radiusPx;
        requestLayout();
        invalidate();
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            removeCallbacks(this);
            if (stopped) return;

            long now = System.currentTimeMillis();
            String t = dateFormat.format(now);
            if (!t.equals(text)) {
                text = t;
                requestLayout();
                invalidate();
            }

            long next = 60000 - now % 60000;
            postDelayed(this, next);
        }
    };

    public void startTick() {
        stopped = false;
        ticker.run();
    }

    public void stopTick() {
        stopped = true;
        removeCallbacks(ticker);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startTick();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopTick();
    }

    @Override
    public void onScreenStateChanged(int screenState) {
        super.onScreenStateChanged(screenState);
        if (screenState == SCREEN_STATE_ON) startTick();
        else stopTick();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (isVisible) startTick();
        else stopTick();
    }

    private float textLength() {
        float len = 0f;
        for (int i = 0; i < text.length(); i++) {
            len += paint.measureText(text, i, i + 1);
        }
        return len;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float length = textLength();
        // 半径太小会把字甩到圆心下方；至少留出半弦长 + 1 的余量
        float radius = arcRadius > 0 ? arcRadius : length * 1.25f;
        radius = Math.max(radius, length * 0.75f + 1f);
        measuredLength = length;
        measuredRadius = radius;

        float half = length / 2f;
        float sag = radius - (float) Math.sqrt(Math.max(0f, radius * radius - half * half));

        // 两侧各多留 2px 抗锯齿余量，防止最外两字的笔画被裁
        int w = (int) Math.ceil(length) + 4;
        int h = (int) Math.ceil(-paint.ascent() + paint.descent() + sag) + 2;
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (text.isEmpty()) return;
        float length = measuredLength > 0 ? measuredLength : textLength();
        float radius = measuredRadius > 0 ? measuredRadius : Math.max(length * 1.25f, 1f);

        float cx = getWidth() / 2f;
        // 圆弧最高点的基线：让字头贴住视图顶部（+1px 抗锯齿余量）
        float baselineTop = -paint.ascent() + 1f;
        float cy = baselineTop + radius;

        float cursor = 0f;
        for (int i = 0; i < text.length(); i++) {
            String ch = text.substring(i, i + 1);
            float advance = paint.measureText(ch);
            float mid = cursor + advance / 2f;
            cursor += advance;

            // 相对弧顶中点的偏角（弧度）；左侧为负、右侧为正
            double theta = (mid - length / 2f) / radius;
            float x = cx + (float) (radius * Math.sin(theta));
            float y = cy - (float) (radius * Math.cos(theta));

            canvas.save();
            canvas.rotate((float) Math.toDegrees(theta), x, y);
            canvas.drawText(ch, x - advance / 2f, y, paint);
            canvas.restore();
        }
    }
}
