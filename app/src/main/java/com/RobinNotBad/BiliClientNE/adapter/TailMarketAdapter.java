package com.RobinNotBad.BiliClientNE.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.RobinNotBad.BiliClientNE.R;
import com.RobinNotBad.BiliClientNE.model.Reply;

import java.util.List;

/** 小尾巴市场：一行 = 别人分享的一条小尾巴 */
public class TailMarketAdapter extends RecyclerView.Adapter<TailMarketAdapter.TailHolder> {

    public interface OnTailClickListener {
        void onTailClick(Reply reply);
    }

    private final Context context;
    private final List<Reply> tails;
    private final OnTailClickListener listener;

    public TailMarketAdapter(Context context, List<Reply> tails, OnTailClickListener listener) {
        this.context = context;
        this.tails = tails;
        this.listener = listener;
    }

    @NonNull
    @Override
    public TailHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new TailHolder(LayoutInflater.from(context).inflate(R.layout.cell_tail_market, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull TailHolder holder, int position) {
        Reply reply = tails.get(position);
        holder.name.setText(reply.sender != null && reply.sender.name != null ? reply.sender.name : "已注销用户");
        holder.text.setText(reply.message);
        holder.itemView.setOnClickListener(view -> {
            if (listener != null) listener.onTailClick(reply);
        });
    }

    @Override
    public int getItemCount() {
        return tails.size();
    }

    static class TailHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView text;

        TailHolder(View view) {
            super(view);
            name = view.findViewById(R.id.tail_market_name);
            text = view.findViewById(R.id.tail_market_text);
        }
    }
}
