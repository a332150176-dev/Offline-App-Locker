package com.offlineapplocker.app;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class LockActivity extends Activity {
    private EditText pinInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String packageName = getIntent().getStringExtra("blocked_package");
        String label = packageName == null ? "האפליקציה" : getAppLabel(packageName);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(dp(28), dp(28), dp(28), dp(28));
        layout.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("האפליקציה נעולה");
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        layout.addView(title, matchWrap());

        TextView description = new TextView(this);
        description.setText(label + " חסומה לפי לוח הזמנים שהוגדר.");
        description.setTextSize(17);
        description.setGravity(Gravity.CENTER);
        description.setPadding(0, dp(14), 0, dp(20));
        layout.addView(description, matchWrap());

        pinInput = new EditText(this);
        pinInput.setSingleLine(true);
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pinInput.setHint("קוד מנהל");
        layout.addView(pinInput, matchWrap());

        Button unlock = new Button(this);
        unlock.setText("שחרור זמני – 15 דקות");
        unlock.setOnClickListener(v -> tryUnlock());
        layout.addView(unlock, matchWrap());

        TextView note = new TextView(this);
        note.setText("לשחרור יש לפנות לאדם שמחזיק בקוד המנהל.");
        note.setTextSize(14);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(18), 0, 0);
        layout.addView(note, matchWrap());

        setContentView(layout);
    }

    private void tryUnlock() {
        String pin = pinInput.getText().toString();
        if (AppSettings.verifyPin(this, pin)) {
            AppSettings.grantTemporaryUnlock(this, 15);
            finish();
        } else {
            pinInput.setText("");
            pinInput.setError("הקוד אינו נכון");
        }
    }

    private String getAppLabel(String packageName) {
        try {
            return getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0)).toString();
        } catch (Exception exception) {
            return "האפליקציה";
        }
    }

    @Override
    public void onBackPressed() {
        // Keep the lock screen visible when the system Back action is used.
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
