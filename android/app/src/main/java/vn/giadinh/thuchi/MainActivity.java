package vn.giadinh.thuchi;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);   // localStorage để lưu dữ liệu thu chi
        s.setAllowFileAccess(true);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if ("file".equals(u.getScheme())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, u));
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "Chọn file sao lưu"), PICK_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        // Hỏi trang web trước: đóng bảng / về tab Nhập; nếu trang không xử lý thì thoát app
        web.evaluateJavascript("window.onAndroidBack ? window.onAndroidBack() : false", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }

    private boolean isNight() {
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** Máy có sinh trắc học (vân tay / khuôn mặt) đã đăng ký chưa. */
    @SuppressWarnings("deprecation")
    private boolean canBio() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                android.hardware.biometrics.BiometricManager bm =
                        getSystemService(android.hardware.biometrics.BiometricManager.class);
                return bm != null && bm.canAuthenticate(
                        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK)
                        == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
            }
            if (Build.VERSION.SDK_INT >= 28) {
                android.hardware.fingerprint.FingerprintManager fm =
                        (android.hardware.fingerprint.FingerprintManager) getSystemService(android.content.Context.FINGERPRINT_SERVICE);
                return fm != null && fm.isHardwareDetected() && fm.hasEnrolledFingerprints();
            }
        } catch (Throwable t) {
            // không hỗ trợ: dùng mã PIN
        }
        return false;
    }

    private void bioResult(boolean ok) {
        web.evaluateJavascript("window.onBio&&window.onBio(" + ok + ")", null);
    }

    private void bioAuth() {
        if (Build.VERSION.SDK_INT < 28) { bioResult(false); return; }
        bioAuth28();
    }

    @androidx.annotation.RequiresApi(28)
    private void bioAuth28() {
        try {
            final java.util.concurrent.Executor ex = getMainExecutor();
            android.hardware.biometrics.BiometricPrompt prompt = new android.hardware.biometrics.BiometricPrompt.Builder(this)
                    .setTitle("Mở khoá T-C- TonTon")
                    .setNegativeButton("Dùng mã PIN", ex, (d, w) -> bioResult(false))
                    .build();
            prompt.authenticate(new android.os.CancellationSignal(), ex,
                    new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r) {
                            bioResult(true);
                        }

                        @Override
                        public void onAuthenticationError(int code, CharSequence msg) {
                            bioResult(false);
                        }
                    });
        } catch (Throwable t) {
            bioResult(false);
        }
    }

    private void pushTheme() {
        web.evaluateJavascript("window.onSystemTheme&&window.onSystemTheme(" + isNight() + ")", null);
    }

    /** Điện thoại bật/tắt chế độ tối (hoặc đến giờ tự động đổi) khi app đang mở: báo cho trang web đổi giao diện ngay. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        pushTheme();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pushTheme();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PICK_FILE && fileCallback != null) {
            Uri[] result = (res == RESULT_OK && data != null && data.getData() != null)
                    ? new Uri[]{data.getData()} : null;
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }


    // ===== Cập nhật ứng dụng: kiểm tra bản mới trên GitHub Releases, tải về và mở trình cài đặt của Android =====
    private static final String LATEST_API = "https://api.github.com/repos/shjnhyewoo/thu-chi-gia-dinh/releases/latest";
    private static final String APK_PREFIX = "https://github.com/shjnhyewoo/thu-chi-gia-dinh/releases/download/";

    /** Gửi kết quả về trang web: window.onUpdate({state: ...}) */
    private void pushUpdate(JSONObject o) {
        final String js = "window.onUpdate&&window.onUpdate(" + o.toString() + ")";
        runOnUiThread(() -> web.evaluateJavascript(js, null));
    }

    private HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "ThuChiGiaDinh-App");
        c.setRequestProperty("Accept", "application/vnd.github+json");
        return c;
    }

    private void checkUpdateNow() {
        JSONObject out = new JSONObject();
        try {
            out.put("state", "info");
            HttpURLConnection c = open(LATEST_API);
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("Máy chủ trả về mã " + code);
            StringBuilder sb = new StringBuilder();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                sb.append(bo.toString("UTF-8"));
            }
            JSONObject j = new JSONObject(sb.toString());
            out.put("ok", true);
            out.put("tag", j.optString("tag_name"));
            out.put("notes", j.optString("body"));
            JSONArray assets = j.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) {
                        out.put("url", a.optString("browser_download_url"));
                        out.put("size", a.optLong("size"));
                        break;
                    }
                }
            }
        } catch (Exception e) {
            try {
                out.put("ok", false);
                out.put("error", String.valueOf(e.getMessage()));
            } catch (Exception ignored) { }
        }
        pushUpdate(out);
    }

    private void downloadAndInstall(String url) {
        JSONObject st = new JSONObject();
        try {
            File dir = new File(getCacheDir(), "update");
            dir.mkdirs();
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) f.delete();
            File apk = new File(dir, "ThuChiGiaDinh.apk");

            HttpURLConnection c = open(url);
            c.setRequestProperty("Accept", "application/octet-stream");
            if (c.getResponseCode() != 200) throw new Exception("Máy chủ trả về mã " + c.getResponseCode());
            long total = c.getContentLengthLong();
            long done = 0;
            int lastPct = -1;
            try (InputStream in = c.getInputStream(); FileOutputStream os = new FileOutputStream(apk)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    os.write(buf, 0, n);
                    done += n;
                    if (total > 0) {
                        int pct = (int) (done * 100 / total);
                        if (pct != lastPct) {
                            lastPct = pct;
                            pushUpdate(new JSONObject().put("state", "progress").put("pct", pct));
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw new Exception("File tải về bị thiếu, hãy thử lại");
            if (done < 100000) throw new Exception("File tải về không hợp lệ");

            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            runOnUiThread(() -> startActivity(i));
            pushUpdate(st.put("state", "installing"));
        } catch (Exception e) {
            try {
                pushUpdate(new JSONObject().put("state", "error").put("error", String.valueOf(e.getMessage())));
            } catch (Exception ignored) { }
        }
    }

    /** Cho trang web lưu file xuất (JSON/CSV) vào thư mục Tải xuống của điện thoại. */
    class Bridge {

        /** Điện thoại đang ở chế độ tối? (WebView với giao diện app sáng không tự báo đúng nên hỏi thẳng Android) */
        @JavascriptInterface
        public boolean isNight() {
            return MainActivity.this.isNight();
        }

        /** Máy có vân tay / khuôn mặt đã đăng ký để mở khoá app không? */
        @JavascriptInterface
        public boolean canBio() {
            return MainActivity.this.canBio();
        }

        /** Hiện hộp xác thực vân tay / khuôn mặt; kết quả trả về trang web qua window.onBio(true/false). */
        @JavascriptInterface
        public void bioAuth() {
            runOnUiThread(() -> MainActivity.this.bioAuth());
        }

        @JavascriptInterface
        public String version() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "";
            }
        }

        /** Đổi màu thanh trạng thái / thanh điều hướng theo màu nền của chủ đề (vd "#fdf5ec"). */
        @JavascriptInterface
        public void setBars(String hex) {
            try {
                final int color = android.graphics.Color.parseColor(hex);
                // Nền sáng -> icon tối; nền đậm -> icon trắng
                final boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.4;
                runOnUiThread(() -> {
                    getWindow().setStatusBarColor(color);
                    getWindow().setNavigationBarColor(color);
                    int f = web.getSystemUiVisibility();
                    int bits = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    web.setSystemUiVisibility(light ? (f | bits) : (f & ~bits));
                });
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void checkUpdate() {
            new Thread(MainActivity.this::checkUpdateNow).start();
        }

        @JavascriptInterface
        public void installUpdate(String url) {
            try {
                if (url == null || !url.startsWith(APK_PREFIX)) throw new Exception("Địa chỉ tải không hợp lệ");
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
                    // Lần đầu Android cần bạn cho phép app này cài ứng dụng
                    runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName()))));
                    pushUpdate(new JSONObject().put("state", "permission"));
                    return;
                }
                new Thread(() -> downloadAndInstall(url)).start();
            } catch (Exception e) {
                try {
                    pushUpdate(new JSONObject().put("state", "error").put("error", String.valueOf(e.getMessage())));
                } catch (Exception ignored) { }
            }
        }
        @JavascriptInterface
        public String saveFile(String name, String mime, String text) {
            try {
                byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    v.put(MediaStore.Downloads.MIME_TYPE, mime);
                    v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        os.write(bytes);
                    }
                    return "Đã lưu vào Tải xuống: " + name;
                } else {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    File f = new File(dir, name);
                    try (FileOutputStream os = new FileOutputStream(f)) {
                        os.write(bytes);
                    }
                    return "Đã lưu: " + f.getAbsolutePath();
                }
            } catch (Exception e) {
                return "Lỗi lưu file: " + e.getMessage();
            }
        }
    }
}
