package com.offlineapplocker.app;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Date;

public class MainActivity extends Activity {
    private final Set<String> selectedPackages = new HashSet<>();
    private final List<AppEntry> installedApps = new ArrayList<>();
    private int startMinutes = 21 * 60;
    private int endMinutes = 7 * 60;
    private LinearLayout content;
    private boolean setupMode;

    private static class AppEntry {
        final String packageName;
        final String label;

        AppEntry(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        selectedPackages.addAll(AppSettings.getBlockedPackages(this));
        startMinutes = AppSettings.getStartMinutes(this);
        endMinutes = AppSettings.getEndMinutes(this);
        if (AppSettings.isArmed(this)) {
            showDashboard();
        } else {
            showEditor(true);
        }
    }

    private void beginPage(String title) {
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(24), dp(20), dp(28));
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.addView(content);
        setContentView(scroll);

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(25);
        heading.setGravity(Gravity.RIGHT);
        heading.setPadding(0, 0, 0, dp(12));
        content.addView(heading);
    }

    private boolean isLockServiceEnabled() {
        AccessibilityManager manager =
                (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        if (manager == null) return false;

        List<AccessibilityServiceInfo> enabled =
                manager.getEnabledAccessibilityServiceList(
                        AccessibilityServiceInfo.FEEDBACK_ALL_MASK);

        for (AccessibilityServiceInfo info : enabled) {
            if (info.getResolveInfo() == null || info.getResolveInfo().serviceInfo == null) {
                continue;
            }
            String servicePackage = info.getResolveInfo().serviceInfo.packageName;
            String serviceName = info.getResolveInfo().serviceInfo.name;
            if (getPackageName().equals(servicePackage)
                    && AppLockAccessibilityService.class.getName().equals(serviceName)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh the dashboard when returning from Android Accessibility settings.
        if (AppSettings.isArmed(this)) {
            showDashboard();
        }
    }

    private void showDashboard() {
        beginPage("משמעת דיגיטלית");
        addText("ההגדרות שמורות במכשיר ופועלות ללא חיבור לאינטרנט.");

        boolean serviceEnabled = isLockServiceEnabled();
        long connectedAt = AppSettings.getServiceConnectedAt(this);
        long estimatedBootTime = System.currentTimeMillis() - SystemClock.elapsedRealtime();

        if (!serviceEnabled) {
            addText("מצב שירות הנעילה: כבוי בהגדרות Android.");
        } else if (connectedAt < estimatedBootTime) {
            addText("מצב שירות הנעילה: מסומן כמופעל, אך לא נרשם חיבור מחדש מאז הדלקת המכשיר. נסה לכבות ולהפעיל את השירות בהגדרות הנגישות.");
        } else {
            String lastConnected = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT)
                    .format(new Date(connectedAt));
            addText("מצב שירות הנעילה: התחבר לאחרונה בהדלקה זו. זמן חיבור: " + lastConnected);
        }
        addText("שעות הנעילה: " + formatTime(AppSettings.getStartMinutes(this))
                + " עד " + formatTime(AppSettings.getEndMinutes(this)));
        addText("אפליקציות שנבחרו לנעילה: " + AppSettings.getBlockedPackages(this).size());
        addText(AppSettings.isWithinSchedule(this)
                ? "לפי לוח הזמנים, זהו זמן נעילה."
                : "לפי לוח הזמנים, כרגע אין נעילה.");
        addText("כדי שהחסימה תפעל, יש להפעיל את שירות הנעילה בהגדרות הנגישות של Android.");
        addButton("הפעלת שירות הנעילה", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addButton("ניהול הגדרות (קוד מנהל)", v -> showAdminPinDialog());
        addText("הערה: זו גרסה ראשונית. בשלב זה החסימה אינה מונעת הסרה, עצירת שירות או איפוס נתונים דרך הגדרות המכשיר.");
    }

    private void showAdminPinDialog() {
        EditText pinInput = new EditText(this);
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pinInput.setHint("קוד מנהל");
        new AlertDialog.Builder(this)
                .setTitle("כניסה לניהול")
                .setView(pinInput)
                .setNegativeButton("ביטול", null)
                .setPositiveButton("אישור", (dialog, which) -> {
                    if (AppSettings.verifyPin(this, pinInput.getText().toString())) {
                        selectedPackages.clear();
                        selectedPackages.addAll(AppSettings.getBlockedPackages(this));
                        startMinutes = AppSettings.getStartMinutes(this);
                        endMinutes = AppSettings.getEndMinutes(this);
                        showEditor(false);
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("הקוד אינו נכון.")
                                .setPositiveButton("סגירה", null)
                                .show();
                    }
                })
                .show();
    }

    private void showEditor(boolean firstSetup) {
        setupMode = firstSetup;
        beginPage(firstSetup ? "הגדרת מנהל" : "ניהול הגבלות");
        if (firstSetup) {
            addText("בקש מאדם שאתה סומך עליו לבחור ולהזין קוד מנהל. האפליקציה תשמור אימות חד-כיווני ולא תציג את הקוד לאחר השמירה.");
            EditText pin = new EditText(this);
            pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            pin.setHint("קוד מנהל – לפחות 6 ספרות");
            content.addView(pin, matchWrap());
            EditText confirm = new EditText(this);
            confirm.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            confirm.setHint("הקלדה חוזרת של הקוד");
            content.addView(confirm, matchWrap());

            addEditorControls(firstSetup, pin, confirm);
        } else {
            addText("רק מי שמחזיק בקוד המנהל יכול לשנות את ההגבלות.");
            addEditorControls(false, null, null);
        }
    }

    private void addEditorControls(boolean firstSetup, EditText pin, EditText confirm) {
        addButton("בחירת אפליקציות לנעילה", v -> showAppPicker());
        addText("נבחרו " + selectedPackages.size() + " אפליקציות.");
        addButton("שעת תחילת נעילה: " + formatTime(startMinutes), v ->
                showTimePicker(true));
        addButton("שעת סיום נעילה: " + formatTime(endMinutes), v ->
                showTimePicker(false));
        addText("אם שעת הסיום מוקדמת משעת ההתחלה, הנעילה תמשיך גם אחרי חצות. אם שתי השעות זהות, הנעילה תהיה כל היום.");
        addButton(firstSetup ? "הפעלת ההגבלות" : "שמירת שינויים", v -> {
            if (selectedPackages.isEmpty()) {
                showMessage("בחר לפחות אפליקציה אחת לנעילה.");
                return;
            }
            if (firstSetup) {
                String first = pin.getText().toString();
                String second = confirm.getText().toString();
                if (first.length() < 6 || !first.matches("[0-9]+")) {
                    showMessage("קוד המנהל חייב להכיל לפחות 6 ספרות.");
                    return;
                }
                if (!first.equals(second)) {
                    showMessage("הקודים אינם זהים.");
                    return;
                }
                try {
                    AppSettings.setPin(this, first);
                } catch (Exception exception) {
                    showMessage("לא ניתן לשמור את קוד המנהל. נסה שוב.");
                    return;
                }
                AppSettings.setArmed(this, true);
            }
            AppSettings.setBlockedPackages(this, selectedPackages);
            AppSettings.setSchedule(this, startMinutes, endMinutes);
            showDashboard();
        });
        if (!firstSetup) {
            addButton("חזרה למסך הראשי", v -> showDashboard());
        }
    }

    private void showAppPicker() {
        loadLaunchableApps();
        if (installedApps.isEmpty()) {
            showMessage("לא נמצאו אפליקציות שניתן להפעיל.");
            return;
        }
        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];
        for (int i = 0; i < installedApps.size(); i++) {
            AppEntry app = installedApps.get(i);
            labels[i] = app.label;
            checked[i] = selectedPackages.contains(app.packageName);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("בחר אפליקציות לחסימה")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> {
                    String packageName = installedApps.get(which).packageName;
                    if (isChecked) selectedPackages.add(packageName);
                    else selectedPackages.remove(packageName);
                })
                .setPositiveButton("שמירה", (d, which) -> refreshEditorCounts())
                .setNegativeButton("ביטול", null)
                .create();
        dialog.show();
    }

    private void loadLaunchableApps() {
        installedApps.clear();
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        for (ApplicationInfo info : apps) {
            if (info.packageName.equals(getPackageName())) continue;
            Intent launch = pm.getLaunchIntentForPackage(info.packageName);
            if (launch == null) continue;
            String label;
            try {
                label = pm.getApplicationLabel(info).toString();
            } catch (Exception exception) {
                label = info.packageName;
            }
            installedApps.add(new AppEntry(info.packageName, label));
        }
        Collections.sort(installedApps, Comparator.comparing(a -> a.label.toLowerCase(Locale.ROOT)));
    }

    private void refreshEditorCounts() {
        if (content != null) {
            // Rebuild the editor so the visible selected-app count is up to date.
            showEditor(setupMode);
        }
    }

    private void showTimePicker(boolean isStart) {
        int value = isStart ? startMinutes : endMinutes;
        new TimePickerDialog(this, (view, hour, minute) -> {
            int selected = hour * 60 + minute;
            if (isStart) startMinutes = selected;
            else endMinutes = selected;
            showEditor(setupMode);
        }, value / 60, value % 60, true).show();
    }

    private void addText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(16);
        view.setGravity(Gravity.RIGHT);
        view.setPadding(0, dp(6), 0, dp(10));
        content.addView(view, matchWrap());
    }

    private void addButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(listener);
        content.addView(button, matchWrap());
    }

    private void showMessage(String message) {
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton("הבנתי", null)
                .show();
    }

    private String formatTime(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
