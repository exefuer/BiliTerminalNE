package com.RobinNotBad.BiliClientNE.activity;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Process;
import android.text.TextUtils;
import android.util.Log;
import android.util.Pair;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.lifecycle.Lifecycle;

import com.RobinNotBad.BiliClientNE.BiliTerminal;
import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.activity.base.BaseActivity;
import com.RobinNotBad.BiliClientNE.activity.base.InstanceActivity;
import com.RobinNotBad.BiliClientNE.activity.dynamic.DynamicActivity;
import com.RobinNotBad.BiliClientNE.activity.live.RecommendLiveActivity;
import com.RobinNotBad.BiliClientNE.activity.message.MessageActivity;
import com.RobinNotBad.BiliClientNE.activity.search.SearchActivity;
import com.RobinNotBad.BiliClientNE.activity.settings.SettingMainActivity;
import com.RobinNotBad.BiliClientNE.activity.settings.login.LoginActivity;
import com.RobinNotBad.BiliClientNE.activity.user.MySpaceActivity;
import com.RobinNotBad.BiliClientNE.activity.video.PopularActivity;
import com.RobinNotBad.BiliClientNE.activity.video.PreciousActivity;
import com.RobinNotBad.BiliClientNE.activity.video.RankingActivity;
import com.RobinNotBad.BiliClientNE.activity.video.RecommendActivity;
import com.RobinNotBad.BiliClientNE.activity.video.TimelineActivity;
import com.RobinNotBad.BiliClientNE.activity.video.local.LocalListActivity;
import com.RobinNotBad.BiliClientNE.util.SharedPreferencesUtil;
import com.RobinNotBad.BiliClientNE.theme.ThemeApplier;
import com.RobinNotBad.BiliClientNE.theme.ThemeCompat;
import com.RobinNotBad.BiliClientNE.theme.ThemeManager;
import com.RobinNotBad.BiliClientNE.theme.ThemePalette;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import androidx.core.util.ObjectsCompat;

//菜单页面
//2023-07-14

public class MenuActivity extends BaseActivity {

    private String from;
    private MaterialButton dynamicButton;
    private MaterialButton messageButton;
    private boolean styled;

    /**
     * 在排序设置和Splash中使用到的，
     * 需要使用排序，故用了LinkedHashMap
     * 请不要让它的顺序被打乱（
     */
    public static final Map<String, Pair<String, Class<? extends InstanceActivity>>> btnNames = new LinkedHashMap<>() {{
        put("recommend", new Pair<>("推荐", RecommendActivity.class));
        put("popular", new Pair<>("热门", PopularActivity.class));
        put("precious", new Pair<>("入站必刷", PreciousActivity.class));
        put("ranking", new Pair<>("全站排行榜", RankingActivity.class));
        put("live", new Pair<>("直播", RecommendLiveActivity.class));
        put("timeline", new Pair<>("时间线", TimelineActivity.class));
        put("search", new Pair<>("搜索", SearchActivity.class));
        put("dynamic", new Pair<>("动态", DynamicActivity.class));
        put("myspace", new Pair<>("我的", MySpaceActivity.class));
        put("message", new Pair<>("消息", MessageActivity.class));
        put("local", new Pair<>("缓存", LocalListActivity.class));
        put("settings", new Pair<>("设置", SettingMainActivity.class));
    }};

    long time;

    @SuppressLint({"MissingInflatedId", "InflateParams"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);


        time = System.currentTimeMillis();
        Log.e("debug", "MenuActivity onCreate: " + time);

        Intent intent = getIntent();
        from = intent.getStringExtra("from");
        if (from != null) {
            Log.d("debug-menu", from);
            if (btnNames.containsKey(from))
                setPageName(ObjectsCompat.requireNonNull(btnNames.get(from)).first);
        }

        findViewById(R.id.top).setOnClickListener(view -> finish());

        List<String> btnList;

        String sortConf = SharedPreferencesUtil.getString(SharedPreferencesUtil.MENU_SORT, "");
        Log.e("debug_sort", sortConf);

        if (!TextUtils.isEmpty(sortConf)) {
            String[] splitName = sortConf.split(";");
            if (splitName.length != btnNames.size()) {
                btnList = getDefaultSortList();
            } else {
                btnList = new ArrayList<>();
                for (String name : splitName) {
                    if (!btnNames.containsKey(name)) {
                        btnList = getDefaultSortList();
                        break;
                    } else {
                        btnList.add(name);
                    }
                }
            }
        } else {
            btnList = getDefaultSortList();
        }

        if (SharedPreferencesUtil.getLong(SharedPreferencesUtil.mid, 0) == 0) {
            btnList.add(0, "login");
            btnList.remove("dynamic");
            btnList.remove("message");
            btnList.remove("myspace");
        }

        if (!SharedPreferencesUtil.getBoolean("menu_popular", true)) btnList.remove("popular");
        if (!SharedPreferencesUtil.getBoolean("menu_precious", false)) btnList.remove("precious");
        if (!SharedPreferencesUtil.getBoolean("menu_ranking", false)) btnList.remove("ranking");
        if (!SharedPreferencesUtil.getBoolean("menu_live", false)) btnList.remove("live");
        if (!SharedPreferencesUtil.getBoolean("menu_timeline", false)) btnList.remove("timeline");

        btnList.add("exit"); //如果你希望用户手动把退出按钮排到第一个（

        LinearLayout layout = findViewById(R.id.menu_layout);

        for (String btn : btnList) {
            MaterialButton materialButton = new MaterialButton(this);
            // 每个按钮独立的 LayoutParams：之前复用同一个对象，给第一行设的 topMargin 会串到所有行
            switch (btn) {
                case "exit":
                    materialButton.setText("退出");
                    break;
                case "login":
                    materialButton.setText("登录");
                    break;
                case "dynamic":
                    String btnText = ObjectsCompat.requireNonNull(btnNames.get(btn)).first;
                    if (btn.equals("dynamic")) {
                        dynamicButton = materialButton;
                        int updateNum = SharedPreferencesUtil.getInt(SharedPreferencesUtil.DYNAMIC_UPDATE_NUM, 0);
                        if (updateNum > 0) {
                            btnText = btnText + " (" + updateNum + ")";
                        }
                    }
                    materialButton.setText(btnText);
                    break;
                case "message":
                    String messageBtnText = ObjectsCompat.requireNonNull(btnNames.get(btn)).first;
                    messageButton = materialButton;
                    int messageUpdateNum = SharedPreferencesUtil.getInt(SharedPreferencesUtil.MESSAGE_UPDATE_NUM, 0);
                    if (messageUpdateNum > 0) {
                        messageBtnText = messageBtnText + " (" + messageUpdateNum + ")";
                    }
                    materialButton.setText(messageBtnText);
                    break;
                default:
                    materialButton.setText(ObjectsCompat.requireNonNull(btnNames.get(btn)).first);
                    break;
            }
            materialButton.setOnClickListener(view -> killAndJump(btn));
            // 长按"推荐"刷新视频
            if (btn.equals("recommend")) {
                materialButton.setOnLongClickListener(view -> {
                    if (btn.equals(from)) {
                        // 当前已在推荐页，发送刷新广播
                        RecommendActivity activity = (RecommendActivity) BiliTerminal.getInstanceActivityOnTop();
                        if (activity != null) {
                            activity.refreshRecommend();
                        }
                        finish();
                    } else {
                        killAndJump(btn);
                    }
                    return true;
                });
            }
            layout.addView(materialButton,
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 按钮是 setContentView 之后 new 出来再 addView 的，扼点遍历早就跑完了，补一次
        ThemeApplier.applyContent(layout);
        // 与「设置」页同一套卡片皮肤：浅灰底 + 粉色顶栏 + 白色圆角卡片（必须排在染色之后）
        applyMenuStyle();

        Log.e("debug", "MenuActivity onCreate in: " + (System.currentTimeMillis() - time));
    }

    /**
     * 与「设置」页同一套卡片皮肤：浅灰页面底、粉色顶栏、白色圆角卡片（深色文字 + 右侧箭头）。
     * 令牌 headerBg 为 0（原版暗黑/自定义主题）时整段跳过，保持历史观感。
     */
    private void applyMenuStyle() {
        ThemePalette p =
                ThemeManager.palette();
        if (p.originalColors || p.headerBg == 0) return;

        styled = true;
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0) {
            content.getChildAt(0).setBackgroundColor(p.windowBackground);
        }
        // BaseActivity 的边距设置会给 content 加 padding（如 paddingH_percent=5 时左右各 24px），
        // 只染 content 子视图会在圆屏两侧露出主题底色；窗口根背景也铺同色，整圆保持统一底色。
        getWindow().getDecorView().setBackgroundColor(p.windowBackground);

        View top = findViewById(R.id.top);
        if (top != null) top.setBackgroundColor(p.headerBg);

        LinearLayout layout = findViewById(R.id.menu_layout);
        if (layout == null) return;
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(8 * density);
        int radius = Math.round(6 * density);
        int rowH = Math.round(35 * density);
        int gap = Math.round(4 * density);
        // 设置页卡片右侧的轻量箭头：arrow_forward 染成深色 60% 透明
        Drawable arrow = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.arrow_forward);
        if (arrow != null) {
            arrow = androidx.core.graphics.drawable.DrawableCompat.wrap(arrow.mutate());
            androidx.core.graphics.drawable.DrawableCompat.setTint(arrow, 0x9918191C);
        }
        for (int i = 0; i < layout.getChildCount(); i++) {
            View child = layout.getChildAt(i);
            if (!(child instanceof MaterialButton)) continue;
            MaterialButton button = (MaterialButton) child;
            // 卡片：白底、6dp 圆角、1dp 轻阴影，压掉 MaterialButton 默认描边
            ThemeCompat.setBackgroundTintList(button,
                    ColorStateList.valueOf(p.surfaceCard));
            button.setStrokeWidth(0);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                button.setStateListAnimator(null);
                button.setElevation(Math.round(density));
            }
            button.setCornerRadius(radius);
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setRippleColor(ColorStateList.valueOf(p.ripple));
            button.setTextColor(p.textPrimary);
            button.setTextSize(14);
            button.setTypeface(null, Typeface.NORMAL);
            button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            button.setPadding(padH, 0, padH, 0);
            button.setIcon(null);
            button.setIconPadding(0);
            button.setCompoundDrawablePadding(Math.round(4 * density));
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, arrow, null);
            // 与设置页列表一致：单行卡片 35dp 高、卡片间 4dp 间距（列表上下另留 2dp）
            ViewGroup.LayoutParams lp = button.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams llp = (LinearLayout.LayoutParams) lp;
                llp.height = rowH;
                llp.topMargin = i == 0 ? 0 : gap;
                llp.bottomMargin = 0;
                button.setLayoutParams(llp);
            }
            button.setMinHeight(rowH);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Log.e("debug", "MenuActivity onStart in: " + (System.currentTimeMillis() - time));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.e("debug", "MenuActivity onResume in: " + (System.currentTimeMillis() - time));
        if (dynamicButton != null) {
            String btnText = ObjectsCompat.requireNonNull(btnNames.get("dynamic")).first;
            int updateNum = SharedPreferencesUtil.getInt(SharedPreferencesUtil.DYNAMIC_UPDATE_NUM, 0);
            if (updateNum > 0) {
                btnText = btnText + " (" + updateNum + ")";
            }
            dynamicButton.setText(btnText);
        }
        if (messageButton != null) {
            String messageBtnText = ObjectsCompat.requireNonNull(btnNames.get("message")).first;
            int messageUpdateNum = SharedPreferencesUtil.getInt(SharedPreferencesUtil.MESSAGE_UPDATE_NUM, 0);
            if (messageUpdateNum > 0) {
                messageBtnText = messageBtnText + " (" + messageUpdateNum + ")";
            }
            messageButton.setText(messageBtnText);
        }
    }

    private void killAndJump(String name) {
        if (btnNames.containsKey(name) && !ObjectsCompat.equals(name, from)) {
            InstanceActivity instance = BiliTerminal.getInstanceActivityOnTop();
            if (instance != null && instance.getLifecycle().getCurrentState() != Lifecycle.State.DESTROYED)
                instance.finish();

            Intent intent = new Intent();
            intent.setClass(MenuActivity.this, ObjectsCompat.requireNonNull(btnNames.get(name)).second);
            intent.putExtra("from", name);
            startActivity(intent);
            Glide.get(BiliTerminal.context).clearMemory();
        } else {
            switch (name) {
                case "exit": //退出按钮
                    InstanceActivity instance = BiliTerminal.getInstanceActivityOnTop();
                    if (instance != null && !instance.isDestroyed()) instance.finish();
                    Process.killProcess(Process.myPid());
                    break;
                case "login": //登录按钮
                    Intent intent = new Intent();
                    intent.setClass(MenuActivity.this, LoginActivity.class);
                    startActivity(intent);
                    break;
            }
        }
        finish();
    }

    private List<String> getDefaultSortList() {
        return new ArrayList<>() {{
            add("recommend");
            add("popular");
            add("precious");
            add("ranking");
            add("live");
            add("timeline");
            add("search");
            add("dynamic");
            add("myspace");
            add("message");
            add("local");
            add("settings");
        }};
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) finish();
        return super.onKeyDown(keyCode, event);
    }
}

