package io.github.callmebakugo.leaftranslate;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.widget.*;

import java.util.Locale;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

public final class MainActivity extends Activity {
    private static final int FILE = 71;
    private static final String[] IMAGES = {"image/jpeg", "image/png", "image/webp"};
    private static final String[] DOCUMENTS = {"application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"};

    private Browser browser;
    private Readback speech;
    private TextView origin, status;
    private FrameLayout frame;
    private LinearLayout cover;
    private Button retry;
    private ValueCallback<Uri[]> pending;
    private String[] accepted;

    @SuppressWarnings("deprecation") // setDecorFitsSystemWindows still needed on Android 11–14.
    @Override public void onCreate(Bundle unused) {
        super.onCreate(unused);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (Build.VERSION.SDK_INT < 35) getWindow().setDecorFitsSystemWindows(false);
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(false);
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.ink));
        root.setOnApplyWindowInsetsListener((view, window) -> {
            Insets edges = window.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom);
            return WindowInsets.CONSUMED;
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.mark);
        bar.addView(mark, dp(48), dp(48));
        origin = text(14, 0xffedf3fb);
        origin.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        origin.setTextDirection(View.TEXT_DIRECTION_LTR);
        origin.setSingleLine();
        origin.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(origin, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        ImageButton speaker = action(R.drawable.speak, "Read translation aloud", v -> speech.tap());
        speech = new Readback(this, speaker);
        bar.addView(speaker, dp(48), dp(48));
        bar.addView(action(R.drawable.refresh, "Reload", v -> {
            if (browser == null || cover.isShown() || Browser.page(browser.getUrl()) == null) home();
            else browser.reload();
        }), dp(48), dp(48));
        bar.addView(action(R.drawable.more, "Leaf Translate options", this::menu), dp(48), dp(48));
        root.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setPadding(dp(30), 0, dp(30), 0);
        cover.setBackgroundColor(getColor(R.color.ink));
        cover.setClickable(true);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.mark);
        cover.addView(logo, dp(112), dp(112));
        status = text(17, 0xffedf3fb);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        cover.addView(status, MATCH_PARENT, WRAP_CONTENT);
        retry = new Button(this);
        retry.setText("Open Translate");
        retry.setAllCaps(false);
        retry.setTextColor(0xff79e8c6);
        retry.setBackgroundResource(android.R.drawable.list_selector_background);
        retry.setOnClickListener(v -> home());
        cover.addView(retry, WRAP_CONTENT, WRAP_CONTENT);
        frame.addView(cover, MATCH_PARENT, MATCH_PARENT);
        setContentView(root);
        home();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(int sp, int color) {
        TextView view = new TextView(this);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private ImageButton action(int icon, String label, View.OnClickListener listener) {
        ImageButton action = new ImageButton(this);
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        action.setBackgroundResource(ripple.resourceId);
        action.setImageResource(icon);
        action.setContentDescription(label);
        action.setTooltipText(label);
        action.setOnClickListener(listener);
        return action;
    }

    private void home() {
        if (browser == null) {
            browser = new Browser(this);
            frame.addView(browser, 0, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        }
        loading(Policy.TRANSLATE);
        browser.loadUrl(Policy.HOME);
    }

    Browser translator() {
        return browser != null && browser.isTranslator() && cover.getVisibility() == View.GONE
                && !isFinishing() && !isDestroyed() ? browser : null;
    }

    void loading(String host) {
        speech.close();
        origin.setText(host);
        status.setText("Connecting to Proton…");
        retry.setVisibility(View.GONE);
        cover.setVisibility(View.VISIBLE);
    }

    void ready(String host) {
        origin.setText(host);
        cover.setVisibility(View.GONE);
    }

    void failure(String reason) {
        speech.close();
        origin.setText("Leaf Translate");
        status.setText(reason);
        retry.setVisibility(View.VISIBLE);
        cover.setVisibility(View.VISIBLE);
    }

    void message(String label) {
        Toast.makeText(this, label, Toast.LENGTH_SHORT).show();
    }

    private void menu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Auto-read translations").setCheckable(true)
                .setChecked(speech.isAutomatic()).setOnMenuItemClickListener(item -> {
                    speech.toggleAutomatic();
                    return true;
                });
        menu.getMenu().add("Return to Translate").setOnMenuItemClickListener(item -> {
            home();
            return true;
        });
        menu.getMenu().add("Privacy & session").setOnMenuItemClickListener(item -> {
            new AlertDialog.Builder(this).setTitle("Leaf Translate 1.0.0")
                .setMessage("Unofficial app for Proton Translate. Proton runs the live site and processes translations online.\n\n"
                    + "Your sign-in and site storage stay separate from the browser. This app blocks known reporting paths and third-party cookies. Only choose a file you want to share with Proton.\n\n"
                    + "Use your keyboard for dictation. With your consent, readback sends translated text to the speech engine Android selects. Android may fall back to another engine if your preferred one is unavailable. "
                    + "Screenshots, microphone access, and downloads are disabled. To revoke a session, sign out on Proton before erasing this app’s data.")
                .setPositiveButton("Done", null).show();
            return true;
        });
        menu.getMenu().add("Erase app data…").setOnMenuItemClickListener(item -> {
            new AlertDialog.Builder(this).setTitle("Erase app data?")
                .setMessage("This closes Leaf Translate and removes its cookies, local sign-in, drafts and site data. Your Proton account and browser are unaffected.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Erase", (dialog, which) -> {
                    if (!getSystemService(ActivityManager.class).clearApplicationUserData())
                        message("Couldn’t erase data. Use Android settings to clear storage.");
                }).show();
            return true;
        });
        menu.show();
    }

    // Launch only the OS document picker. Never grant persistent access, accept a path or trust
    // a picker intent supplied by the website. Only one selected item is returned.
    boolean pickFile(ValueCallback<Uri[]> callback, String[] types) {
        if (pending != null) return false;
        String hints = types == null ? "" : String.join(",", types).toLowerCase(Locale.ROOT);
        boolean photo = hints.contains("image/") || hints.contains(".jpg") || hints.contains(".png");
        accepted = photo ? IMAGES : DOCUMENTS;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(photo ? "image/*" : "*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, accepted);
        ResolveInfo picker = getPackageManager().resolveActivity(intent,
                PackageManager.MATCH_SYSTEM_ONLY | PackageManager.MATCH_DEFAULT_ONLY);
        if (picker == null) {
            message("Android’s document picker is unavailable.");
            return false;
        }
        intent.setClassName(picker.activityInfo.packageName, picker.activityInfo.name);
        pending = callback;
        try {
            startActivityForResult(intent, FILE);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            pending = null;
            message("Couldn’t open Android’s document picker.");
            return false;
        }
    }

    private boolean validSelection(Uri uri) {
        if (uri == null || !"content".equals(uri.getScheme()) || uri.getAuthority() == null
                || uri.getUserInfo() != null || browser == null || !browser.isTranslator()) return false;
        try {
            if (!DocumentsContract.isDocumentUri(this, uri) || checkUriPermission(uri, Process.myPid(),
                    Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED)
                return false;
            String actual = getContentResolver().getType(uri);
            for (String mime : accepted) if (mime.equals(actual)) return true;
        } catch (RuntimeException ignored) {
            // Missing provider or revoked permission. Do not log the chosen document URI.
        }
        return false;
    }

    @Override protected void onActivityResult(int request, int code, Intent result) {
        super.onActivityResult(request, code, result);
        if (request != FILE || pending == null) return;
        ValueCallback<Uri[]> callback = pending;
        pending = null;
        Uri uri = code == RESULT_OK && result != null ? result.getData() : null;
        boolean ok = validSelection(uri);
        if (uri != null && !ok) message("Choose a supported image or document.");
        callback.onReceiveValue(ok ? new Uri[]{uri} : null);
    }

    void cancelFile() {
        ValueCallback<Uri[]> callback = pending;
        pending = null;
        if (callback != null) callback.onReceiveValue(null);
    }

    private void back() {
        if (browser != null && browser.canGoBack()) browser.goBack();
        else finish();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { back(); }

    @Override protected void onPause() {
        speech.close();
        if (browser != null) {
            browser.onPause();
            browser.pauseTimers();
            CookieManager.getInstance().flush();
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (browser != null) {
            browser.resumeTimers();
            browser.onResume();
        }
    }

    void rendererLost() {
        pending = null;
        dispose();
        failure("The web page stopped. Reopen Translate to continue.");
    }

    private void dispose() {
        if (browser == null) return;
        frame.removeView(browser);
        browser.destroy();
        browser = null;
    }

    @Override protected void onDestroy() {
        speech.close();
        cancelFile();
        dispose();
        super.onDestroy();
    }
}
