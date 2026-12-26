package com.RobinNotBad.BiliClientNE.util;

import android.os.Build;

/**
 * 评论小尾巴。
 * <p>
 * 模板里可用的占位符：{{device}} 机型、{{appname}} 客户端名、{{appauthor}} 作者、
 * {{videoid}} 客户端介绍视频（留空也允许）。
 * <p>
 * 参考腕上哔哩的小尾巴 + 小尾巴市场：市场就是一条公用动态的评论区，
 * 大家把自己的小尾巴当评论发上去，别人点一下就换到自己身上。
 */
public final class TailUtil {

    /** 发送评论时是否附加小尾巴 */
    public static final String PREF_ENABLE = "tail_enable";
    /** 自定义模板 */
    public static final String PREF_CUSTOM = "tail_custom";

    public static final String APP_NAME = "哔哩终端";
    public static final String APP_AUTHOR = "@RobinNotBad";

    /** 默认模板，排版沿用腕上哔哩那套 */
    public static final String DEFAULT_TAIL = "————该评论来自{{device}}端{{appname}}，{{appauthor}}";

    /** 小尾巴市场的帖子（B站动态评论区，与腕上哔哩共用同一份数据） */
    public static final long[] MARKET_OIDS = {506346600911397312L, 506347021818194631L};

    private TailUtil() {
    }

    /** 不依赖 Android 框架的判空，纯 JVM 单测也能跑 */
    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    public static boolean isEnabled() {
        return SharedPreferencesUtil.getBoolean(PREF_ENABLE, false);
    }

    public static void setEnabled(boolean enabled) {
        SharedPreferencesUtil.putBoolean(PREF_ENABLE, enabled);
    }

    /** 原始模板（可能带占位符），没设置过就是默认模板 */
    public static String getTemplate() {
        return SharedPreferencesUtil.getString(PREF_CUSTOM, DEFAULT_TAIL);
    }

    public static void setTemplate(String template) {
        SharedPreferencesUtil.putString(PREF_CUSTOM, template == null ? "" : template);
    }

    /** 真拿去发评论的文本：关着或模板为空时返回空串 */
    public static String getSendableTail() {
        if (!isEnabled()) return "";
        return render(getTemplate()).trim();
    }

    /** 只替换占位符，不看开关（市场预览、分享都用它） */
    public static String render(String template) {
        if (isBlank(template)) return "";
        return template
                .replace("{{device}}", deviceName())
                .replace("{{appname}}", APP_NAME)
                .replace("{{appauthor}}", APP_AUTHOR)
                .replace("{{videoid}}", "");
    }

    public static String deviceName() {
        String model = Build.MODEL;
        return isBlank(model) ? "Android" : model;
    }

    /** 市场里选了一条：原样存成模板，顺手把开关打开 */
    public static void applyFromMarket(CharSequence text) {
        if (text == null) return;
        String tail = text.toString().trim();
        if (tail.isEmpty()) return;
        setTemplate(tail);
        setEnabled(true);
    }

    /** B站单条评论上限，超了整条发不出去，所以宁可这次不带小尾巴 */
    public static final int MAX_REPLY_LENGTH = 1000;

    /**
     * 把尾巴拼到评论末尾，纯函数方便单测。
     * 尾巴为空就原样返回；拼完超字数也只返回原文，保证评论还能发出去。
     */
    public static String compose(String text, String tail) {
        String body = text == null ? "" : text;
        if (isBlank(tail)) return body;
        String merged = body.isEmpty() ? tail : body + "\n" + tail;
        return merged.length() > MAX_REPLY_LENGTH ? body : merged;
    }
}
