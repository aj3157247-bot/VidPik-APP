package dev.pages.vidpik;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String HOST = "vidpik.pages.dev";
    private static final String HOME = "https://" + HOST + "/";

    private FrameLayout root;
    private WebView web;
    private View fullView;
    private WebChromeClient chrome;
    private WebChromeClient.CustomViewCallback fullCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web);
        setContentView(root);
        getWindow().setStatusBarColor(0xFFF4F4FC);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUserAgentString(s.getUserAgentString() + " VidPikApp/1.0");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                if (!req.isForMainFrame()) return false;
                Uri u = req.getUrl();
                if (HOST.equals(u.getHost()) && "/__library".equals(u.getPath())) {
                    startActivity(new Intent(MainActivity.this, VideoListActivity.class));
                    return true;
                }
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
                openOutside(u);
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                // Adds "my videos" to the site's own bottom bar, only inside the app.
                v.evaluateJavascript("(function(){var n=document.querySelector('.bottom-nav');"
                    + "if(!n||document.getElementById('vpLib'))return;var b=document.createElement('button');"
                    + "b.id='vpLib';b.type='button';b.className='nav-button';"
                    + "b.innerHTML='<span class=nav-icon>▦</span><span>ویدیوهای من</span>';"
                    + "b.onclick=function(){location.href='/__library'};n.insertBefore(b,n.lastElementChild);"
                    + "n.style.setProperty('grid-template-columns','repeat(5,1fr)','important')})()", null);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) {
                    v.loadDataWithBaseURL(HOME,
                        "<meta name=viewport content='width=device-width'><body dir=rtl style='text-align:center;padding:60px;font-family:sans-serif'>"
                        + "<p>اتصال برقرار نشد.</p><a href='" + HOME + "'>تلاش دوباره</a>",
                        "text/html", "utf-8", null);
                }
            }
        });

        chrome = new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                fullView = view;
                fullCallback = cb;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }

            @Override
            public void onHideCustomView() {
                if (fullView == null) return;
                root.removeView(fullView);
                fullView = null;
                web.setVisibility(View.VISIBLE);
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
                fullCallback.onCustomViewHidden();
            }
        };
        web.setWebChromeClient(chrome);

        web.setDownloadListener((url, agent, disposition, mime, length) -> download(url, agent, disposition, mime));

        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }

    private void download(String url, String agent, String disposition, String mime) {
        if (!url.startsWith("http")) {
            Toast.makeText(this, "این فایل از داخل اپ قابل ذخیره نیست.", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
            Toast.makeText(this, "بعد از دادن اجازه، دوباره دانلود را بزن.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            String name = fileName(url, disposition, mime);
            // Aparat files are fetched straight from their CDN, not through the site's proxy.
            String direct = aparatSource(url);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(direct != null ? direct : url));
            if (direct != null) r.addRequestHeader("Referer", "https://www.aparat.com/");
            r.addRequestHeader("User-Agent", agent);
            String cookie = CookieManager.getInstance().getCookie(direct != null ? direct : url);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
            Toast.makeText(this, "دانلود شروع شد.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            openOutside(Uri.parse(url));
        }
    }

    private static String aparatSource(String url) {
        Uri u = Uri.parse(url);
        if (!HOST.equals(u.getHost()) || !"/api/download".equals(u.getPath())) return null;
        String src = u.getQueryParameter("url");
        if (src == null) return null;
        Uri s = Uri.parse(src);
        String h = s.getHost();
        if (!"https".equals(s.getScheme()) || h == null) return null;
        boolean aparat = h.equals("aparat.com") || h.endsWith(".aparat.com")
                || h.equals("aparat.ir") || h.endsWith(".aparat.ir");
        return aparat ? src : null;
    }

    // URLUtil ignores filename*=UTF-8'' so Persian titles would be lost without this.
    private static String fileName(String url, String disposition, String mime) {
        if (disposition != null) {
            Matcher m = Pattern.compile("filename\\*\\s*=\\s*UTF-8''([^;]+)", Pattern.CASE_INSENSITIVE).matcher(disposition);
            if (m.find()) {
                String name = Uri.decode(m.group(1).trim()).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
                int dot = name.lastIndexOf('.');
                String ext = dot > 0 ? name.substring(dot) : ".mp4";
                if (dot > 0) name = name.substring(0, dot);
                // Android limits file names to 255 bytes; Persian letters take 2 bytes each.
                if (name.length() > 100) name = name.substring(0, 100);
                if (!name.isEmpty()) return name + ext;
            }
        }
        return URLUtil.guessFileName(url, disposition, mime);
    }

    private void openOutside(Uri u) {
        try {
            Intent i = "intent".equals(u.getScheme())
                    ? Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME)
                    : new Intent(Intent.ACTION_VIEW, u);
            if ("intent".equals(u.getScheme())) {
                if (!DownloadManager.ACTION_VIEW_DOWNLOADS.equals(i.getAction())
                        && !Intent.ACTION_VIEW.equals(i.getAction())) return;
                i.setComponent(null);
                i.setSelector(null);
            }
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "برنامه‌ای برای باز کردن این لینک پیدا نشد.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (fullView != null) chrome.onHideCustomView();
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }
}
