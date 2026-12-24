// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One text box in another process, as in any app. Java, because the test package carries no Kotlin library of its own.
 * Extras: inputType, imeOptions, text, cursor, web, restarts, and mark, by which a test knows this text box from the one before.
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

    /** A web page's text box: "textarea" or "rich". What it holds is shown between bars in a line described as "web". */
    private void showWeb(String kind, String mark) {
        TextView shown = new TextView(this);
        shown.setContentDescription("web");
        WebView web = new WebView(this) {
            @Override
            public InputConnection onCreateInputConnection(EditorInfo info) {
                InputConnection made = super.onCreateInputConnection(info);
                info.privateImeOptions = mark;
                return made;
            }
        };
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                shown.setText(title);
            }
        });
        String box = kind.equals("rich")
                ? "<div id=b contenteditable style='font-size:24px;min-height:300px;border:1px solid'></div>"
                : "<textarea id=b style='font-size:24px;width:95%;height:300px'></textarea>";
        web.loadDataWithBaseURL("https://localhost/", "<html><head><meta charset=utf-8><title>||</title></head><body>" + box
                + "<script>b.oninput=function(){document.title='|'+(b.value===undefined?b.textContent:b.value).replace(/\\u00a0/g,' ')+'|'}</script>"
                + "</body></html>", "text/html", "utf-8", null);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setFitsSystemWindows(true);
        column.addView(shown);
        web.setContentDescription("page");
        column.addView(web, new LinearLayout.LayoutParams(-1, 400 * (int) getResources().getDisplayMetrics().density));
        setContentView(column);
    }

    private void show(Intent intent) {
        if (intent.getStringExtra("web") != null) {
            showWeb(intent.getStringExtra("web"), intent.getStringExtra("mark"));
            return;
        }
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
        if (intent.getBooleanExtra("restarts", false)) {
            // Some apps start the keyboard's input anew after every change.
            box.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) { }

                @Override
                public void afterTextChanged(Editable s) {
                    getSystemService(InputMethodManager.class).restartInput(box);
                }
            });
        }
        frame.addView(box, new FrameLayout.LayoutParams(-1, -2));
        setContentView(frame);
        box.requestFocus();
        box.postDelayed(() -> getSystemService(InputMethodManager.class).showSoftInput(box, 0), 300);
    }
}
