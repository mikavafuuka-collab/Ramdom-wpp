package com.rw;
import android.app.*;
import android.app.WallpaperManager;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.ExifInterface;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.util.*;

public class Main extends Activity {
  private Zoom view;
  private long id = -1;
  private final Handler ui = new Handler(Looper.getMainLooper());

  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    view = new Zoom(this, () -> go(1));
    FrameLayout root = new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    root.addView(view);
    LinearLayout bars = new LinearLayout(this);
    bars.setOrientation(LinearLayout.VERTICAL);
    bars.setBackgroundColor(0x99000000);
    row(bars, new String[]{"◀ Lùi", "🎲 Đổi", "Tiến ▶", "♥ Thích"}, new Runnable[]{() -> go(-1), () -> go(1), () -> go(1), this::fav});
    row(bars, new String[]{"ℹ Thông tin", "🗑 Xóa", "⟲ Căn lại", "🖼 Đặt nền"}, new Runnable[]{this::info, this::delete, () -> view.reset(), this::wallpaper});
    root.addView(bars, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    bars.setOnApplyWindowInsetsListener((v, in) -> { v.setPadding(0, 0, 0, in.getSystemWindowInsetBottom()); return in; });
    setContentView(root);
    view.show(cover());
    boolean v13 = Build.VERSION.SDK_INT >= 33;
    requestPermissions(new String[]{v13 ? "android.permission.READ_MEDIA_IMAGES" : "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.ACCESS_MEDIA_LOCATION"}, 1);
  }
  private void row(LinearLayout parent, String[] names, Runnable[] acts) {
    LinearLayout l = new LinearLayout(this);
    for (int i = 0; i < names.length; i++) {
      Button x = new Button(this, null, android.R.attr.borderlessButtonStyle);
      x.setText(names[i]); x.setTextColor(Color.WHITE); x.setAllCaps(false);
      Runnable r = acts[i];
      x.setOnClickListener(v -> r.run());
      l.addView(x, new LinearLayout.LayoutParams(0, -2, 1));
    }
    parent.addView(l);
  }
  @Override protected void onResume() { super.onResume(); if (id >= 0) go(0); }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) {}
  private Bitmap cover() {
    BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false;
    return BitmapFactory.decodeResource(getResources(), R.drawable.cover, o);
  }

  private void go(int dir) {
    Context c = getApplicationContext();
    Core.IO.execute(() -> {
      try {
        long n = Core.move(c, dir);
        if (n < 0) { ui.post(() -> { id = -1; view.show(cover()); toast("Không có ảnh hoặc chưa cấp quyền"); }); return; }
        if (dir == 0 && n == id) return;
        Bitmap bm = Core.load(c, n, 4096);
        ui.post(() -> { id = n; view.show(bm); });
        Widget.refresh(c, n);
      } catch (Exception | OutOfMemoryError e) { ui.post(() -> toast("Không mở được ảnh")); }
    });
  }
  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
  private void fav() {
    long n = id; if (n < 0) return;
    Core.IO.execute(() -> { String s = Core.favorite(getApplicationContext(), n); ui.post(() -> toast(s)); });
  }
  private void info() {
    if (id < 0) return;
    StringBuilder s = new StringBuilder();
    String[] cols = {"_display_name", "relative_path", "_size", "width", "height", "mime_type", "datetaken"};
    String[] names = {"Tên", "Thư mục", "Dung lượng (byte)", "Rộng", "Cao", "Loại", "Ngày chụp"};
    try (Cursor q = getContentResolver().query(Core.uri(id), cols, null, null, null)) {
      if (q != null && q.moveToFirst()) for (int i = 0; i < cols.length; i++) {
        String v = q.getString(i);
        if (v == null) continue;
        if (i == 6) v = new Date(Long.parseLong(v)).toString();
        s.append(names[i]).append(": ").append(v).append('\n');
      }
    }
    try (InputStream in = Core.open(this, id)) {
      ExifInterface x = new ExifInterface(in);
      for (String t : new String[]{"Make", "Model", "FNumber", "ExposureTime", "ISOSpeedRatings", "GPSLatitude", "GPSLongitude"})
        if (x.getAttribute(t) != null) s.append(t).append(": ").append(x.getAttribute(t)).append('\n');
    } catch (Exception ignored) {}
    new AlertDialog.Builder(this).setTitle("Thông tin ảnh").setMessage(s).setPositiveButton("Đóng", null).show();
  }
  private void delete() {
    if (id < 0) return;
    try {
      if (Build.VERSION.SDK_INT >= 30) {
        startIntentSenderForResult(MediaStore.createDeleteRequest(getContentResolver(),
            Collections.singletonList(Core.uri(id))).getIntentSender(), 2, null, 0, 0, 0);
      } else new AlertDialog.Builder(this).setMessage("Xóa ảnh này?").setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa", (d, w) -> deleteOld()).show();
    } catch (Exception e) { toast("Không xóa được"); }
  }
  private void deleteOld() {
    try { getContentResolver().delete(Core.uri(id), null, null); id = -1; go(0); }
    catch (RecoverableSecurityException e) {
      try { startIntentSenderForResult(e.getUserAction().getActionIntent().getIntentSender(), 3, null, 0, 0, 0); }
      catch (Exception x) { toast("Không xóa được"); }
    }
  }
  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (res != RESULT_OK) return;
    if (req == 3) deleteOld(); else { id = -1; go(0); }
  }
  private void wallpaper() {
    if (view.bmp == null) return;
    long n = id; RectF f = view.crop();
    new AlertDialog.Builder(this).setTitle("Đặt làm hình nền")
        .setItems(new String[]{"Màn hình chính", "Màn hình khóa", "Cả hai"}, (d, i) -> {
          int flags = i == 0 ? WallpaperManager.FLAG_SYSTEM : i == 1 ? WallpaperManager.FLAG_LOCK
              : WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
          Core.IO.execute(() -> apply(n, f, flags));
        }).show();
  }
  private void apply(long n, RectF f, int flags) {
    String msg = "Đã đặt hình nền";
    try {
      WallpaperManager wm = WallpaperManager.getInstance(this);
      if (n < 0) {
        Bitmap c = cover();
        wm.setBitmap(c, rect(f, c.getWidth(), c.getHeight()), true, flags);
        ui.post(() -> toast("Đã đặt hình nền"));
        return;
      }
      int turn; String mime = getContentResolver().getType(Core.uri(n));
      try (InputStream in = Core.open(this, n)) { turn = new ExifInterface(in).getAttributeInt("Orientation", 1); }
      BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
      try (InputStream in = Core.open(this, n)) { BitmapFactory.decodeStream(in, null, o); }
      if (turn <= 1 && ("image/jpeg".equals(mime) || "image/png".equals(mime))) {
        // Đưa thẳng file gốc cho hệ thống: không nén lại, không thu nhỏ
        try (InputStream in = Core.open(this, n)) { wm.setStream(in, rect(f, o.outWidth, o.outHeight), true, flags); }
      } else {
        Bitmap full = Core.load(this, n, Integer.MAX_VALUE);
        wm.setBitmap(full, rect(f, full.getWidth(), full.getHeight()), true, flags);
      }
    } catch (Exception | OutOfMemoryError e) { msg = "Không đặt được hình nền"; }
    String s = msg; ui.post(() -> toast(s));
  }
  private static Rect rect(RectF f, int w, int h) {
    return new Rect((int) (f.left * w), (int) (f.top * h), (int) (f.right * w), (int) (f.bottom * h));
  }
}
