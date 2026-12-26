package com.RobinNotBad.BiliClientNE.activity.settings;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Pair;

import com.RobinNotBad.BiliClientNE.BiliTerminal;
import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.activity.base.RefreshListActivity;
import com.RobinNotBad.BiliClientNE.activity.video.shortvideo.ShortVideoActivity;
import com.RobinNotBad.BiliClientNE.adapter.SettingsAdapter;
import com.RobinNotBad.BiliClientNE.api.ReplyApi;
import com.RobinNotBad.BiliClientNE.model.Reply;
import com.RobinNotBad.BiliClientNE.model.SettingSection;
import com.RobinNotBad.BiliClientNE.util.CenterThreadPool;
import com.RobinNotBad.BiliClientNE.util.FileUtil;
import com.RobinNotBad.BiliClientNE.util.MsgUtil;
import com.RobinNotBad.BiliClientNE.util.SharedPreferencesUtil;
import com.RobinNotBad.BiliClientNE.util.TailUtil;

import java.util.ArrayList;
import java.util.List;

public class SettingLaboratoryActivity extends RefreshListActivity {

    @SuppressLint({"MissingInflatedId", "SetTextI18n"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageName("实验室");

        boolean debugBuild = BiliTerminal.isDebugBuild();

        final List<SettingSection> sectionList = new ArrayList<>() {
            {
                add(new SettingSection("title", "可用性", "", "", ""));
                add(new SettingSection("switch", "新版弹幕获取方式", "new_danmaku_api",
                        getString(R.string.desc_new_danmaku_api), "true"));
                add(new SettingSection("switch", "私信未读标记", SharedPreferencesUtil.PRIVATE_MSG_UNREAD_BADGE_ENABLE,
                        getString(R.string.desc_private_msg_unread_badge_enable), "false"));

                add(new SettingSection("title", "下载", "", "", ""));
                add(new SettingSection("switch", "使用旧版下载器", "dev_download_old",
                        getString(R.string.setting_lab_download_old), "false"));
                add(new SettingSection("input_string", "缓存路径", "save_path_video",
                        getString(R.string.setting_lab_path_video), FileUtil.getVideoDownloadPath().toString()));
                add(new SettingSection("input_string", "图片下载路径", "save_path_pictures",
                        getString(R.string.setting_lab_path_pictures), FileUtil.getPicturePath().toString()));

                add(new SettingSection("title", "UI", "", "", ""));
                add(new SettingSection("switch", "横屏模式", "ui_landscape", getString(R.string.setting_lab_ui_landscape),
                        "false"));
                add(new SettingSection("input_string", "开屏文字", "ui_splashtext",
                        getString(R.string.setting_lab_splashtext), "欢迎使用\n哔哩终端"));
                add(new SettingSection("switch", "文字跑马灯", "marquee_enable", getString(R.string.setting_lab_marquee),
                        "true"));

                add(new SettingSection("title", "小尾巴", "", "", ""));
                add(new SettingSection("switch", "评论小尾巴", TailUtil.PREF_ENABLE,
                        "发送评论时在末尾带上小尾巴", "false"));
                add(new SettingSection("input_string", "自定义小尾巴", TailUtil.PREF_CUSTOM,
                        "支持 {{device}} 机型、{{appname}} 客户端、{{appauthor}} 作者三个占位符",
                        TailUtil.DEFAULT_TAIL));
                add(new SettingSection("jump", "小尾巴市场", "tail_market",
                        "看看大家的小尾巴，点一条就换上", "",
                        (Runnable) () -> startActivity(new Intent(SettingLaboratoryActivity.this, TailMarketActivity.class))));
                add(new SettingSection("jump", "分享我的小尾巴", "tail_share",
                        "把当前小尾巴发到市场里给大伙用", "",
                        (Runnable) SettingLaboratoryActivity.this::shareTailToMarket));

                add(new SettingSection("title", "短视频", "", "", ""));
                add(new SettingSection("switch", "列表点击直接播放", ShortVideoActivity.PREF_DIRECT,
                        "开启后，在列表中点击视频直接进入短视频上下滑播放；关闭则保持原样进入视频详情页", "false"));
                add(new SettingSection("jump", "打开短视频", "short_video_open",
                        "直接进入短视频播放页（用哔哩粉推荐流里的视频）", "",
                        (Runnable) () -> startActivity(new Intent(SettingLaboratoryActivity.this, ShortVideoActivity.class))));

                add(new SettingSection("title", "播放器", "", "", ""));
                add(new SettingSection("switch", "播放器旋屏兼容方案", "dev_player_rotate_software",
                        "在极少数手表上（如小米手表），系统旋屏存在显示不全的问题。打开此开关，播放器将会使用软件旋屏方法。", "false"));
                add(new SettingSection("switch", "显示视频分段", "player_show_viewpoints",
                        "显示视频的章节看点信息，可快速跳转到指定章节", "false"));
                add(new SettingSection("switch", "系统媒体控件", SharedPreferencesUtil.PLAYER_MEDIA_SESSION_ENABLE,
                        getString(R.string.setting_lab_media_session), "false"));
                add(new SettingSection("switch", "互动视频调试", "player_interaction_debug",
                        "在互动视频播放时，在左侧倍速按钮上方显示调试按钮，可以查看和修改互动视频的变量", "false"));

                add(new SettingSection("title", "网络请求", "", "", ""));
                add(new SettingSection("input_float", "接口重试间隔（秒）", SharedPreferencesUtil.API_RETRY_INTERVAL_SECONDS,
                        getString(R.string.setting_lab_api_retry_interval), "0.1"));
                add(new SettingSection("input_int", "接口重试次数", SharedPreferencesUtil.API_RETRY_MAX_TIMES,
                        getString(R.string.setting_lab_api_retry_max_times), "5"));

                add(new SettingSection("title", "调试", "", "", ""));
                add(new SettingSection("switch", "允许Logu.v", "dev_logv", getString(R.string.setting_lab_logv),
                        String.valueOf(debugBuild)));
                add(new SettingSection("switch", "允许Logu.d", "dev_logd", "", String.valueOf(debugBuild)));
                add(new SettingSection("switch", "允许Logu.i", "dev_logi", "", String.valueOf(debugBuild)));
                add(new SettingSection("switch", "详细显示数据解析报错", "dev_jsonerr_detailed",
                        getString(R.string.setting_lab_jsonerr_detailed), String.valueOf(debugBuild)));
                add(new SettingSection("switch", "详细显示列表报错", "dev_recyclererr_detailed",
                        getString(R.string.setting_lab_recyclererr_detailed), String.valueOf(debugBuild)));
            }
        };

        recyclerView.setHasFixedSize(true);

        SettingsAdapter adapter = new SettingsAdapter(this, sectionList);
        setAdapter(adapter);

        setRefreshing(false);
    }

    /** 把当前小尾巴作为一条评论发到市场帖，别人在市场里就能看到 */
    private void shareTailToMarket() {
        if (SharedPreferencesUtil.getLong(SharedPreferencesUtil.mid, 0) == 0) {
            MsgUtil.showMsg("还没有登录喵~");
            return;
        }
        String tail = TailUtil.render(TailUtil.getTemplate()).trim();
        if (TextUtils.isEmpty(tail)) {
            MsgUtil.showMsg("先去写一条小尾巴吧");
            return;
        }
        MsgUtil.showMsg("正在分享…");
        CenterThreadPool.run(() -> {
            try {
                Pair<Integer, Reply> result = ReplyApi.sendDynamicReply(TailUtil.MARKET_OIDS[0], 0, 0, tail);
                runOnUiThread(() -> MsgUtil.showMsg(result.first == 0 ? "已分享到小尾巴市场~" : "分享失败：" + result.first));
            } catch (Exception e) {
                runOnUiThread(() -> MsgUtil.err(e));
            }
        });
    }

}