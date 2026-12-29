package com.rw;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore.Images.Media;
import java.io.*;
import java.util.concurrent.*;

final class Core {
  static { System.loadLibrary("rw"); }
  static final String FAV = "Pictures/RandomWallpaperFavorites/";
  static final ExecutorService IO = Executors.newSingleThreadExecutor();
  static native long[] step(long[] state, long[] ids, int dir, long seed);

  static Uri uri(long id) { return ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, id); }

  static long[] ids(Context c) {
    try (Cursor q = c.getContentResolver().query(Media.EXTERNAL_CONTENT_URI, new String[]{Media._ID},
        Media.RELATIVE_PATH + " IS NULL OR " + Media.RELATIVE_PATH + "!=?", new String[]{FAV}, null)) {
      long[] a = new long[q == null ? 0 : q.getCount()];
      for (int i = 0; i < a.length && q.moveToNext(); i++) a[i] = q.getLong(0);
      return a;
    } catch (SecurityException e) { return new long[0]; }
  }

  /** Trả về id ảnh hiện tại, -1 nếu không có ảnh. */
  static long move(Context c, int dir) {
    SharedPreferences p = c.getSharedPreferences("s", 0);
    String[] t = p.getString("h", "0").split(",");
    long[] s = new long[t.length];
    for (int i = 0; i < t.length; i++) s[i] = Long.parseLong(t[i]);
    long[] all = ids(c);
    if (all.length == 0) return -1;
    long[] n = step(s, all, dir, System.nanoTime());
    StringBuilder b = new StringBuilder();
    for (long v : n) b.append(v).append(',');
    p.edit().putString("h", b.toString()).apply();
    return n[(int) n[0] + 1];
  }

  static Bitmap load(Context c, long id, int max) throws IOException {
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), uri(id)), (d, info, src) -> {
      int w = info.getSize().getWidth(), h = info.getSize().getHeight();
      float k = Math.min(1f, (float) max / Math.max(w, h));
      d.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
      d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
    });
  }

  static InputStream open(Context c, long id) throws IOException {
    Uri u = uri(id);
    if (c.checkSelfPermission("android.permission.ACCESS_MEDIA_LOCATION") == 0) u = android.provider.MediaStore.setRequireOriginal(u);
    return c.getContentResolver().openInputStream(u);
  }

  /** Sao chép nguyên byte vào một thư mục cố định; không tạo bản trùng. */
  static String favorite(Context c, long id) {
    ContentResolver r = c.getContentResolver();
    Uri out = null;
    try {
      String name, mime, size;
      try (Cursor q = r.query(uri(id), new String[]{Media.DISPLAY_NAME, Media.MIME_TYPE, Media.SIZE}, null, null, null)) {
        if (q == null || !q.moveToFirst()) return "Không tìm thấy ảnh";
        name = q.getString(0); mime = q.getString(1); size = q.getString(2);
      }
      String fav = id + "_" + name;
      try (Cursor q = r.query(Media.EXTERNAL_CONTENT_URI, new String[]{Media._ID},
          Media.RELATIVE_PATH + "=? AND " + Media.DISPLAY_NAME + "=? AND " + Media.SIZE + "=?", new String[]{FAV, fav, size}, null)) {
        if (q != null && q.getCount() > 0) return "Đã có trong yêu thích";
      }
      ContentValues v = new ContentValues();
      v.put(Media.DISPLAY_NAME, fav); v.put(Media.MIME_TYPE, mime);
      v.put(Media.RELATIVE_PATH, FAV); v.put(Media.IS_PENDING, 1);
      out = r.insert(Media.EXTERNAL_CONTENT_URI, v);
      try (InputStream in = open(c, id); OutputStream o = r.openOutputStream(out)) {
        byte[] b = new byte[1 << 16];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
      }
      v.clear(); v.put(Media.IS_PENDING, 0);
      r.update(out, v, null, null);
      return "♥ Đã thêm vào yêu thích";
    } catch (Exception e) {
      if (out != null) r.delete(out, null, null);
      return "Lỗi: " + e.getMessage();
    }
  }
}
