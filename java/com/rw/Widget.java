package com.rw;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public class Widget extends AppWidgetProvider {
  @Override public void onReceive(Context context, Intent i) {
    String a = i.getAction();
    Context c = context.getApplicationContext();
    PendingResult done = goAsync();
    Core.IO.execute(() -> {
      try {
        long id = Core.move(c, "next".equals(a) ? 1 : "prev".equals(a) ? -1 : 0);
        if ("fav".equals(a) && id >= 0) {
          String s = Core.favorite(c, id);
          new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> android.widget.Toast.makeText(c, s, 0).show());
        } else refresh(c, id);
      } catch (Exception e) { android.util.Log.e("rw", "widget", e); }
      finally { done.finish(); }
    });
  }
  static void refresh(Context c, long id) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    ComponentName n = new ComponentName(c, Widget.class);
    if (m.getAppWidgetIds(n).length == 0) return;
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    try { if (id >= 0) v.setImageViewBitmap(R.id.img, Core.load(c, id, 800)); }
    catch (Exception e) { android.util.Log.e("rw", "load", e); }
    int[] btn = {R.id.img, R.id.prev, R.id.next, R.id.fav};
    String[] act = {"next", "prev", "next", "fav"};
    for (int k = 0; k < btn.length; k++)
      v.setOnClickPendingIntent(btn[k], PendingIntent.getBroadcast(c, k, new Intent(c, Widget.class).setAction(act[k]), PendingIntent.FLAG_IMMUTABLE));
    v.setOnClickPendingIntent(R.id.open, PendingIntent.getActivity(c, 9, new Intent(c, Main.class), PendingIntent.FLAG_IMMUTABLE));
    m.updateAppWidget(n, v);
  }
}
