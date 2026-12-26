package com.RobinNotBad.BiliClientNE.activity.base;

import static com.RobinNotBad.BiliClientNE.activity.dynamic.DynamicActivity.getRelayDynamicLauncher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.RecyclerView;

import com.RobinNotBad.BiliClientNE.BiliTerminal;
import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.event.SnackEvent;
import com.RobinNotBad.BiliClientNE.event.ThemeChangedEvent;
import com.RobinNotBad.BiliClientNE.theme.ThemeManager;
import com.RobinNotBad.BiliClientNE.ui.widget.ArcTimeText;
import com.RobinNotBad.BiliClientNE.ui.widget.recycler.CustomGridManager;
import com.RobinNotBad.BiliClientNE.ui.widget.recycler.CustomLinearManager;
import com.RobinNotBad.BiliClientNE.util.AsyncLayoutInflaterX;
import com.RobinNotBad.BiliClientNE.util.Logu;
import com.RobinNotBad.BiliClientNE.util.MsgUtil;
import com.RobinNotBad.BiliClientNE.theme.ThemeApplier;
import com.RobinNotBad.BiliClientNE.util.SharedPreferencesUtil;
import com.RobinNotBad.BiliClientNE.util.ToolsUtil;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;


public class BaseActivity extends AppCompatActivity {
    public int window_width, window_height;
    public Context old_context;
    public final ActivityResultLauncher<Intent> relayDynamicLauncher = getRelayDynamicLauncher(this);
    public boolean force_single_column = false;

    //硬件加速由 BiliTerminal 统一处理，各 Activity 无需单独设置
    @Override
    protected void attachBaseContext(Context newBase) {
        old_context = newBase;
        super.attachBaseContext(BiliTerminal.getFitDisplayContext(newBase));
    }

    //调整页面边距，参考了hankmi的方式
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        setRequestedOrientation(SharedPreferencesUtil.getBoolean("ui_landscape", false)
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        super.onCreate(savedInstanceState);

        int paddingH_percent = SharedPreferencesUtil.getInt("paddingH_percent", 0);
        int paddingV_percent = SharedPreferencesUtil.getInt("paddingV_percent", 0);

        WindowManager windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        Display display = windowManager.getDefaultDisplay();
        DisplayMetrics metrics = new DisplayMetrics();
        if (Build.VERSION.SDK_INT >= 17) display.getRealMetrics(metrics);
        else display.getMetrics(metrics);

        int scrW = metrics.widthPixels;
        int scrH = metrics.heightPixels;
        if (paddingH_percent != 0 || paddingV_percent != 0) {
            Logu.d("debug", "调整边距");
            int paddingH = scrW * paddingH_percent / 100;
            int paddingT = scrH * paddingV_percent / 100;
            int paddingB = paddingT;
            if (SharedPreferencesUtil.getBoolean("player_ui_round", false))
                paddingB += scrH * 0.03;
            window_width = scrW - paddingH * 2;
            window_height = scrH - paddingT - paddingB;
            View decorView = this.getWindow().getDecorView();
            View contentView = decorView.findViewById(android.R.id.content);
            if (contentView != null) {
                contentView.setPadding(paddingH, paddingT, paddingH, paddingB);
            } else {
                decorView.setPadding(paddingH, paddingT, paddingH, paddingB);
            }
        } else {
            window_width = scrW;
            window_height = scrH;
        }

        // 随便加的
        int density;
        if ((density = SharedPreferencesUtil.getInt("density", -1)) >= 72) {
            setDensity(density);
        }

        // 主题：窗口背景（纯色或背景图+scrim）
        ThemeApplier.setupWindow(this);
    }

    // ---------------------------------------------------------------- 主题扼点

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        ThemeApplier.applyContent(findViewById(android.R.id.content));
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        ThemeApplier.applyContent(findViewById(android.R.id.content));
    }

    @Override
    public void setContentView(View view, android.view.ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        ThemeApplier.applyContent(findViewById(android.R.id.content));
    }

    @Override
    public void onBackPressed() {
        if (!SharedPreferencesUtil.getBoolean("back_disable", false)) super.onBackPressed();
    }

    public void setPageName(String name) {
        TextView textView = findViewById(R.id.pageName);
        if (textView != null) textView.setText(name);
    }

    public void setTopbarExit() {
        View view = findViewById(R.id.top);
        if (view == null) return;
        if (Build.VERSION.SDK_INT > 17 && view.hasOnClickListeners()) return;
        view.setOnClickListener(view1 -> {
            if (Build.VERSION.SDK_INT < 17 || !isDestroyed()) {
                finish();
            }
        });
        Logu.d("debug", "set_exit");
    }

    public void setRound() {
        //圆屏适配
        boolean round = SharedPreferencesUtil.getBoolean("player_ui_round", false);

        TextView pagename = findViewById(R.id.pageName);
        TextView clock = findViewById(R.id.timeText);
        if (pagename != null) {
            pagename.setMaxLines(1);
            pagename.setEllipsize(TextUtils.TruncateAt.END);
            if (round) {
                try {
                    ViewGroup.LayoutParams params = pagename.getLayoutParams();
                    int paddingH = (int) (window_width * 0.18);
                    int paddingV = (int) (window_width * 0.03);
                    pagename.setPadding(paddingH, paddingV, paddingH, 0);
                    if (params instanceof RelativeLayout.LayoutParams) {
                        RelativeLayout.LayoutParams clockParams = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        clockParams.addRule(RelativeLayout.CENTER_HORIZONTAL);
                        clock.setLayoutParams(clockParams);
                        clock.setAlpha(0.85f);
                        clock.setTextSize(12);

                        RelativeLayout.LayoutParams pnParams = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        pnParams.addRule(RelativeLayout.CENTER_HORIZONTAL);
                        pnParams.topMargin = (int) (window_height * 0.01) + ToolsUtil.sp2px(12);
                        pnParams.bottomMargin = (int) (window_height * 0.01);
                        pagename.setLayoutParams(pnParams);
                        pagename.setPadding(0, 0, ToolsUtil.dp2px(5), 0);
                        Logu.d("round", "ok");
                    }
                } catch (Throwable e) {
                    MsgUtil.err("圆屏适配执行错误：", e);
                }
            }
        }

        // 圆屏启用时：顶栏的直线 timeText 换成沿圆弧排布的 arcTimeText
        applyArcClock(round, clock);
    }

    /**
     * 圆屏适配的时间控件切换：
     * 启用圆屏时隐藏顶栏的 timeText（TextClock），在同一个顶栏里放一个 ArcTimeText（id=arcTimeText），
     * 沿圆屏顶部圆弧排布时间；关闭圆屏时移除 arcTimeText 并恢复 timeText。
     *
     * <p>幂等：onStart 每次返回、asyncInflate 完成后都会重调 setRound，已有 arcTimeText 时只刷新样式。
     */
    private void applyArcClock(boolean round, TextView clock) {
        if (clock == null || !(clock.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) clock.getParent();
        View arc = parent.findViewById(R.id.arcTimeText);

        if (!round) {
            if (arc != null) {
                parent.removeView(arc);
                clock.setVisibility(View.VISIBLE);
            }
            return;
        }

        // 只接受标准顶栏（id=top 的 RelativeLayout）：正文里也可能有 id 为 timeText 的控件（如视频详情页的发布时间）
        if (!(parent instanceof RelativeLayout) || parent.getId() != R.id.top) return;

        if (arc == null) {
            ArcTimeText arcTime = new ArcTimeText(this);
            arcTime.setId(R.id.arcTimeText);
            RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.addRule(RelativeLayout.CENTER_HORIZONTAL);
            lp.topMargin = ToolsUtil.dp2px(1);
            parent.addView(arcTime, lp);
            arc = arcTime;
        }

        // 与圆屏下 timeText 的观感对齐：同色（已由主题染过 timeText）、12sp、0.85 透明度
        if (arc instanceof ArcTimeText) {
            ArcTimeText arcTime = (ArcTimeText) arc;
            arcTime.setTextColor(clock.getCurrentTextColor());
            arcTime.setTextSizeSp(12);
            arcTime.setAlpha(0.85f);
        }
        clock.setVisibility(View.GONE);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (Build.VERSION.SDK_INT < 17 || !isDestroyed()) {
                finish();
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    public void report(Exception e) {
        runOnUiThread(() -> MsgUtil.err(getClassName(), e));
    }

    private boolean eventBusInit = false;

    @Override
    protected void onStart() {
        super.onStart();
        if (!(this instanceof InstanceActivity)) setTopbarExit();
        setRound();
        if (!eventBusInit) {
            EventBus.getDefault().register(this);
            eventBusInit = true;
        }
        // 主题惰性兜底（仿 DPI 机制）：stop 期间主题变了，回栈时立即重建。
        // 只有曾被染色（带 generation 标签）的页面才触发，避免未染色页面循环重建。
        ThemeManager tm = ThemeManager.getInstance();
        if (tm != null && tm.isReady()) {
            View content = findViewById(android.R.id.content);
            Object gen = content == null ? null : content.getTag(R.id.theme_applied_gen);
            if (gen instanceof Integer && ((Integer) gen) != tm.getGeneration()) {
                recreate();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (eventBusEnabled()) {
            SnackEvent snackEvent;
            if ((snackEvent = EventBus.getDefault().getStickyEvent(SnackEvent.class)) != null)
                onEvent(snackEvent);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (eventBusInit) {
            EventBus.getDefault().unregister(this);
            eventBusInit = false;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    public void onEvent(SnackEvent event) {
        if (!eventBusEnabled()) return;
        if (isDestroyed()) return;
        MsgUtil.processSnackEvent(event, getWindow().getDecorView().getRootView());
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onEvent(ThemeChangedEvent event) {
        if (isDestroyed() || isFinishing()) return;
        // 只对前台（started）页面即时重建；已 stop 的栈内页面由 onStart 惰性兜底，
        // 避免对 stopped Activity 调 recreate() 导致状态异常
        if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) return;
        recreate();
    }

    protected boolean eventBusEnabled() {
        return SharedPreferencesUtil.getBoolean(SharedPreferencesUtil.SNACKBAR_ENABLE, true);
    }

    public void setDensity(int targetDensityDpi) {
        if (Build.VERSION.SDK_INT < 17) return;
        Resources resources = getResources();

        if (resources.getConfiguration().densityDpi == targetDensityDpi) return;

        Configuration configuration = resources.getConfiguration();
        configuration.densityDpi = targetDensityDpi;
        configuration.fontScale = 1f;
        resources.updateConfiguration(configuration, resources.getDisplayMetrics());
    }

    protected void asyncInflate(int id, InflateCallBack callBack) {
        setContentView(R.layout.activity_loading);
        new AsyncLayoutInflaterX(this).inflate(id, null, (view, layoutId, parent) -> {
            setContentView(view);

            if (this instanceof InstanceActivity) ((InstanceActivity) this).setMenuClick();
            else setTopbarExit();

            setRound();
            callBack.finishInflate(view, layoutId);
        });
    }

    protected interface InflateCallBack {
        void finishInflate(View view, int id);
    }

    public RecyclerView.LayoutManager getLayoutManager() {
        return SharedPreferencesUtil.getBoolean("ui_landscape", false) && !force_single_column
                ? new CustomGridManager(this, 3)
                : new CustomLinearManager(this);
    }

    public void setForceSingleColumn() {
        force_single_column = true;
    }

    @Override
    public boolean isDestroyed() {
        return getLifecycle().getCurrentState().equals(Lifecycle.State.DESTROYED) || isFinishing();
    }

    public String getClassName() {
        return this.getClass().getSimpleName();
    }
}
