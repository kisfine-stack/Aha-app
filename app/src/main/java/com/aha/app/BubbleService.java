package com.aha.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BubbleService extends Service {
    private static final String CHANNEL = "aha";
    private static final int OVERLAY = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    private static final int FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;

    private static final String[] LINES = {
        "Where have you been? He's been ghosting me for weeks.",
        "Don't throw shade at him, he's going through a lot.",
        "My interview? I totally nailed it.",
        "Honestly, I'm beat. Let's call it a night."
    };
    private static final String[] PLAIN = {
        "She asks where you were. She says he stopped replying to her messages for weeks.",
        "Don't say mean things about him. He has many problems right now.",
        "About my job interview: it went very well. I did it perfectly.",
        "To be honest, I'm very tired. Let's stop for tonight."
    };
    private static final Map<String, String> DICT = new HashMap<>();
    static {
        DICT.put("ghosting", "Suddenly stopping all contact with someone, with no explanation.");
        DICT.put("shade", "\"Throw shade\" means to say something mean or disrespectful about someone.");
        DICT.put("nailed", "\"Nailed it\" means did something extremely well.");
        DICT.put("beat", "Here it means very tired.");
        DICT.put("weeks", "A week is 7 days. Weeks means more than one week.");
        DICT.put("interview", "A meeting where someone asks you questions, often for a job.");
        DICT.put("totally", "Completely; very much.");
        DICT.put("honestly", "Telling the truth; being frank.");
        DICT.put("lot", "\"A lot\" means a large amount.");
        DICT.put("night", "The dark part of the day, after evening.");
    }

    private WindowManager wm;
    private TextView bubble;
    private WindowManager.LayoutParams bubbleLp;
    private LinearLayout panel;
    private boolean open = false;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        startAsForeground();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        makeBubble();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (panel != null) wm.removeView(panel); } catch (Exception ignored) { }
        try { if (bubble != null) wm.removeView(bubble); } catch (Exception ignored) { }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(
                new NotificationChannel(CHANNEL, "Aha!", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, CHANNEL)
                .setContentTitle("Aha! is on")
                .setContentText("Tap the orange bubble while you watch.")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    private void makeBubble() {
        bubble = new TextView(this);
        bubble.setText("?");
        bubble.setTextColor(Color.parseColor("#2A1300"));
        bubble.setTextSize(20);
        bubble.setTypeface(Typeface.DEFAULT_BOLD);
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#FF8A1F"));
        float r = dp(26);
        bg.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        bubble.setBackground(bg);
        bubble.setAlpha(0.8f);

        bubbleLp = new WindowManager.LayoutParams(dp(48), dp(52), OVERLAY, FLAGS,
                PixelFormat.TRANSLUCENT);
        bubbleLp.gravity = Gravity.TOP | Gravity.END;
        bubbleLp.x = 0;
        bubbleLp.y = dp(220);

        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downY;
            int startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        startY = bubbleLp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dy = e.getRawY() - downY;
                        if (Math.abs(dy) > dp(6)) moved = true;
                        if (moved) {
                            bubbleLp.y = Math.max(0, startY + (int) dy);
                            wm.updateViewLayout(bubble, bubbleLp);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            v.performClick();
                            if (open) closePanel(); else openPanel();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        wm.addView(bubble, bubbleLp);
    }

    private void openPanel() {
        open = true;
        bubble.setText("\u00d7");
        bubble.setAlpha(1f);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        boolean portrait = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(12), dp(56), dp(12));
        GradientDrawable pb = new GradientDrawable();
        pb.setColor(Color.parseColor("#E6120E14"));
        panel.setBackground(pb);

        TextView head = new TextView(this);
        head.setText("Tap any word for its meaning.");
        head.setTextColor(Color.parseColor("#AAFFFFFF"));
        head.setTextSize(12);
        panel.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        panel.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        final TextView card = new TextView(this);
        card.setVisibility(View.GONE);
        card.setTextColor(Color.parseColor("#2A1D12"));
        card.setTextSize(14);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(Color.parseColor("#FFF7EE"));
        cb.setCornerRadius(dp(10));
        card.setBackground(cb);
        card.setOnClickListener(v -> card.setVisibility(View.GONE));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(8);
        panel.addView(card, cardLp);

        for (int i = 0; i < LINES.length; i++) list.addView(lineView(i, card));

        int w, h, grav;
        if (portrait) {
            w = WindowManager.LayoutParams.MATCH_PARENT;
            h = (int) (dm.heightPixels * 0.58f);
            grav = Gravity.BOTTOM;
        } else {
            w = Math.min(dp(340), (int) (dm.widthPixels * 0.6f));
            h = WindowManager.LayoutParams.MATCH_PARENT;
            grav = Gravity.TOP | Gravity.END;
        }
        WindowManager.LayoutParams lp =
                new WindowManager.LayoutParams(w, h, OVERLAY, FLAGS, PixelFormat.TRANSLUCENT);
        lp.gravity = grav;
        wm.addView(panel, lp);

        wm.removeView(bubble);
        wm.addView(bubble, bubbleLp);
    }

    private void closePanel() {
        open = false;
        bubble.setText("?");
        bubble.setAlpha(0.8f);
        if (panel != null) {
            wm.removeView(panel);
            panel = null;
        }
    }

    private View lineView(final int index, final TextView card) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#22FFFFFF"));
        bg.setCornerRadius(dp(10));
        box.setBackground(bg);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = dp(8);
        box.setLayoutParams(boxLp);

        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        t.setLineSpacing(dp(4), 1f);
        t.setHighlightColor(Color.parseColor("#66FF8A1F"));
        SpannableString ss = new SpannableString(LINES[index]);
        Matcher m = Pattern.compile("[A-Za-z']+").matcher(LINES[index]);
        while (m.find()) {
            final String w = m.group();
            ss.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View v) { showCard(card, w, meaning(w)); }

                @Override
                public void updateDrawState(TextPaint ds) {
                    ds.setUnderlineText(false);
                    ds.setColor(Color.WHITE);
                }
            }, m.start(), m.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t.setText(ss);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        box.addView(t);

        TextView whole = new TextView(this);
        whole.setText("Explain whole line");
        whole.setTextColor(Color.parseColor("#FFB877"));
        whole.setTextSize(13);
        whole.setPadding(0, dp(6), 0, dp(2));
        whole.setOnClickListener(v ->
                showCard(card, "Whole line, in simple words", PLAIN[index]));
        box.addView(whole);
        return box;
    }

    private String meaning(String w) {
        String k = w.toLowerCase().replaceAll("[^a-z]", "");
        String m = DICT.get(k);
        return m != null ? m : "A basic word. The next stage adds AI, so every word gets explained.";
    }

    private void showCard(TextView card, String title, String body) {
        SpannableStringBuilder sb = new SpannableStringBuilder(title);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, title.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("\n").append(body).append("\n(tap here to close)");
        card.setText(sb);
        card.setVisibility(View.VISIBLE);
    }
}
