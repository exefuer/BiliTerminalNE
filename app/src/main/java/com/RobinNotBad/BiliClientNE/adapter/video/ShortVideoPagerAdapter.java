package com.RobinNotBad.BiliClientNE.adapter.video;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.model.ShortVideoItem;
import com.RobinNotBad.BiliClientNE.util.GlideUtil;
import com.RobinNotBad.BiliClientNE.util.StringUtil;
import com.RobinNotBad.BiliClientNE.activity.video.shortvideo.ShortVideoActivity;

import java.util.List;

/**
 * 竖屏短视频的一屏一条（垂直 RecyclerView + PagerSnapHelper）。
 * 页面只负责「封面 / 文案 / 操作栏 / 进度」，播放器由 {@link ShortVideoActivity} 统一持有。
 */
public class ShortVideoPagerAdapter extends RecyclerView.Adapter<ShortVideoPagerAdapter.Holder> {

    public interface Callback {
        void onLike(ShortVideoItem item, int position);

        void onFav(ShortVideoItem item, int position);

        /** 评论按钮：打开完整视频详情页（评论/弹幕都在那边） */
        void onComment(ShortVideoItem item, int position);

        void onTogglePlay();

        void onSeek(ShortVideoItem item, int position, int progressMs);

        void onSeekStart();

        void onSeekStop();
    }

    private final List<ShortVideoItem> items;
    private final Callback callback;

    public ShortVideoPagerAdapter(List<ShortVideoItem> items, Callback callback) {
        this.items = items;
        this.callback = callback;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.cell_short_video_page, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public ShortVideoItem getItem(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    public class Holder extends RecyclerView.ViewHolder {
        public final View pageRoot;
        public final ImageView coverImage, playIcon, iconLike, iconFav, btnPlayPause;
        public final ProgressBar buffering;
        public final TextView textLike, textFav, textComment, textAuthor, textTitle, textMeta, textTime;
        public final SeekBar seekBar;

        public boolean liked = false;
        public boolean faved = false;
        /** 正在拖进度条：这时不让播放器的进度回写抢滑块 */
        boolean seeking = false;

        public Holder(@NonNull View itemView) {
            super(itemView);
            pageRoot = itemView.findViewById(R.id.pageRoot);
            coverImage = itemView.findViewById(R.id.coverImage);
            playIcon = itemView.findViewById(R.id.playIcon);
            btnPlayPause = itemView.findViewById(R.id.btnPlayPause);
            buffering = itemView.findViewById(R.id.buffering);
            iconLike = itemView.findViewById(R.id.iconLike);
            iconFav = itemView.findViewById(R.id.iconFav);
            textLike = itemView.findViewById(R.id.textLike);
            textFav = itemView.findViewById(R.id.textFav);
            textComment = itemView.findViewById(R.id.textComment);
            textAuthor = itemView.findViewById(R.id.textAuthor);
            textTitle = itemView.findViewById(R.id.textTitle);
            textMeta = itemView.findViewById(R.id.textMeta);
            textTime = itemView.findViewById(R.id.textTime);
            seekBar = itemView.findViewById(R.id.seekBar);

            // 点画面（空白处）= 暂停/继续；子控件自己消费点击，不会冒泡到这里
            itemView.setOnClickListener(v -> callback.onTogglePlay());

            itemView.findViewById(R.id.actionLike).setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                callback.onLike(items.get(pos), pos);
            });
            itemView.findViewById(R.id.actionFav).setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                callback.onFav(items.get(pos), pos);
            });
            itemView.findViewById(R.id.actionComment).setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                callback.onComment(items.get(pos), pos);
            });
            btnPlayPause.setOnClickListener(v -> callback.onTogglePlay());

            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    int pos = getAdapterPosition();
                    if (pos == RecyclerView.NO_POSITION) return;
                    callback.onSeek(items.get(pos), pos, progress * 1000);
                }

                @Override
                public void onStartTrackingTouch(SeekBar bar) {
                    seeking = true;
                    callback.onSeekStart();
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                    seeking = false;
                    callback.onSeekStop();
                }
            });
        }

        public void bind(ShortVideoItem item) {
            liked = item.likeState == 1;
            faved = item.favState == 1;
            seeking = false;
            textAuthor.setText(item.author);
            textTitle.setText(item.title);
            textMeta.setText(item.viewCount);
            textLike.setText(item.likeCount > 0 ? ShortVideoItem.formatCount(item.likeCount) : "点赞");
            textFav.setText(item.favCount > 0 ? ShortVideoItem.formatCount(item.favCount) : "收藏");
            textComment.setText(item.replyCount > 0 ? ShortVideoItem.formatCount(item.replyCount) : "评论");
            iconLike.setImageResource(liked ? R.drawable.icon_like_1 : R.drawable.icon_like_0);
            iconFav.setImageResource(faved ? R.drawable.icon_fav_1 : R.drawable.icon_fav_0);
            seekBar.setMax(0);
            seekBar.setProgress(0);
            textTime.setText("00:00 / 00:00");
            setPlaying(true);
            buffering.setVisibility(View.GONE);
            coverImage.setImageResource(R.mipmap.placeholder);
            showCover(true);
            if (item.cover != null && !item.cover.isEmpty()) {
                GlideUtil.request(coverImage, item.cover, R.mipmap.placeholder);
            }
        }

        /**
         * 当前页首帧出来前必须用不透明黑底 + 封面盖住下面的 TextureView，
         * 出画后封面隐藏、页面底变透明才能露出播放画面。
         */
        public void showCover(boolean show) {
            coverImage.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
            pageRoot.setBackgroundColor(show ? 0xFF000000 : 0x00000000);
        }

        public void setPlaying(boolean playing) {
            playIcon.setVisibility(playing ? View.GONE : View.VISIBLE);
            btnPlayPause.setImageResource(playing ? R.drawable.btn_player_pause : R.drawable.icon_play_16);
            btnPlayPause.setContentDescription(playing ? "暂停" : "继续播放");
        }

        public void setBuffering(boolean visible) {
            buffering.setVisibility(visible ? View.VISIBLE : View.GONE);
        }

        public void updateProgress(int progressMs, int durationMs) {
            if (seeking) return;
            int total = Math.max(0, durationMs) / 1000;
            if (seekBar.getMax() != total) seekBar.setMax(total);
            int current = Math.max(0, progressMs) / 1000;
            if (current > total) current = total;
            seekBar.setProgress(current);
            textTime.setText(StringUtil.toTime(current) + " / " + StringUtil.toTime(total));
        }
    }
}
