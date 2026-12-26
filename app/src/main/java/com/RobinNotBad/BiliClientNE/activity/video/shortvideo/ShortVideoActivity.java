package com.RobinNotBad.BiliClientNE.activity.video.shortvideo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.SurfaceTexture;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.activity.video.info.AddFavoriteActivity;
import com.RobinNotBad.BiliClientNE.adapter.video.ShortVideoPagerAdapter;
import com.RobinNotBad.BiliClientNE.api.LikeCoinFavApi;
import com.RobinNotBad.BiliClientNE.api.PlayerApi;
import com.RobinNotBad.BiliClientNE.api.RecommendApi;
import com.RobinNotBad.BiliClientNE.api.VideoInfoApi;
import com.RobinNotBad.BiliClientNE.model.PlayerData;
import com.RobinNotBad.BiliClientNE.model.ShortVideoItem;
import com.RobinNotBad.BiliClientNE.model.VideoCard;
import com.RobinNotBad.BiliClientNE.model.VideoInfo;
import com.RobinNotBad.BiliClientNE.util.CenterThreadPool;
import com.RobinNotBad.BiliClientNE.util.CookieGenerator;
import com.RobinNotBad.BiliClientNE.util.Logu;
import com.RobinNotBad.BiliClientNE.util.MsgUtil;
import com.RobinNotBad.BiliClientNE.util.NetWorkUtil;
import com.RobinNotBad.BiliClientNE.util.SharedPreferencesUtil;
import com.RobinNotBad.BiliClientNE.util.StringUtil;
import com.RobinNotBad.BiliClientNE.util.TerminalContext;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tv.danmaku.ijk.media.player.IMediaPlayer;
import tv.danmaku.ijk.media.player.IjkMediaPlayer;

/**
 * 全屏竖屏短视频页：垂直 RecyclerView + PagerSnapHelper 一屏一条，上下滑切换。
 *
 * <p>参考 Re：哔哩终端 的短视频实现，按本项目现有 API 重写：
 * 整个信息流共用一个 IjkMediaPlayer，画面是一层盖在 RecyclerView 下面的 TextureView，
 * 每页默认被自己的封面盖住，当前页首帧时序到了才隐藏封面露出画面。
 * 这样翻页只换数据源，不重建解码器，弱机/手表也能扛住。
 *
 * <p>入口：{@link TerminalContext#enterVideoFromList} 在实验室开关
 * {@link #PREF_DIRECT} 开启时打开本页（从列表点视频直接短视频播放）；关闭时仍走原详情页。
 */
public class ShortVideoActivity extends Activity implements ShortVideoPagerAdapter.Callback {

    /** 实验室开关：列表点击视频直接短视频播放（默认关，保持原行为） */
    public static final String PREF_DIRECT = "short_video_direct";

    private static final String TAG = "short-video";
    private static final long PREPARE_TIMEOUT_MS = 15000;
    private static final long FIRST_FRAME_TIMEOUT_MS = 10000;
    private static final int LOAD_MORE_THRESHOLD = 3;

    private final List<ShortVideoItem> items = new ArrayList<>();
    private RecyclerView recyclerView;
    private ShortVideoPagerAdapter adapter;
    private PagerSnapHelper snapHelper;
    private TextureView textureView;
    private Surface videoSurface;
    private SurfaceTexture attachedTexture;
    private boolean surfaceReady;
    private TextView textPlayHint;

    private IjkMediaPlayer player;
    private int currentIndex = -1;
    private boolean prepared = false;
    private boolean userPaused = false;
    private boolean destroyed = false;
    private boolean firstFrameShown = false;
    /** 换条 / 换实例后上一代迟到的回调一律丢弃 */
    private int playToken = 0;
    private int surfaceRetry = 0;
    private boolean softDecodeTried = false;
    private boolean forceSoftDecode = false;
    private boolean loadingRelated = false;
    private boolean relatedExhausted = false;
    private int hintToken = 0;

    private long startAid = 0;
    private String startBvid = "";

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 500);
        }
    };

    private final Runnable hideHintRunnable = () -> {
        if (textPlayHint != null) textPlayHint.setVisibility(View.GONE);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_short_video);

        recyclerView = findViewById(R.id.recyclerView);
        textureView = findViewById(R.id.videoTexture);
        textPlayHint = findViewById(R.id.textPlayHint);
        ImageView btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());
        textPlayHint.setOnClickListener(v -> {
            if (items.isEmpty()) {
                if (startAid > 0 || !TextUtils.isEmpty(startBvid)) loadFirst(startAid, startBvid);
                else loadFeed();
            } else {
                retryCurrent();
            }
        });

        LinearLayoutManager manager = new LinearLayoutManager(this, RecyclerView.VERTICAL, false);
        recyclerView.setLayoutManager(manager);
        snapHelper = new PagerSnapHelper();
        snapHelper.attachToRecyclerView(recyclerView);
        adapter = new ShortVideoPagerAdapter(items, this);
        recyclerView.setAdapter(adapter);
        recyclerView.setItemAnimator(null);
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return;
                View snap = snapHelper.findSnapView(rv.getLayoutManager());
                if (snap == null) return;
                int position = rv.getChildAdapterPosition(snap);
                if (position != RecyclerView.NO_POSITION) onSnapTo(position);
            }
        });

        setupSurface();

        startAid = getIntent().getLongExtra("aid", 0);
        startBvid = getIntent().getStringExtra("bvid");
        if (startBvid == null) startBvid = "";
        if (startAid <= 0 && TextUtils.isEmpty(startBvid)) {
            loadFeed();
            return;
        }
        loadFirst(startAid, startBvid);
    }

    /** 没有带 aid/bvid 进来：直接拉推荐流当信息流播 */
    private void loadFeed() {
        showPlayHint("正在加载…");
        CenterThreadPool.run(() -> {
            final List<VideoCard> cards = new ArrayList<>();
            try {
                RecommendApi.getRecommend(cards);
            } catch (Exception e) {
                Logu.e(TAG, "推荐流加载失败：" + e);
            }
            final List<ShortVideoItem> batch = new ArrayList<>();
            for (VideoCard c : cards) {
                if (c != null && (!TextUtils.isEmpty(c.bvid) || c.aid > 0)) batch.add(ShortVideoItem.from(c));
            }
            runOnUiThread(() -> {
                if (destroyed) return;
                if (batch.isEmpty()) {
                    showPlayHint("加载失败，点击重试");
                    return;
                }
                items.clear();
                items.addAll(batch);
                adapter.notifyDataSetChanged();
                currentIndex = -1;
                recyclerView.scrollToPosition(0);
                onSnapTo(0);
            });
        });
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- 数据加载

    private void loadFirst(long aid, String bvid) {
        showPlayHint("正在加载…");
        CenterThreadPool.run(() -> {
            try {
                VideoInfo info = aid > 0 ? VideoInfoApi.getVideoInfo(aid) : VideoInfoApi.getVideoInfo(bvid);
                if (info == null) throw new JSONException("获取视频信息失败");
                final ShortVideoItem item = ShortVideoItem.from(info);
                runOnUiThread(() -> {
                    if (destroyed) return;
                    items.clear();
                    items.add(item);
                    adapter.notifyDataSetChanged();
                    currentIndex = -1;
                    recyclerView.scrollToPosition(0);
                    onSnapTo(0);
                    loadRelated(item.aid);
                });
            } catch (Exception e) {
                Logu.e(TAG, "获取视频信息失败：" + e);
                runOnUiThread(() -> {
                    if (!destroyed) showPlayHint("加载失败，点击重试");
                });
            }
        });
    }

    /** 拉一批相关推荐接到列表末尾；anchorAid 为当前正在看的视频 */
    private void loadRelated(long anchorAid) {
        if (anchorAid <= 0 || loadingRelated || relatedExhausted || destroyed) return;
        loadingRelated = true;
        CenterThreadPool.run(() -> {
            ArrayList<VideoCard> cards;
            try {
                cards = RecommendApi.getRelated(anchorAid);
            } catch (Exception e) {
                Logu.e(TAG, "相关推荐失败：" + e);
                cards = null;
            }
            final List<ShortVideoItem> batch = new ArrayList<>();
            if (cards != null) {
                for (VideoCard c : cards) {
                    if (c == null) continue;
                    boolean dup = false;
                    for (ShortVideoItem it : items) {
                        if (!TextUtils.isEmpty(c.bvid) && c.bvid.equals(it.bvid)) {
                            dup = true;
                            break;
                        }
                    }
                    if (!dup) batch.add(ShortVideoItem.from(c));
                }
            }
            final boolean success = cards != null;
            runOnUiThread(() -> {
                if (destroyed) {
                    loadingRelated = false;
                    return;
                }
                loadingRelated = false;
                if (batch.isEmpty()) {
                    relatedExhausted = true;
                    MsgUtil.showMsg(success ? "没有更多视频了" : "获取相关推荐失败");
                    if (firstFrameShown) hidePlayHint();
                    return;
                }
                int start = items.size();
                items.addAll(batch);
                adapter.notifyItemRangeInserted(start, batch.size());
            });
        });
    }

    private void maybeLoadMore() {
        if (loadingRelated || relatedExhausted) return;
        if (items.size() - currentIndex <= LOAD_MORE_THRESHOLD) {
            ShortVideoItem anchor = currentItem();
            if (anchor != null) loadRelated(anchor.aid);
        }
    }

    // ---------------------------------------------------------------- 切条与起播

    private void onSnapTo(int position) {
        if (position < 0 || position >= items.size()) return;
        if (position == currentIndex) return;

        ShortVideoPagerAdapter.Holder previous = holderAt(currentIndex);
        if (previous != null) {
            previous.showCover(true);
            previous.setPlaying(false);
            previous.setBuffering(false);
        }
        currentIndex = position;
        userPaused = false;
        softDecodeTried = false;
        forceSoftDecode = false;
        // 换条后首帧还没出：不能沿用上一条的"已出画"状态，否则进度刷新会提前把新页封面撤掉
        firstFrameShown = false;
        prepared = false;
        playAt(position);
        maybeLoadMore();
    }

    private void retryCurrent() {
        if (currentIndex >= 0 && currentIndex < items.size()) {
            ShortVideoItem item = items.get(currentIndex);
            item.videoUrl = "";
            playAt(currentIndex);
        }
    }

    private void playAt(final int position) {
        final ShortVideoItem item = currentItemAt(position);
        if (item == null) return;
        if (!TextUtils.isEmpty(item.videoUrl)) {
            startPlayback(item, position);
            return;
        }
        final int session = ++playToken;
        showPlayHint("正在加载…");
        ShortVideoPagerAdapter.Holder holder = holderAt(position);
        if (holder != null) holder.setBuffering(true);
        CenterThreadPool.run(() -> {
            try {
                resolveCidIfNeeded(item);
                if (item.cid <= 0) throw new JSONException("这条视频没有 cid");
                PlayerData pd = new PlayerData();
                pd.aid = item.aid;
                pd.cid = item.cid;
                pd.qn = SharedPreferencesUtil.getInt("play_qn", 16);
                PlayerApi.getVideo(pd, false);
                final String url = pd.videoUrl;
                if (TextUtils.isEmpty(url)) throw new JSONException("playurl 返回了空地址");
                item.videoUrl = url;
                runOnUiThread(() -> {
                    if (destroyed || session != playToken) return;
                    if (currentIndex != position || currentItemAt(position) != item) return;
                    adapter.notifyItemChanged(position);
                    startPlayback(item, position);
                });
            } catch (Exception e) {
                Logu.e(TAG, "取流失败 aid=" + item.aid + "：" + e);
                final String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                runOnUiThread(() -> {
                    if (destroyed || session != playToken) return;
                    ShortVideoPagerAdapter.Holder h = holderAt(position);
                    if (h != null) h.setBuffering(false);
                    showPlayHint("取流失败：" + msg + "，点击重试");
                });
            }
        });
    }

    /** 相关推荐的卡片可能只有 bvid：取流前补全 aid / cid / 标题 / UP主 */
    private void resolveCidIfNeeded(ShortVideoItem item) throws IOException, JSONException {
        if (item.aid > 0 && item.cid > 0) return;
        VideoInfo info = item.aid > 0 ? VideoInfoApi.getVideoInfo(item.aid) : VideoInfoApi.getVideoInfo(item.bvid);
        if (info == null) return;
        if (item.aid <= 0) item.aid = info.aid;
        if (TextUtils.isEmpty(item.bvid)) item.bvid = info.bvid == null ? "" : info.bvid;
        if (item.cid <= 0 && info.cids != null && !info.cids.isEmpty() && info.cids.get(0) != null) {
            item.cid = info.cids.get(0);
        }
        if (TextUtils.isEmpty(item.title)) item.title = info.title == null ? "" : info.title;
        if (TextUtils.isEmpty(item.cover)) item.cover = info.cover == null ? "" : info.cover;
        if (TextUtils.isEmpty(item.author) && info.staff != null && !info.staff.isEmpty() && info.staff.get(0) != null) {
            item.author = info.staff.get(0).name == null ? "" : info.staff.get(0).name;
        }
        if (info.stats != null && item.likeCount == 0 && item.replyCount == 0) {
            item.likeCount = info.stats.like;
            item.replyCount = info.stats.reply;
            item.favCount = info.stats.favorite;
            item.likeState = info.stats.liked ? 1 : 0;
            item.favState = info.stats.favoured ? 1 : 0;
            item.viewCount = StringUtil.toWan(info.stats.view) + "播放";
        }
    }

    private void ensurePlayer() {
        if (player != null) return;
        try {
            IjkMediaPlayer.loadLibrariesOnce(null);
            IjkMediaPlayer mp = new IjkMediaPlayer();
            applyPlayerOptions(mp);
            player = mp;
        } catch (Throwable t) {
            Logu.e(TAG, "内置播放器初始化失败：" + t);
            showPlayHint("此设备无法使用内置播放器");
        }
    }

    /** 每次起播前都下发一遍 ijk 选项（新实例 / 软解降级都要走这里） */
    private void applyPlayerOptions(IjkMediaPlayer mp) {
        if (mp == null) return;
        final int useMediaCodec = forceSoftDecode ? 0
                : (SharedPreferencesUtil.getBoolean("player_codec", true) ? 1 : 0);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec", useMediaCodec);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec-auto-rotate", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec-handle-resolution-change", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "opensles",
                SharedPreferencesUtil.getBoolean("player_audio", false) ? 1 : 0);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "framedrop", 4);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "start-on-prepared", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "soundtouch", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "packet-buffering", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "max-buffer-size", 8 * 1024 * 1024);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_CODEC, "skip_loop_filter", 48);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "analyzeduration", 100);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "dns_cache_clear", 1);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "fflags", "flush_packets");
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "reconnect", 1);
        // 连接/读取超时（微秒）：不设的话 CDN 卡住时 prepare 既不回调也不报错
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "timeout", PREPARE_TIMEOUT_MS * 1000);
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "rw_timeout", PREPARE_TIMEOUT_MS * 1000);
        // ijkplayer 自带 UA 必须换掉才能用
        mp.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "user_agent", NetWorkUtil.USER_AGENT_WEB);
    }

    private void dropPlayer() {
        final IjkMediaPlayer old = player;
        player = null;
        if (old == null) return;
        try {
            old.setSurface(null);
        } catch (Throwable ignored) {
        }
        CenterThreadPool.run(() -> {
            try {
                old.release();
            } catch (Throwable ignored) {
            }
        });
    }

    private void startPlayback(final ShortVideoItem item, final int position) {
        ensurePlayer();
        if (player == null) return;
        if (!surfaceReady) {
            ShortVideoPagerAdapter.Holder holder = holderAt(position);
            if (holder != null) holder.setBuffering(true);
            if (surfaceRetry++ > 25) {
                surfaceRetry = 0;
                showPlayHint("播放器初始化超时，点击重试");
                return;
            }
            final int t = playToken;
            textureView.postDelayed(() -> {
                if (!destroyed && t == playToken && currentIndex == position) startPlayback(item, position);
            }, 200);
            return;
        }
        surfaceRetry = 0;

        final int token = ++playToken;
        prepared = false;
        firstFrameShown = false;
        userPaused = false;
        cancelWatchdog();
        try {
            // 旧实例交给后台 release，新实例直接起（避免被卡在 connect 的旧 native 读线程拖住主线程）
            dropPlayer();
            ensurePlayer();
            if (player == null) return;
            if (videoSurface == null && attachedTexture != null) videoSurface = new Surface(attachedTexture);
            if (videoSurface == null) return;
            player.setSurface(videoSurface);
            bindPlayerListeners(player, token);
            Map<String, String> headers = new HashMap<>();
            headers.put("Referer", "https://www.bilibili.com/");
            headers.put("Cookie", CookieGenerator.getCookieString(true));
            player.setDataSource(item.videoUrl, headers);
            player.setScreenOnWhilePlaying(true);
            player.prepareAsync();
        } catch (Throwable e) {
            onAttemptFailed(token, "起播失败：" + e.getClass().getSimpleName());
            return;
        }
        showPlayHint("准备中…");
        ShortVideoPagerAdapter.Holder holder = holderAt(position);
        if (holder != null) {
            holder.setBuffering(true);
            holder.setPlaying(true);
        }
        armWatchdog(token, PREPARE_TIMEOUT_MS);
    }

    /**
     * 每次 prepare 前重新绑定监听器：闭包锁住实例和代次，
     * 换条/换线路/换实例之后旧实例迟到的回调一律丢弃。
     */
    private void bindPlayerListeners(final IjkMediaPlayer mp, final int token) {
        mp.setOnPreparedListener(x -> {
            if (x != mp || token != playToken || destroyed) return;
            onPrepared(x, token);
        });
        mp.setOnCompletionListener(x -> {
            if (x != mp || token != playToken || destroyed) return;
            onVideoCompleted();
        });
        mp.setOnErrorListener((x, what, extra) -> {
            if (x == mp && token == playToken && !destroyed) {
                onAttemptFailed(token, "播放器报错(" + what + "/" + extra + ")");
            }
            return true;
        });
        mp.setOnInfoListener((x, what, extra) -> {
            if (x != mp || token != playToken) return false;
            if (what == IjkMediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                applyVideoAspect(mp);
                revealCurrentPage();
            } else if (what == IjkMediaPlayer.MEDIA_INFO_BUFFERING_START) {
                ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
                if (h != null) h.setBuffering(true);
            } else if (what == IjkMediaPlayer.MEDIA_INFO_BUFFERING_END) {
                ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
                if (h != null) h.setBuffering(false);
            }
            return false;
        });
    }

    private void onPrepared(IMediaPlayer x, final int token) {
        prepared = true;
        applyVideoAspect(x);
        if (!userPaused) {
            try {
                x.start();
            } catch (Throwable ignored) {
            }
        }
        ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
        if (h != null) {
            h.setBuffering(false);
            h.setPlaying(!userPaused);
        }
        handler.removeCallbacks(progressRunnable);
        handler.post(progressRunnable);
        armWatchdog(token, FIRST_FRAME_TIMEOUT_MS);
        // 首帧只由 MEDIA_INFO_VIDEO_RENDERING_START 撤封面：prepared 之后画面还没解码出来，
        // 定时兜底撤封面会把上一条的旧画面或旧封面露出来
    }

    private void revealCurrentPage() {
        if (firstFrameShown) return;
        firstFrameShown = true;
        cancelWatchdog();
        hidePlayHint();
        ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
        if (h != null) {
            h.showCover(false);
            h.setBuffering(false);
        }
    }

    /** 起播失败：硬解换软解再试一次，仍失败就停在当前条等用户点提示重试 */
    private void onAttemptFailed(final int token, String reason) {
        if (destroyed || token != playToken) return;
        cancelWatchdog();
        prepared = false;
        ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
        if (h != null) h.setBuffering(false);
        Logu.e(TAG, "播放失败：" + reason);
        dropPlayer();

        final ShortVideoItem item = currentItem();
        if (item == null) return;
        final int pos = currentIndex;
        if (!softDecodeTried && !forceSoftDecode && SharedPreferencesUtil.getBoolean("player_codec", true)) {
            softDecodeTried = true;
            forceSoftDecode = true;
            final int retryToken = ++playToken;
            showPlayHint("硬解失败，改用软解重试…");
            handler.postDelayed(() -> {
                if (destroyed || retryToken != playToken) return;
                startPlayback(item, pos);
            }, 400);
            return;
        }
        playToken++;
        showPlayHint(reason + "，点击重试");
    }

    private void onVideoCompleted() {
        if (destroyed) return;
        int next = currentIndex + 1;
        if (next < items.size()) {
            recyclerView.smoothScrollToPosition(next);
            return;
        }
        ShortVideoItem item = currentItem();
        if (item != null) loadRelated(item.aid);
    }

    // ---------------------------------------------------------------- 画面

    private void setupSurface() {
        textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture st) {
                surfaceReady = false;
                if (player != null) {
                    try {
                        player.setSurface(null);
                    } catch (Throwable ignored) {
                    }
                }
                if (videoSurface != null) {
                    videoSurface.release();
                    videoSurface = null;
                }
                attachedTexture = null;
                return true;
            }

            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture st, int w, int h) {
                attachSurface(st);
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture st, int w, int h) {
                attachSurface(st);
            }

            @Override
            public void onSurfaceTextureUpdated(@NonNull SurfaceTexture st) {
            }
        });
        if (textureView.isAvailable() && textureView.getSurfaceTexture() != null) {
            attachSurface(textureView.getSurfaceTexture());
        }
    }

    private void attachSurface(SurfaceTexture st) {
        if (st == null) return;
        surfaceReady = true;
        if (videoSurface != null && attachedTexture == st) {
            applyVideoAspect(player);
            return;
        }
        if (videoSurface != null) videoSurface.release();
        attachedTexture = st;
        videoSurface = new Surface(st);
        if (player != null) {
            try {
                player.setSurface(videoSurface);
            } catch (Throwable ignored) {
            }
        }
        if (prepared && currentIndex >= 0 && !userPaused && player != null) {
            try {
                if (!player.isPlaying()) player.start();
            } catch (Throwable ignored) {
            }
        }
        applyVideoAspect(player);
    }

    /** 按视频自身宽高比把 TextureView 放进容器（contain，留黑边），避免横屏稿件在方屏/竖屏里被拉伸 */
    private void applyVideoAspect(IMediaPlayer mp) {
        if (mp == null || textureView == null) return;
        int vw, vh;
        try {
            vw = mp.getVideoWidth();
            vh = mp.getVideoHeight();
        } catch (Throwable t) {
            return;
        }
        if (vw <= 0 || vh <= 0) return;
        View parent = (View) textureView.getParent();
        if (parent == null) return;
        int bw = parent.getWidth(), bh = parent.getHeight();
        if (bw <= 0 || bh <= 0) return;
        float videoRatio = vw / (float) vh;
        float boxRatio = bw / (float) bh;
        int tw, th;
        if (videoRatio > boxRatio) {
            tw = bw;
            th = Math.round(bw / videoRatio);
        } else {
            th = bh;
            tw = Math.round(bh * videoRatio);
        }
        if (tw <= 0 || th <= 0) return;
        ViewGroup.LayoutParams params = textureView.getLayoutParams();
        if (!(params instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) params;
        if (lp.width == tw && lp.height == th) return;
        lp.width = tw;
        lp.height = th;
        lp.gravity = Gravity.CENTER;
        textureView.setLayoutParams(lp);
    }

    // ---------------------------------------------------------------- 进度 / 看门狗 / 提示

    private void updateProgress() {
        if (destroyed || currentIndex < 0) return;
        ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
        if (h == null) return;
        // holder 可能是首帧出画之后才绑定好的：这里顺手把封面状态补齐
        if (firstFrameShown) h.showCover(false);
        if (player == null || !prepared) return;
        try {
            h.updateProgress((int) player.getCurrentPosition(), (int) player.getDuration());
        } catch (Throwable ignored) {
        }
    }

    private void armWatchdog(final int token, long delayMs) {
        cancelWatchdog();
        watchdog = () -> {
            watchdog = null;
            if (destroyed || token != playToken) return;
            if (userPaused) return;
            if (!prepared) {
                onAttemptFailed(token, "起播超时");
            } else if (!firstFrameShown) {
                onAttemptFailed(token, "解码了但一直没出画");
            }
        };
        handler.postDelayed(watchdog, delayMs);
    }

    private Runnable watchdog;

    private void cancelWatchdog() {
        if (watchdog != null) {
            handler.removeCallbacks(watchdog);
            watchdog = null;
        }
    }

    private void showPlayHint(String text) {
        if (textPlayHint == null) return;
        hintToken++;
        handler.removeCallbacks(hideHintRunnable);
        textPlayHint.setText(text);
        textPlayHint.setVisibility(View.VISIBLE);
    }

    private void hidePlayHint() {
        if (textPlayHint == null) return;
        hintToken++;
        handler.removeCallbacks(hideHintRunnable);
        textPlayHint.setVisibility(View.GONE);
    }

    /** 操作结果提示：3 秒后自动收起（和播放状态提示共用同一行） */
    private void showActionHint(String text) {
        showPlayHint(text);
        final int token = hintToken;
        handler.postDelayed(() -> {
            if (token == hintToken && !destroyed) hidePlayHint();
        }, 3000);
    }

    private ShortVideoItem currentItem() {
        return currentItemAt(currentIndex);
    }

    private ShortVideoItem currentItemAt(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    private ShortVideoPagerAdapter.Holder holderAt(int position) {
        if (recyclerView == null || position < 0) return null;
        RecyclerView.ViewHolder vh = recyclerView.findViewHolderForAdapterPosition(position);
        return vh instanceof ShortVideoPagerAdapter.Holder ? (ShortVideoPagerAdapter.Holder) vh : null;
    }

    // ---------------------------------------------------------------- 交互回调

    @Override
    public void onTogglePlay() {
        if (player == null || !prepared) return;
        if (player.isPlaying()) {
            try {
                player.pause();
            } catch (Throwable ignored) {
            }
            userPaused = true;
        } else {
            try {
                player.start();
            } catch (Throwable ignored) {
            }
            userPaused = false;
        }
        ShortVideoPagerAdapter.Holder h = holderAt(currentIndex);
        if (h != null) h.setPlaying(!userPaused);
    }

    @Override
    public void onSeekStart() {
        handler.removeCallbacks(progressRunnable);
    }

    @Override
    public void onSeek(ShortVideoItem item, int position, int progressMs) {
        if (player == null || !prepared || position != currentIndex) return;
        try {
            player.seekTo(progressMs);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onSeekStop() {
        handler.removeCallbacks(progressRunnable);
        handler.post(progressRunnable);
    }

    @Override
    public void onLike(final ShortVideoItem item, final int position) {
        if (SharedPreferencesUtil.getLong(SharedPreferencesUtil.mid, 0) == 0) {
            showActionHint("还没有登录，先登录再点赞");
            MsgUtil.showMsg("还没有登录喵~");
            return;
        }
        final ShortVideoPagerAdapter.Holder holder = holderAt(position);
        final boolean target = !(holder != null ? holder.liked : item.likeState == 1);
        showActionHint(target ? "正在点赞…" : "正在取消点赞…");
        CenterThreadPool.run(() -> {
            try {
                ensureAid(item);
                int code = LikeCoinFavApi.like(item.aid, target ? 1 : 0);
                if (code != 0) {
                    final String reason = "点赞失败，错误码：" + code;
                    runOnUiThread(() -> {
                        if (!destroyed) showActionHint(reason);
                    });
                    return;
                }
                item.likeCount += target ? 1 : -1;
                if (item.likeCount < 0) item.likeCount = 0;
                item.likeState = target ? 1 : 0;
                runOnUiThread(() -> {
                    if (destroyed) return;
                    ShortVideoPagerAdapter.Holder h = holderAt(position);
                    if (h != null) {
                        h.liked = target;
                        h.iconLike.setImageResource(target ? R.drawable.icon_like_1 : R.drawable.icon_like_0);
                        h.textLike.setText(item.likeCount > 0 ? ShortVideoItem.formatCount(item.likeCount) : "点赞");
                    }
                    showActionHint(target ? "已点赞" : "已取消点赞");
                });
            } catch (Exception e) {
                Logu.e(TAG, "点赞异常：" + e);
                runOnUiThread(() -> {
                    if (!destroyed) showActionHint("点赞失败");
                });
            }
        });
    }

    @Override
    public void onFav(ShortVideoItem item, int position) {
        if (SharedPreferencesUtil.getLong(SharedPreferencesUtil.mid, 0) == 0) {
            MsgUtil.showMsg("还没有登录，先登录再收藏");
            return;
        }
        if (item.aid <= 0 && TextUtils.isEmpty(item.bvid)) {
            showActionHint("还没取到视频信息，稍后再试");
            return;
        }
        if (item.aid <= 0) {
            // 相关推荐来的条目可能只有 bvid：先补 aid，再打开收藏夹选择
            CenterThreadPool.run(() -> {
                try {
                    ensureAid(item);
                    runOnUiThread(() -> {
                        if (!destroyed && item.aid > 0) openFavorite(item);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!destroyed) showActionHint("打开收藏夹失败");
                    });
                }
            });
            return;
        }
        openFavorite(item);
    }

    private void openFavorite(ShortVideoItem item) {
        Intent intent = new Intent(this, AddFavoriteActivity.class);
        intent.putExtra("aid", item.aid);
        startActivity(intent);
    }

    @Override
    public void onComment(ShortVideoItem item, int position) {
        // 评论、弹幕这些东西完整视频详情页才有：这里直接跳过去
        TerminalContext.getInstance().enterVideoDetailPage(this, item.aid, item.bvid, "video");
    }

    /** 补全 aid（相关推荐来的条目可能只有 bvid） */
    private void ensureAid(ShortVideoItem item) throws IOException, JSONException {
        if (item.aid > 0) return;
        if (TextUtils.isEmpty(item.bvid)) throw new JSONException("缺少 aid/bvid");
        VideoInfo info = VideoInfoApi.getVideoInfo(item.bvid);
        if (info != null) {
            item.aid = info.aid;
            if (item.cid <= 0 && info.cids != null && !info.cids.isEmpty() && info.cids.get(0) != null) {
                item.cid = info.cids.get(0);
            }
        }
    }

    // ---------------------------------------------------------------- 生命周期

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(progressRunnable);
        if (player != null) {
            try {
                if (player.isPlaying()) player.pause();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prepared && !userPaused && player != null) {
            try {
                if (!player.isPlaying()) player.start();
            } catch (Throwable ignored) {
            }
        }
        handler.removeCallbacks(progressRunnable);
        handler.post(progressRunnable);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        playToken++;
        cancelWatchdog();
        handler.removeCallbacksAndMessages(null);
        dropPlayer();
        if (videoSurface != null) {
            videoSurface.release();
            videoSurface = null;
        }
        super.onDestroy();
    }
}
