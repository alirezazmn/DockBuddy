package com.dockbuddy.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** Android 4.0+ touchpad: one-finger pointer, tap click, long-press right click,
 * two-finger scrolling and an explicit drag latch. */
public class MouseActivity extends Activity {
    private ApiClient api;
    private Handler handler = new Handler();
    private TextView pad;
    private float lastX, lastY, downX, downY, secondY, secondX;
    private boolean moved, rightClicked, dragging, multi;
    private boolean dragLatch;
    private static final float SLOP = 9f;
    private Runnable longPress;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        api = new ApiClient(new Prefs(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(20, 24, 29));

        pad = new TextView(this);
        pad.setText("TOUCHPAD\n\nیک انگشت: حرکت موس و ضربه برای کلیک چپ\nنگه‌داشتن: کلیک راست\nدو انگشت: اسکرول");
        pad.setTextColor(Color.WHITE);
        pad.setTextSize(19);
        pad.setGravity(Gravity.CENTER);
        pad.setBackgroundColor(Color.rgb(38, 48, 58));
        root.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1));
        pad.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { return handleTouch(e); }
        });

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(8, 6, 8, 6);
        Button drag = new Button(this);
        drag.setText("کشیدن: خاموش");
        drag.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dragLatch = !dragLatch;
                ((Button)v).setText(dragLatch ? "کشیدن: روشن" : "کشیدن: خاموش");
                if (dragLatch) mouse("leftDown", 0, 0, 0);
                else mouse("leftUp", 0, 0, 0);
            }
        });
        Button right = new Button(this);
        right.setText("کلیک راست");
        right.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { mouse("rightClick", 0, 0, 0); }
        });
        Button back = new Button(this);
        back.setText("بازگشت");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(drag, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private boolean handleTouch(MotionEvent e) {
        int action = e.getAction() & MotionEvent.ACTION_MASK;
        if (action == MotionEvent.ACTION_DOWN) {
            downX = lastX = e.getX(); downY = lastY = e.getY();
            moved = rightClicked = multi = false;
            if (!dragLatch) {
                longPress = new Runnable() {
                    @Override public void run() {
                        if (!moved && !multi) { rightClicked = true; mouse("rightClick", 0, 0, 0); }
                    }
                };
                handler.postDelayed(longPress, 550);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            handler.removeCallbacks(longPress);
            multi = true;
            secondX = e.getX(0); secondY = e.getY(0);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (e.getPointerCount() >= 2) {
                handler.removeCallbacks(longPress);
                float x = e.getX(0), y = e.getY(0);
                int sy = Math.round((secondY - y) * 2.2f);
                int sx = Math.round((secondX - x) * 2.2f);
                if (Math.abs(sy) >= 2) mouse("scroll", 0, 0, sy);
                if (Math.abs(sx) >= 3) mouse("hscroll", 0, 0, sx);
                secondX = x; secondY = y;
                return true;
            }
            if (multi) return true; // do not turn the end of a two-finger scroll into a click or pointer move\n            float x = e.getX(), y = e.getY();
            float dx = x - lastX, dy = y - lastY;
            if (Math.abs(x - downX) + Math.abs(y - downY) > SLOP) {
                moved = true;
                handler.removeCallbacks(longPress);
                if (!dragging && !dragLatch && !rightClicked) {
                    mouse("leftDown", 0, 0, 0);
                    dragging = true;
                }
            }
            if (Math.abs(dx) + Math.abs(dy) > 0.5f) {
                mouse("move", Math.round(dx * 2.0f), Math.round(dy * 2.0f), 0);
            }
            lastX = x; lastY = y;
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            multi = false;
            lastX = e.getX(0); lastY = e.getY(0);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            handler.removeCallbacks(longPress);
            if (dragging && !dragLatch) { mouse("leftUp", 0, 0, 0); dragging = false; }
            else if (action == MotionEvent.ACTION_UP && !moved && !rightClicked && !multi && !dragLatch) mouse("leftClick", 0, 0, 0);
            return true;
        }
        return true;
    }

    private void mouse(String action, int dx, int dy, int wheel) {
        try {
            api.postMouse(new JSONObject().put("action", action).put("dx", dx).put("dy", dy).put("wheel", wheel));
        } catch (Exception ignored) { }
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(longPress);
        if (dragging || dragLatch) mouse("leftUp", 0, 0, 0);
        dragging = dragLatch = false;
    }
}