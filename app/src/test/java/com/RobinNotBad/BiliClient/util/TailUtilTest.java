package com.RobinNotBad.BiliClient.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

import com.RobinNotBad.BiliClientNE.util.TailUtil;

/** 评论小尾巴拼接：不能影响原评论，也不能撑爆字数上限 */
public class TailUtilTest {

    private static final String TAIL = "————该评论来自Pixel 7端哔哩终端，@RobinNotBad";

    @Test
    public void noTailKeepsText() {
        assertEquals("写点啥", TailUtil.compose("写点啥", ""));
        assertEquals("写点啥", TailUtil.compose("写点啥", null));
    }

    @Test
    public void tailAppendedOnNewLine() {
        assertEquals("写点啥\n" + TAIL, TailUtil.compose("写点啥", TAIL));
    }

    @Test
    public void tailOnlyWhenTextEmpty() {
        assertEquals(TAIL, TailUtil.compose("", TAIL));
        assertEquals(TAIL, TailUtil.compose(null, TAIL));
    }

    @Test
    public void tooLongFallsBackToText() {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < TailUtil.MAX_REPLY_LENGTH; i++) body.append('字');
        String text = body.toString();

        // 正文本身已经顶满，拼上尾巴会超限，此时只发正文
        assertEquals(text, TailUtil.compose(text, TAIL));

        // 正文刚好留出空位就能带上
        String shorter = text.substring(0, TailUtil.MAX_REPLY_LENGTH - TAIL.length() - 1);
        assertEquals(shorter + "\n" + TAIL, TailUtil.compose(shorter, TAIL));
    }
}
