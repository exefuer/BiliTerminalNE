package com.RobinNotBad.BiliClientNE.activity.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.activity.base.BaseActivity;
import com.RobinNotBad.BiliClientNE.theme.ThemeManager;

/** 主题配色选择：黑暗主题整站深色，蓝/绿/红仅替换顶栏颜色，其余同哔哩粉浅色 */
public class ThemeColorActivity extends BaseActivity {

    private static final String[] KEYS = {
            ThemeManager.COLOR_PINK, ThemeManager.COLOR_BLUE, ThemeManager.COLOR_GREEN,
            ThemeManager.COLOR_RED, ThemeManager.COLOR_DARK};
    private static final String[] NAMES = {
            "默认（哔哩粉）", "蓝色主题", "绿色主题", "红色主题", "黑暗主题"};
    private static final String[] DESCS = {
            "内置浅色主题，粉色顶栏与粉色按钮",
            "仅修改顶栏颜色为蓝色，其余同哔哩粉",
            "仅修改顶栏颜色为绿色，其余同哔哩粉",
            "仅修改顶栏颜色为红色，其余同哔哩粉",
            "整站切换为原版暗黑主题"};

    private final RadioButton[] radios = new RadioButton[KEYS.length];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        asyncInflate(R.layout.activity_theme_color, (layoutView, resId) -> {
            LinearLayout list = findViewById(R.id.themeColorList);
            LayoutInflater inflater = LayoutInflater.from(this);
            // 用普通 LinearLayout 承载行（不用 RecyclerView）：外层 RotaryScrollView 才能正常接管滚动，
            // 否则内嵌 RecyclerView 被裁剪成视口高度又拿不到滑动手势，最后一项永远滚不出来。
            for (int i = 0; i < KEYS.length; i++) {
                View row = inflater.inflate(R.layout.cell_theme_item, list, false);
                ((TextView) row.findViewById(R.id.themeName)).setText(NAMES[i]);
                ((TextView) row.findViewById(R.id.themeDesc)).setText(DESCS[i]);
                row.findViewById(R.id.themePreview).setVisibility(View.GONE);
                RadioButton radio = row.findViewById(R.id.themeSelected);
                radio.setClickable(false);
                radio.setFocusable(false);
                radios[i] = radio;
                final int index = i;
                row.setOnClickListener(v -> selectColor(index));
                list.addView(row);
            }
            updateSelection(ThemeManager.getInstance().getColorScheme());
        });
    }

    private void selectColor(int index) {
        ThemeManager.getInstance().setColorScheme(KEYS[index]);
        updateSelection(KEYS[index]);
    }

    private void updateSelection(String scheme) {
        for (int i = 0; i < KEYS.length; i++) {
            if (radios[i] != null) radios[i].setChecked(KEYS[i].equals(scheme));
        }
    }
}
