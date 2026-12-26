package com.RobinNotBad.BiliClientNE.api;

import com.RobinNotBad.BiliClientNE.model.ApiResponse;
import com.RobinNotBad.BiliClientNE.util.GsonUtil;
import com.RobinNotBad.BiliClientNE.util.NetWorkUtil;
import com.RobinNotBad.BiliClientNE.model.CoinLog;
import com.google.gson.annotations.SerializedName;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CoinLogApi {
    public static class CoinLogData {
        @SerializedName("list") public List<CoinLogItem> list;
    }
    public static class CoinLogItem {
        @SerializedName("time") public String time;
        @SerializedName("delta") public int delta;
        @SerializedName("reason") public String reason;
    }

    public static List<CoinLog> getCoinLog() throws IOException, JSONException {
        String json = NetWorkUtil.getJson("https://api.bilibili.com/x/member/web/coin/log").toString();
        ApiResponse<CoinLogData> resp = GsonUtil.fromJson(json, new com.google.gson.reflect.TypeToken<ApiResponse<CoinLogData>>(){}.getType());
        List<CoinLog> logs = new ArrayList<>();
        if (resp == null || !resp.isSuccess() || resp.data == null || resp.data.list == null) return logs;
        for (CoinLogItem item : resp.data.list) {
            if (item != null) logs.add(new CoinLog(item.time, item.delta, item.reason));
        }
        return logs;
    }
}
