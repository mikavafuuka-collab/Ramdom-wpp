package com.rw;
import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Ảnh chụm để phóng, kéo để căn; khung nhìn chính là khung hình nền. */
class Zoom extends View {
  Bitmap bmp;
  private final Matrix m = new Matrix();
  private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
  private final ScaleGestureDetector scale;
  private final GestureDetector drag;

  Zoom(Context c, Runnable tap) {
    super(c);
    scale = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
      public boolean onScale(ScaleGestureDetector d) {
        m.postScale(d.getScaleFactor(), d.getScaleFactor(), d.getFocusX(), d.getFocusY());
        invalidate(); return true;
      }
    });
    drag = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
      public boolean onDown(MotionEvent e) { return true; }
      public boolean onSingleTapUp(MotionEvent e) { tap.run(); return true; }
      public boolean onScroll(MotionEvent a, MotionEvent b, float x, float y) {
        m.postTranslate(-x, -y); invalidate(); return true;
      }
    });
  }
  void show(Bitmap b) { bmp = b; reset(); }
  void reset() {
    if (bmp == null || getWidth() == 0) { invalidate(); return; }
    float k = Math.max((float) getWidth() / bmp.getWidth(), (float) getHeight() / bmp.getHeight());
    m.setScale(k, k);
    m.postTranslate((getWidth() - bmp.getWidth() * k) / 2, (getHeight() - bmp.getHeight() * k) / 2);
    invalidate();
  }
  /** Vùng đang thấy, theo tỉ lệ 0..1 của ảnh. */
  RectF crop() {
    Matrix inv = new Matrix(); m.invert(inv);
    RectF r = new RectF(0, 0, getWidth(), getHeight()); inv.mapRect(r);
    if (!r.intersect(0, 0, bmp.getWidth(), bmp.getHeight())) r.set(0, 0, bmp.getWidth(), bmp.getHeight());
    return new RectF(r.left / bmp.getWidth(), r.top / bmp.getHeight(), r.right / bmp.getWidth(), r.bottom / bmp.getHeight());
  }
  @Override protected void onSizeChanged(int w, int h, int a, int b) { reset(); }
  @Override protected void onDraw(Canvas c) { if (bmp != null) c.drawBitmap(bmp, m, paint); }
  @Override public boolean onTouchEvent(MotionEvent e) {
    scale.onTouchEvent(e);
    if (!scale.isInProgress()) drag.onTouchEvent(e);
    return true;
  }
}
