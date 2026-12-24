// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

/**
 * One text box in another process, as in any app. Java, because the test package carries no Kotlin library of its own.
 * Extras: inputType, imeOptions, text, cursor, and mark, by which a test knows this text box from the one before.
 */
public class FieldsActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        show(intent);
    }

    private void show(Intent intent) {
        FrameLayout frame = new FrameLayout(this);
        frame.setFitsSystemWindows(true);
        // Without Android's spell checker: a tap on a word it marks opens its own pop-up, which takes the next touch.
        EditText box = new EditText(this) {
            @Override
            public boolean isSuggestionsEnabled() {
                return false;
            }
        };
        box.setContentDescription("box");
        box.setInputType(intent.getIntExtra("inputType", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        box.setImeOptions(intent.getIntExtra("imeOptions", EditorInfo.IME_NULL));
        box.setPrivateImeOptions(intent.getStringExtra("mark"));
        String text = intent.getStringExtra("text");
        if (text != null) box.setText(text);
        box.setSelection(Math.min(intent.getIntExtra("cursor", box.length()), box.length()));
        frame.addView(box, new FrameLayout.LayoutParams(-1, -2));
        setContentView(frame);
        box.requestFocus();
        box.postDelayed(() -> getSystemService(InputMethodManager.class).showSoftInput(box, 0), 300);
    }
}
