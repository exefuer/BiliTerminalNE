package com.RobinNotBad.BiliClientNE.model;

import com.RobinNotBad.BiliClientNE.util.StringUtil;

/**
 * 竖屏短视频的一条内容。
 * 来源只有两种：列表点进来的视频详情（{@link VideoInfo}）和相关推荐（{@link VideoCard}）。
 * 相关推荐的卡片常常没有 aid/cid，真正取流前再由播放页补全。
 */
public class ShortVideoItem {
    public long aid;
    public String bvid = "";
    public long cid;
    public String title = "";
    public String cover = "";
    public String author = "";
    public String viewCount = "";

    public long likeCount;
    public int likeState = 0;
    public long favCount;
    public int favState = 0;
    public long replyCount;

    /** 本次会话里取到的播放地址，取过一次就不再重复请求 */
    public String videoUrl = "";
    /** 用户点了"不感兴趣"，本地移出列表后不再参与 */
    public boolean hidden = false;

    public static ShortVideoItem from(VideoInfo info) {
        ShortVideoItem item = new ShortVideoItem();
        if (info == null) return item;
        item.aid = info.aid;
        item.bvid = info.bvid == null ? "" : info.bvid;
        if (info.cids != null && !info.cids.isEmpty() && info.cids.get(0) != null) {
            item.cid = info.cids.get(0);
        }
        item.title = info.title == null ? "" : info.title;
        item.cover = info.cover == null ? "" : info.cover;
        if (info.staff != null && !info.staff.isEmpty() && info.staff.get(0) != null) {
            item.author = info.staff.get(0).name == null ? "" : info.staff.get(0).name;
        }
        if (info.stats != null) {
            item.viewCount = StringUtil.toWan(info.stats.view) + "播放";
            item.likeCount = info.stats.like;
            item.likeState = info.stats.liked ? 1 : 0;
            item.favCount = info.stats.favorite;
            item.favState = info.stats.favoured ? 1 : 0;
            item.replyCount = info.stats.reply;
        }
        return item;
    }

    public static ShortVideoItem from(VideoCard card) {
        ShortVideoItem item = new ShortVideoItem();
        if (card == null) return item;
        item.aid = card.aid;
        item.bvid = card.bvid == null ? "" : card.bvid;
        item.cid = card.cid;
        item.title = card.title == null ? "" : card.title;
        item.cover = card.cover == null ? "" : card.cover;
        item.author = card.upName == null ? "" : card.upName;
        item.viewCount = card.view == null ? "" : card.view;
        return item;
    }

    /** 8.7万 / 1234 这类紧凑计数（点赞、收藏、评论数字用） */
    public static String formatCount(long count) {
        if (count <= 0) return "";
        if (count >= 100000000L) {
            return (count / 100000000L) + "." + ((count % 100000000L) / 10000000L) + "亿";
        }
        if (count >= 10000L) {
            return (count / 10000L) + "." + ((count % 10000L) / 1000L) + "万";
        }
        return String.valueOf(count);
    }
}
