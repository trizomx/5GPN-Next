package io.github.trizomx.dnstile;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

// Isolate the settings task from Android finishing a disabled launcher target.
public final class Launcher extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, SettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }
}
