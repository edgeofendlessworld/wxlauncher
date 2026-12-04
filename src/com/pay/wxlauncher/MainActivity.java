package com.pay.wxlauncher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final String TARGET_PKG = "com.tencent.wechatkids";
    private static final String TARGET_ACT = "com.tencent.wechatkids.ui.home.HomeActivity";
    private static final String EXTRA_START_REASON = "EXTRA_START_REASON";
    private static final int REASON_PAY = 1;

    private static final long COLD_THRESHOLD_MS = 350L;
    private static final long COLD_RETRY_DELAY_MS = 1200L;
    private static final long WARM_RETRY_DELAY_MS = 700L;
    private static final long FALLBACK_RETRY_DELAY_MS = 1800L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long firstLaunchTime;
    private boolean firstLaunched;
    private boolean secondScheduled;

    private final Runnable secondLaunchTask = new Runnable() {
        @Override
        public void run() {
            firstLaunched = false;
            secondScheduled = true;
            launchHomePay();
            exitQuietly();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        overridePendingTransition(0, 0);
        startLaunchSequence();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        startLaunchSequence();
    }

    private void startLaunchSequence() {
        handler.removeCallbacksAndMessages(null);
        firstLaunched = false;
        secondScheduled = false;
        firstLaunchTime = SystemClock.elapsedRealtime();

        if (!launchHomePay()) {
            exitQuietly();
            return;
        }
        firstLaunched = true;
        handler.postDelayed(secondLaunchTask, FALLBACK_RETRY_DELAY_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (firstLaunched && !secondScheduled) {
            secondScheduled = true;
            long stopCost = SystemClock.elapsedRealtime() - firstLaunchTime;
            long delay = (stopCost >= COLD_THRESHOLD_MS)
                    ? COLD_RETRY_DELAY_MS
                    : WARM_RETRY_DELAY_MS;
            handler.removeCallbacks(secondLaunchTask);
            handler.postDelayed(secondLaunchTask, delay);
        }
    }

    private boolean launchHomePay() {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(TARGET_PKG, TARGET_ACT));
        intent.putExtra(EXTRA_START_REASON, REASON_PAY);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "未找到微信儿童手表版", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    private void exitQuietly() {
        handler.removeCallbacksAndMessages(null);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            finishAndRemoveTask();
        } else {
            finish();
        }
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
