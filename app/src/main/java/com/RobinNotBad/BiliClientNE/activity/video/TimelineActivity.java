package com.RobinNotBad.BiliClientNE.activity.video;

import android.os.Bundle;
import android.view.View;

import com.RobinNotBad.BiliClientNE.activity.base.RefreshMainActivity;
import com.RobinNotBad.BiliClientNE.adapter.TimelineAdapter;
import com.RobinNotBad.BiliClientNE.api.TimelineApi;
import com.RobinNotBad.BiliClientNE.model.Timeline;
import com.RobinNotBad.BiliClientNE.util.CenterThreadPool;
import com.RobinNotBad.BiliClientNE.util.MsgUtil;

import java.util.ArrayList;
import java.util.List;

public class TimelineActivity extends RefreshMainActivity {

    private List<Timeline.DayInfo> dayInfoList;
    private TimelineAdapter adapter;
    private String types = "1";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setMenuClick();
        setPageName("时间线");

        dayInfoList = new ArrayList<>();

        setOnRefreshListener(() -> {
            dayInfoList.clear();
            loadTimeline();
        });

        loadTimeline();
    }

    private void loadTimeline() {
        swipeRefreshLayout.setRefreshing(true);
        CenterThreadPool.run(() -> {
            try {
                List<Timeline.DayInfo> result = TimelineApi.getTimeline(types, 7, 7);
                runOnUiThread(() -> {
                    dayInfoList.addAll(result);
                    if (adapter == null) {
                        adapter = new TimelineAdapter(this, dayInfoList);
                        recyclerView.setAdapter(adapter);
                    } else {
                        adapter.notifyDataSetChanged();
                    }
                    swipeRefreshLayout.setRefreshing(false);
                    if (dayInfoList.isEmpty()) {
                        recyclerView.setVisibility(View.GONE);
                    } else {
                        recyclerView.setVisibility(View.VISIBLE);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    swipeRefreshLayout.setRefreshing(false);
                    report(e);
                    MsgUtil.showMsgLong("加载失败");
                });
            }
        });
    }
}
