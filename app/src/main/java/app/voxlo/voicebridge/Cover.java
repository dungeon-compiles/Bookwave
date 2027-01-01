package app.voxlo.voicebridge;

import android.graphics.*;
import android.graphics.drawable.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

final class Cover extends ImageView {
  private static final LruCache<String, Bitmap> cache =
      new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        protected int sizeOf(String k, Bitmap v) {
          return v.getAllocationByteCount();
        }
      };
  private final Home home;
  private final String address;
  private boolean started;
  private Future<?> task;
  private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final String letter;
  private boolean loaded;

  Cover(Home h, Catalog.Book book) {
    super(h);
    home = h;
    address = h.p.getBoolean("art", true) ? book.artwork() : null;
    setScaleType(ScaleType.CENTER_CROP);
    int[] colors = {0xff394e7a, 0xff00665e, 0xff774363, 0xff7a5238, 0xff494277};
    setBackground(h.pill(colors[Math.floorMod(book.title.hashCode(), colors.length)], 6));
    setClipToOutline(true);
    label.setColor(Color.WHITE);
    label.setTextAlign(Paint.Align.CENTER);
    label.setTypeface(Typeface.SERIF);
    letter =
        book.title.isEmpty() ? "♪" : book.title.substring(0, book.title.offsetByCodePoints(0, 1));
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  @Override
  protected void onMeasure(int width, int height) {
    int size = MeasureSpec.getSize(width);
    setMeasuredDimension(size, size);
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldW, int oldH) {
    super.onSizeChanged(w, h, oldW, oldH);
    ((GradientDrawable) getBackground()).setCornerRadius(w * .12f);
    invalidateOutline();
  }

  @Override
  protected void onDraw(Canvas c) {
    if (!loaded) {
      label.setTextSize(getWidth() * .47f);
      c.drawText(
          letter, getWidth() / 2f, (getHeight() - label.ascent() - label.descent()) / 2f, label);
      if (!started && address != null) {
        started = true;
        postDelayed(this::load, 90);
      }
    }
    super.onDraw(c);
  }

  private void load() {
    if (!isAttachedToWindow() || home.artPool.isShutdown() || !home.p.getBoolean("art", true))
      return;
    Bitmap hit = cache.get(address);
    if (hit != null) {
      loaded = true;
      setImageBitmap(hit);
      return;
    }
    task =
        home.artPool.submit(
            () -> {
              try {
                if (Thread.currentThread().isInterrupted() || !home.p.getBoolean("art", true))
                  return;
                Bitmap bmp = cache.get(address);
                if (bmp == null) bmp = fetch(address);
                if (bmp == null) return;
                cache.put(address, bmp);
                Bitmap result = bmp;
                home.runOnUiThread(
                    () -> {
                      if (!isAttachedToWindow() || !home.p.getBoolean("art", true)) return;
                      loaded = true;
                      setImageBitmap(result);
                      setAlpha(.4f);
                      animate().alpha(1f).setDuration(200).start();
                    });
              } catch (Exception unavailable) {
                /* Keep the local monogram. */
              }
            });
  }

  @Override
  protected void onDetachedFromWindow() {
    if (task != null) task.cancel(true);
    started = false;
    super.onDetachedFromWindow();
  }

  static Bitmap fetch(String url) throws Exception {
    HttpURLConnection h = Catalog.open(url, 0, null);
    try (InputStream in = h.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      if (h.getContentLengthLong() > 1500000) return null;
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) != -1) {
        if (out.size() + n > 1500000 || Thread.currentThread().isInterrupted()) return null;
        out.write(buf, 0, n);
      }
      byte[] raw = out.toByteArray();
      BitmapFactory.Options opt = new BitmapFactory.Options();
      opt.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(raw, 0, raw.length, opt);
      int side = Math.max(opt.outWidth, opt.outHeight);
      if (side > 6000 || Math.min(opt.outWidth, opt.outHeight) < 32) return null;
      opt.inJustDecodeBounds = false;
      opt.inSampleSize = 1;
      while (side / opt.inSampleSize > 384) opt.inSampleSize *= 2;
      return BitmapFactory.decodeByteArray(raw, 0, raw.length, opt);
    } finally {
      h.disconnect();
    }
  }
}
