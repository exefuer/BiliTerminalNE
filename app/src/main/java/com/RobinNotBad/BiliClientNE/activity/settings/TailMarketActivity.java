package com.RobinNotBad.BiliClientNE.activity.settings;

import android.os.Bundle;

import com.RobinNotBad.BiliClientNE.activity.base.RefreshListActivity;
import com.RobinNotBad.BiliClientNE.adapter.TailMarketAdapter;
import com.RobinNotBad.BiliClientNE.api.ReplyApi;
import com.RobinNotBad.BiliClientNE.model.Reply;
import com.RobinNotBad.BiliClientNE.util.CenterThreadPool;
import com.RobinNotBad.BiliClientNE.util.MsgUtil;
import com.RobinNotBad.BiliClientNE.util.TailUtil;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * 小尾巴市场。
 * <p>
 * 市场本体就是 B站一条公用动态的评论区：大家把自己的小尾巴当评论发上去，
 * 这里按时间倒序拉下来，点一条就装到自己身上，思路和腕上哔哩一致。
 */
public class TailMarketActivity extends RefreshListActivity {

    private final ArrayList<Reply> tails = new ArrayList<>();
    private final HashSet<Long> loadedRpids = new HashSet<>();
    private TailMarketAdapter adapter;

    /** 当前读的是哪个市场帖（共两帖，第一个读完再读下一个） */
    private int marketIndex = 0;
    private int marketPage = 1;
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setPageName("小尾巴市场");
        setRound();
        if (emptyView != null) emptyView.setText("市场暂时没拉到小尾巴~");

        adapter = new TailMarketAdapter(this, tails, this::useTail);
        setAdapter(adapter);

        setOnRefreshListener(this::refreshMarket);
        setOnLoadMoreListener(page -> loadMore());
        refreshMarket();
    }

    private void refreshMarket() {
        marketIndex = 0;
        marketPage = 1;
        bottom = false;
        loadPage(true);
    }

    private void loadMore() {
        if (bottom || loading) {
            setRefreshing(false);
            return;
        }
        loadPage(false);
    }

    private void loadPage(boolean refresh) {
        if (loading) return;
        loading = true;

        final int index = marketIndex;
        final long oid = TailUtil.MARKET_OIDS[index];
        final int pageNumber = marketPage;

        setRefreshing(true);
        CenterThreadPool.run(() -> {
            try {
                ReplyApi.ReplyPage result = ReplyApi.getRepliesPage(oid, 0, pageNumber, ReplyApi.REPLY_TYPE_DYNAMIC, 1);
                runOnUiThread(() -> {
                    loading = false;
                    if (isDestroyed()) return;
                    if (refresh) {
                        tails.clear();
                        loadedRpids.clear();
                    }
                    int start = tails.size();
                    for (Reply reply : result.replies) {
                        if (reply.message == null || reply.message.length() == 0) continue;
                        if (loadedRpids.add(reply.rpid)) tails.add(reply);
                    }
                    if (tails.size() > start) adapter.notifyItemRangeInserted(start, tails.size() - start);
                    advance(index, result.hasMore);
                    setRefreshing(false);
                    if (tails.isEmpty()) showEmptyView();
                    else hideEmptyView();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    loading = false;
                    setRefreshing(false);
                    if (tails.isEmpty()) {
                        showEmptyView();
                        MsgUtil.showMsgLong("小尾巴市场暂时拉不动：" + (e.getMessage() == null ? "网络请求失败" : e.getMessage()));
                    }
                });
            }
        });
    }

    /** 一帖翻完自动接着翻下一帖，都翻完就到底了 */
    private void advance(int index, boolean hasMore) {
        if (hasMore) {
            marketPage++;
            return;
        }
        if (index + 1 < TailUtil.MARKET_OIDS.length) {
            marketIndex = index + 1;
            marketPage = 1;
        } else {
            bottom = true;
        }
    }

    private void useTail(Reply reply) {
        TailUtil.applyFromMarket(reply.message);
        MsgUtil.showMsg("已换上这条小尾巴");
        finish();
    }
}
