package com.example.minibrowser;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;

public class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/home.html";
    private WebView web;
    private EditText address;
    private WebView popup;
    private LinearLayout root;
    private LinearLayout bar;
    private FrameLayout pages;
    private ProgressBar progress;
    private TextView back;
    private TextView forward;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFocusableInTouchMode(true);

        address = new EditText(this);
        address.setSingleLine(true);
        address.setHint("Search or enter address");
        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(dark ? 0xFF2C2C2E : 0xFFFFFFFF);
        pill.setCornerRadius(dp(14));
        address.setBackground(pill);
        address.setTextColor(dark ? 0xFFFFFFFF : 0xFF000000);
        address.setHintTextColor(0xFF8E8E93);
        address.setTextSize(16);
        address.setGravity(Gravity.CENTER);
        address.setPadding(dp(16), dp(11), dp(16), dp(11));
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setSelectAllOnFocus(true);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setBuiltInZoomControls(true);
        web.getSettings().setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String s = r.getUrl().getScheme();
                // Keep web pages in the app, ignore other link types
                return !("http".equals(s) || "https".equals(s));
            }

            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                if (!address.hasFocus()) address.setText(HOME.equals(url) ? "" : url);
                updateButtons();
            }
        });

        web.getSettings().setSupportMultipleWindows(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int value) {
                progress.setProgress(value);
                progress.setVisibility(value < 100 ? View.VISIBLE : View.INVISIBLE);
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture, Message resultMsg) {
                closePopup();
                popup = new WebView(MainActivity.this);
                popup.getSettings().setJavaScriptEnabled(true);
                popup.getSettings().setDomStorageEnabled(true);
                CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                        address.setText(url);
                    }
                });
                popup.setWebChromeClient(new WebChromeClient() {
                    @Override
                    public void onCloseWindow(WebView window) {
                        closePopup();
                    }
                });

                web.setVisibility(View.GONE);
                pages.addView(popup, new FrameLayout.LayoutParams(-1, -1));

                // This links the popup to the page that opened it
                ((WebView.WebViewTransport) resultMsg.obj).setWebView(popup);
                resultMsg.sendToTarget();
                updateButtons();
                return true;
            }
        });

        address.setOnEditorActionListener((v, action, event) -> {
            load(address.getText().toString().trim());
            return true;
        });

        // Page on top, Safari-style bar at the bottom
        pages = new FrameLayout(this);
        pages.addView(web, new FrameLayout.LayoutParams(-1, -1));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.INVISIBLE);

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(dark ? 0xFF1C1C1E : 0xFFF2F2F7);

        LinearLayout.LayoutParams pillSize = new LinearLayout.LayoutParams(-1, -2);
        pillSize.setMargins(dp(12), dp(8), dp(12), dp(2));
        bar.addView(address, pillSize);

        LinearLayout buttons = new LinearLayout(this);
        back = button(buttons, "\u2039", "Back", 32, v -> goBack());
        forward = button(buttons, "\u203A", "Forward", 32, v -> {
            if (popup == null && web.canGoForward()) web.goForward();
        });
        button(buttons, "Share", "Share page", 15, v -> {
            if (web.getUrl() == null || HOME.equals(web.getUrl())) return;
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, web.getUrl());
            startActivity(Intent.createChooser(send, "Share"));
        });
        button(buttons, "\u2302", "Home", 26, v -> {
            closePopup();
            address.clearFocus();
            web.loadUrl(HOME);
        });
        button(buttons, "\u21BB", "Reload", 24, v -> (popup != null ? popup : web).reload());
        bar.addView(buttons, new LinearLayout.LayoutParams(-1, dp(48)));

        root.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        updateButtons();

        // Keep content clear of the status bar and keyboard; let pages draw behind the nav bar
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
            } else {
                View decor = getWindow().getDecorView();
                decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                    v.setPadding(i.left, i.top, i.right, 0);
                    bar.setPadding(0, 0, 0, i.bottom);
                    return WindowInsets.CONSUMED;
                }
                v.setPadding(insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), 0);
                bar.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            });
        } else {
            root.setFitsSystemWindows(true);
        }
        setContentView(root);
        web.requestFocus();
        web.loadUrl(HOME);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView button(LinearLayout row, String label, String description,
                            int size, View.OnClickListener action) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setContentDescription(description);
        t.setTextSize(size);
        t.setTextColor(0xFF0A84FF);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(action);
        row.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        return t;
    }

    private void updateButtons() {
        if (back == null) return;
        boolean canBack = popup != null || web.canGoBack();
        boolean canForward = popup == null && web.canGoForward();
        back.setEnabled(canBack);
        back.setAlpha(canBack ? 1f : 0.3f);
        forward.setEnabled(canForward);
        forward.setAlpha(canForward ? 1f : 0.3f);
    }

    private void goBack() {
        if (popup != null) closePopup();
        else if (web.canGoBack()) web.goBack();
    }

    private void load(String text) {
        if (text.isEmpty()) return;
        String url;
        if (text.startsWith("http://") || text.startsWith("https://")) {
            url = text;
        } else if (text.contains(".") && !text.contains(" ")) {
            url = "https://" + text;
        } else {
            url = "https://www.google.com/search?q=" + Uri.encode(text);
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(address.getWindowToken(), 0);
        address.clearFocus();
        web.requestFocus();
        closePopup();
        web.loadUrl(url);
    }

    private void closePopup() {
        if (popup == null) return;
        pages.removeView(popup);
        popup.destroy();
        popup = null;
        web.setVisibility(View.VISIBLE);
        address.setText(HOME.equals(web.getUrl()) ? "" : web.getUrl());
        updateButtons();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (popup != null) closePopup();
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
