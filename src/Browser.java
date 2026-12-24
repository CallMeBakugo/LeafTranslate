package io.github.callmebakugo.leaftranslate;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.webkit.*;
import android.widget.EditText;

import java.io.ByteArrayInputStream;
import java.util.Collections;

/** One site session. No native JavaScript bridge or external navigation. */
final class Browser extends WebView {
    private final MainActivity screen;
    private AlertDialog jsDialog;
    private boolean failed;

    @SuppressLint("SetJavaScriptEnabled")
    Browser(MainActivity owner) {
        super(owner);
        screen = owner;
        setSaveEnabled(false);
        setSaveFromParentEnabled(false);
        setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setImportantForContentCapture(IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        WebView.setWebContentsDebuggingEnabled(false);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(this, false);

        WebSettings s = getSettings();
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setGeolocationEnabled(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(true); // New windows require onCreateWindow, denied by default.
        s.setSafeBrowsingEnabled(true);
        s.setDomStorageEnabled(true);
        s.setJavaScriptEnabled(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setDisabledActionModeMenuItems(WebSettings.MENU_ITEM_WEB_SEARCH
                | WebSettings.MENU_ITEM_PROCESS_TEXT | WebSettings.MENU_ITEM_SHARE);

        ServiceWorkerController workers = ServiceWorkerController.getInstance();
        workers.getServiceWorkerWebSettings().setAllowFileAccess(false);
        workers.getServiceWorkerWebSettings().setAllowContentAccess(false);
        workers.setServiceWorkerClient(new ServiceWorkerClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                return filter(request);
            }
        });
        setWebViewClient(new Navigation());
        setWebChromeClient(new Chrome());
        setDownloadListener((url, agent, disposition, mime, length) ->
                screen.message("Downloads are disabled. Copy the text if available."));
    }

    @Override public InputConnection onCreateInputConnection(EditorInfo info) {
        InputConnection connection = super.onCreateInputConnection(info);
        info.imeOptions |= EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        return connection;
    }

    static String page(String url) {
        if (url == null) return null;
        Uri location = Uri.parse(url);
        return Policy.host(location.getScheme(), location.getEncodedAuthority(), true);
    }

    boolean isTranslator() {
        return !failed && Policy.TRANSLATE.equals(page(getUrl()));
    }

    private static boolean permitted(Uri uri, boolean main) {
        if (!main && ("data".equals(uri.getScheme()) || "about:blank".equals(uri.toString())))
            return true;
        return Policy.host(uri.getScheme(), uri.getEncodedAuthority(), main) != null
                && !Policy.report(uri.getPath());
    }

    private static WebResourceResponse filter(WebResourceRequest request) {
        if (permitted(request.getUrl(), request.isForMainFrame())) return null;
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked",
                Collections.singletonMap("Cache-Control", "no-store"), new ByteArrayInputStream(new byte[0]));
    }

    private void fail(String reason) {
        failed = true;
        stopLoading();
        screen.failure(reason);
    }

    private final class Navigation extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (permitted(request.getUrl(), request.isForMainFrame())) return false;
            if (request.isForMainFrame()) screen.message("This link is outside Leaf Translate.");
            return true;
        }

        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return filter(request);
        }

        @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
            screen.cancelFile();
            String host = page(url);
            if (host == null) {
                fail("This page is outside Leaf Translate.");
                return;
            }
            failed = false;
            screen.loading(host);
        }

        @Override public void onPageCommitVisible(WebView view, String url) {
            if (failed) return;
            String host = page(url);
            if (host == null) fail("This page is outside Leaf Translate.");
            else screen.ready(host);
        }

        @Override public void onPageFinished(WebView view, String url) {
            if (!failed && page(url) != null && url.equals(getUrl())) screen.ready(page(url));
        }

        @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame() && !failed)
                fail("Couldn’t reach Proton. Check your connection and try again.");
        }

        @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse error) {
            if (request.isForMainFrame() && !failed)
                fail("Proton returned an error (" + error.getStatusCode() + "). Try again later.");
        }

        @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            handler.cancel();
            if (error.getUrl() != null && error.getUrl().equals(getUrl()))
                fail("The secure connection could not be verified. Check the date and network.");
        }

        @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            screen.rendererLost();
            return true;
        }
    }

    @Override public void destroy() {
        if (jsDialog != null) jsDialog.dismiss();
        super.destroy();
    }

    private final class Chrome extends WebChromeClient {
        // WebView's default JavaScript dialogs do not inherit the activity's secure flag.
        private boolean showSecure(String url, AlertDialog.Builder builder, Runnable cancel) {
            if (screen.isFinishing() || screen.isDestroyed()) {
                cancel.run();
                return true;
            }
            String host = page(url);
            AlertDialog dialog = builder.setTitle(host == null ? "Web page" : host)
                    .setOnCancelListener(d -> cancel.run()).create();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            jsDialog = dialog;
            dialog.setOnDismissListener(d -> { if (jsDialog == dialog) jsDialog = null; });
            dialog.show();
            return true;
        }

        @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
            return showSecure(url, new AlertDialog.Builder(screen).setMessage(message)
                    .setPositiveButton(android.R.string.ok, (d, which) -> result.confirm()), result::confirm);
        }

        @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
            return showSecure(url, new AlertDialog.Builder(screen).setMessage(message)
                    .setPositiveButton(android.R.string.ok, (d, which) -> result.confirm())
                    .setNegativeButton(android.R.string.cancel, (d, which) -> result.cancel()), result::cancel);
        }

        @Override public boolean onJsPrompt(WebView view, String url, String message,
                                            String defaultValue, JsPromptResult result) {
            EditText input = new EditText(screen);
            input.setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO);
            input.setImportantForContentCapture(IMPORTANT_FOR_CONTENT_CAPTURE_NO);
            input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            input.setText(defaultValue);
            return showSecure(url, new AlertDialog.Builder(screen).setMessage(message).setView(input)
                    .setPositiveButton(android.R.string.ok, (d, which) -> result.confirm(input.getText().toString()))
                    .setNegativeButton(android.R.string.cancel, (d, which) -> result.cancel()), result::cancel);
        }

        @Override public boolean onJsBeforeUnload(WebView view, String url, String message, JsResult result) {
            return showSecure(url, new AlertDialog.Builder(screen).setMessage("Leave this page? Changes may be lost.")
                    .setPositiveButton("Leave", (d, which) -> result.confirm())
                    .setNegativeButton("Stay", (d, which) -> result.cancel()), result::cancel);
        }

        @Override public boolean onConsoleMessage(ConsoleMessage message) {
            return true; // Do not forward site messages to Android logs.
        }

        @Override public void onPermissionRequest(PermissionRequest request) {
            request.deny();
            screen.message("Site permissions are off. Use your keyboard for dictation.");
        }

        @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                                    FileChooserParams params) {
            if (!isTranslator() || !hasWindowFocus() || params.isCaptureEnabled()
                    || (params.getMode() != FileChooserParams.MODE_OPEN
                    && params.getMode() != FileChooserParams.MODE_OPEN_MULTIPLE)) return false;
            return screen.pickFile(callback, params.getAcceptTypes());
        }
    }
}
