package com.offlineapplocker.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

public class AppLockAccessibilityService extends AccessibilityService {
    private String lastBlockedPackage;
    private long lastLaunchTime;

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
