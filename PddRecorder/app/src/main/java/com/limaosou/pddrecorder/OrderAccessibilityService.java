package com.limaosou.pddrecorder;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 无障碍服务：监听拼多多页面，检测到支付成功页时抓取屏幕文字并解析入库。 */
public class OrderAccessibilityService extends AccessibilityService {

    private static final String TAG = "PddRecorderA11y";
    private static final String PDD_PACKAGE = "com.xunmeng.pinduoduo";
    private static final String PREFS = "pdd_recorder_prefs";
    private static final String KEY_ENABLED = "capture_enabled";
    private static final long CAPTURE_COOLDOWN = 4000L; // 同一支付成功页 4 秒内不重复处理

    private DbHelper db;
    private Handler mainHandler;
    private long lastCaptureAt = 0;
    private final Set<String> recentOrderKeys = new HashSet<>();

    @Override
    public void onCreate() {
        super.onCreate();
        db = new DbHelper(this);
        mainHandler = new Handler(Looper.getMainLooper());
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) info = new AccessibilityServiceInfo();
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.notificationTimeout = 300;
        info.packageNames = new String[]{PDD_PACKAGE};
        setServiceInfo(info);
        Log.d(TAG, "无障碍服务已连接");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_ENABLED, true)) return;
        if (event == null || event.getPackageName() == null) return;
        if (!PDD_PACKAGE.equals(event.getPackageName().toString())) return;

        long now = System.currentTimeMillis();
        if (now - lastCaptureAt < CAPTURE_COOLDOWN) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        List<String> texts = new ArrayList<>();
        collectTexts(root, texts);
        if (texts.isEmpty()) return;

        OrderParser.Result parsed = OrderParser.parse(texts);
        if (!parsed.isSuccessPage) return;
        if (parsed.price <= 0) {
            Log.d(TAG, "检测到成功页但未解析出价格，跳过");
            return;
        }

        // 去重：订单号优先
        String key = parsed.orderNo.isEmpty()
                ? (parsed.date + "|" + parsed.product + "|" + parsed.price)
                : ("ORD|" + parsed.orderNo);
        if (recentOrderKeys.contains(key)) return;

        Record r = new Record(parsed.date, parsed.product, parsed.price, parsed.qty,
                parsed.shop, "", parsed.orderNo, parsed.note);
        boolean inserted = db.insertIfNew(r);
        lastCaptureAt = now;
        if (inserted) {
            recentOrderKeys.add(key);
            saveLastCapture(parsed.debug);
            Log.d(TAG, "已入库: " + parsed.debug);
            mainHandler.post(() -> Toast.makeText(OrderAccessibilityService.this,
                    "已记录：" + parsed.product + " " + parsed.price + "元", Toast.LENGTH_LONG).show());
        } else {
            Log.d(TAG, "重复订单，跳过: " + parsed.debug);
        }
    }

    private void collectTexts(AccessibilityNodeInfo node, List<String> out) {
        if (node == null) return;
        CharSequence text = node.getText();
        if (text != null && text.length() > 0) {
            String s = text.toString().trim();
            if (!s.isEmpty() && out.size() < 400) out.add(s);
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            collectTexts(node.getChild(i), out);
        }
    }

    private void saveLastCapture(String debug) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit().putString("last_capture", debug)
                .putLong("last_capture_at", System.currentTimeMillis()).apply();
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "无障碍服务被中断");
    }
}
