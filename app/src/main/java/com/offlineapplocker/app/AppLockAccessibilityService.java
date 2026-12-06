package com.offlineapplocker.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

public class AppLockAccessibilityService extends AccessibilityService {
    private String lastBlockedPackage;
    private long lastLaunchTime;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();

        // Re-apply the declared event configuration whenever Android reconnects the service.
        lastBlockedPackage = null;
        lastLaunchTime = 0L;

        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.notificationTimeout = 100;
            setServiceInfo(info);
        }

        // Saved locally for diagnostics after device restart; no network is used.
        AppSettings.recordServiceConnected(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }

        CharSequence packageName = event.getPackageName();
        if (packageName == null) return;

        String currentPackage = packageName.toString();
        if (!AppSettings.isPackageLocked(this, currentPackage)) {
            if (currentPackage.equals(getPackageName())) {
                lastBlockedPackage = null;
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (currentPackage.equals(lastBlockedPackage) && now - lastLaunchTime < 1500L) {
            return;
        }

        lastBlockedPackage = currentPackage;
        lastLaunchTime = now;

        Intent lockIntent = new Intent(this, LockActivity.class);
        lockIntent.putExtra("blocked_package", currentPackage);
        lockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(lockIntent);
    }

    @Override
    public void onInterrupt() {
        // No remote services or network communication are used.
    }
}
