package com.layaranak.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Titik masuk HOME terpisah agar ikon aplikasi biasa selalu tersedia. */
public final class BerandaTV extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, MainActivity.class).setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }
}
