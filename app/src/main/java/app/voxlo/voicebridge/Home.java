package app.voxlo.voicebridge;

import static app.voxlo.voicebridge.Catalog.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import voice.app.BookwaveLibrary;
import voice.app.R;
import voice.app.BookwavePalette;

public class Home extends Activity {
  private BookwavePalette palette;
  int ink, blue, dim, paper, white, mint, bar;
  final ExecutorService artPool = Executors.newFixedThreadPool(3);
  boolean grid;
  LinearLayout shelf;
  TextView layoutSwitch;

  void applyPalette() {
    grid = p.getBoolean("grid", false);
    palette = BookwavePalette.current(this);
    if (palette.getDark()) setTheme(android.R.style.Theme_Material_NoActionBar);
    ink = palette.getInk();
    dim = palette.getDim();
    paper = bar = palette.getSurface();
    mint = palette.getAccent();
    white = palette.getContainer();
    blue = palette.getPrimary();
  }

  @Override protected void onRestart() {
    super.onRestart();
    if (!palette.equals(BookwavePalette.current(this))) recreate();
  }

  Drawable glyph(int id, int color, int size) {
    Drawable d;
    try {
      d = getDrawable(id).mutate();
    } catch (android.content.res.Resources.NotFoundException | IllegalArgumentException e) {
      android.util.Log.w("Bookwave", "Icon unavailable " + id, e);
      d = getDrawable(android.R.drawable.ic_menu_more).mutate();
    }
    d.setTint(color);
    d.setBounds(0, 0, dp(size), dp(size));
    return d;
  }

  void symbol(TextView v, int id, int color) {
    v.setCompoundDrawablesRelative(glyph(id, color, 20), null, null, null);
    v.setCompoundDrawablePadding(dp(7));
  }

  RippleDrawable ripple(int bg, int radius) {
    return new RippleDrawable(
        android.content.res.ColorStateList.valueOf((blue & 0xffffff) | 0x33000000),
        pill(bg, radius),
        pill(Color.WHITE, radius));
  }

  private Typeface literary;

  private void bookType(TextView label) {
    if (literary == null) literary = getResources().getFont(voice.core.ui.R.font.literata);
    label.setTypeface(literary);
    label.setIncludeFontPadding(false);
  }

  private int surface() {
    return palette.getCard();
  }

  private RippleDrawable grouped(boolean first, boolean last) {
    float a = dp(first ? 22 : 4), b = dp(last ? 22 : 4);
    GradientDrawable fill = pill(surface(), 0);
    fill.setCornerRadii(new float[] {a,a,a,a,b,b,b,b});
    return new RippleDrawable(android.content.res.ColorStateList.valueOf(
        (blue & 0xffffff) | 0x30000000), fill, null);
  }

  private TextView tool(LinearLayout parent, int icon, String name, Runnable tap) {
    TextView v = button(parent, "", Color.TRANSPARENT, dim, tap);
    v.setContentDescription(name);
    v.setTooltipText(name);
    v.setCompoundDrawablesRelative(glyph(icon, dim, 24), null, null, null);
    pad(v, 12, 0);
    v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
    return v;
  }

  private void bookAction(LinearLayout parent, int icon, String name, Runnable tap) {
    TextView v = tool(parent, icon, name, tap);
    Drawable shape = getDrawable(R.drawable.ui_bloom).mutate();
    shape.setTint(palette.getPrimary());
    v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x440e3168),
        new InsetDrawable(shape, dp(2)), null));
    pad(v, 12, 0);
    v.setCompoundDrawablesRelative(glyph(icon, palette.getOnPrimary(), 24), null, null, null);
    v.setOnTouchListener((view, event) -> {
      float size = event.getActionMasked() == MotionEvent.ACTION_DOWN ? 0.91f : 1f;
      if (event.getActionMasked() != MotionEvent.ACTION_MOVE)
        view.animate().scaleX(size).scaleY(size).setDuration(120).start();
      return false;
    });
  }

  void appear(View v, boolean scale) {
    if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
    v.setAlpha(0);
    if (scale) {
      v.setScaleX(.8f);
      v.setScaleY(.8f);
    } else v.setTranslationX(dp(30));
    v.animate()
        .alpha(1)
        .translationX(0)
        .scaleX(1)
        .scaleY(1)
        .setInterpolator(new android.view.animation.PathInterpolator(.18f, 0, .1f, 1))
        .setDuration(scale ? 300 : 450)
        .start();
  }

  final ExecutorService net = Executors.newFixedThreadPool(4);
  final Handler timer = new Handler(Looper.getMainLooper());
  final List<Book> results = new ArrayList<>();
  final Map<String, List<Book>> cache = new LinkedHashMap<>();
  final Map<String, Long> times = new HashMap<>();
  SharedPreferences p;
  LinearLayout root, body, nav, items;
  TextView hint, heading;
  EditText field;
  int page, gen, waiting;
  String query = "", errors = "", snapshot = "";
  Book pending;
  String[] labels = {"Discover", "Downloads", "Library", "Settings"};

  int dp(int x) {
    return Math.round(getResources().getDisplayMetrics().density * x);
  }

  void pad(View v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
  }

  GradientDrawable pill(int c, int r) {
    GradientDrawable g = new GradientDrawable();
    g.setCornerRadius(dp(r));
    g.setColor(c);
    return g;
  }

  LinearLayout box(LinearLayout parent, boolean row) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(row ? 0 : 1);
    if (row) v.setGravity(Gravity.CENTER_VERTICAL);
    if (parent != null) parent.addView(v, new LinearLayout.LayoutParams(-1, -2));
    return v;
  }

  void flex(View v) {
    v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
  }

  void space(LinearLayout l, int h) {
    l.addView(new Space(this), new LinearLayout.LayoutParams(1, dp(h)));
  }

  TextView txt(LinearLayout l, String s, int sz, int c, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextColor(c);
    t.setTextSize(sz);
    t.setLineSpacing(0, 1.08f);
    if (bold) t.setTypeface(Typeface.create("sans-serif-medium", 0));
    l.addView(t);
    return t;
  }

  TextView button(LinearLayout l, String s, int bg, int fg, Runnable fn) {
    TextView v = txt(l, s, 14, fg, true);
    v.setGravity(Gravity.CENTER);
    if (bg == blue) v.setTextColor(palette.getOnPrimary());
    pad(v, 12, 9);
    v.setMinHeight(dp(48));
    v.setBackground(ripple(bg, 32));
    v.setOnClickListener(x -> fn.run());
    v.setFocusable(true);
    return v;
  }

  LinearLayout card(LinearLayout l) {
    LinearLayout b = box(l, false);
    b.setBackground(pill(white, 18));
    pad(b, 16, 16);
    space(l, 10);
    return b;
  }

  void say(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  public void onCreate(Bundle b) {
    p = getSharedPreferences("vox", 0);
    applyPalette();
    super.onCreate(b);
    getWindow().setBackgroundDrawable(new ColorDrawable(paper));
    root = box(null, false);
    root.setBackgroundColor(paper);
    setContentView(root);
    getWindow().getDecorView().setSystemUiVisibility(!palette.getDark() ? 0x2000 | 0x10 : 0);
    getWindow().setStatusBarColor(paper);
    getWindow().setNavigationBarColor(bar);
    if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
    if (Build.VERSION.SDK_INT >= 35)
      root.setOnApplyWindowInsetsListener(
          (v, i) -> {
            android.graphics.Insets z =
                i.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
            v.setPadding(z.left, z.top, z.right, z.bottom);
            return i;
          });
    if (getIntent().hasExtra("search")) query = getIntent().getStringExtra("search");
    if (b != null) {
      query = b.getString("q", "");
      if (b.containsKey("url"))
        pending = new Book(b.getString("title"), b.getString("source"), b.getString("url"));
    }
    show(b == null ? initialPage(getIntent()) : b.getInt("page"));
    if (Build.VERSION.SDK_INT >= 33 && !p.getBoolean("asked", false)) {
      p.edit().putBoolean("asked", true).apply();
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 8);
    }
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("page", page);
    b.putString("q", query);
    if (pending != null) {
      b.putString("title", pending.title);
      b.putString("source", pending.source);
      b.putString("url", pending.url);
    }
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    if (i.hasExtra("search")) query = i.getStringExtra("search");
    show(initialPage(i));
  }

  private int initialPage(Intent i) {
    if (i.getBooleanExtra("settings", false)) return 3;
    return i.getBooleanExtra("downloads", false) ? 1 : 0;
  }

  protected void onDestroy() {
    gen++;
    timer.removeCallbacksAndMessages(null);
    revision++;
    artPool.shutdownNow();
    lookups.shutdownNow();
    net.shutdownNow();
    super.onDestroy();
  }

  void show(int n) {
    gen++;
    timer.removeCallbacksAndMessages(null);
    boolean changed = root.getChildCount() > 0 && page != n;
    page = n;
    root.removeAllViews();
    if (n != 0) {
      LinearLayout top = box(root, true);
      pad(top, 18, 10);
      ImageView icon = new ImageView(this);
      icon.setImageDrawable(glyph(R.drawable.ui_wave, blue, 28));
      top.addView(icon, dp(28), dp(28));
      TextView brand = txt(top, "  Bookwave", 21, ink, true);
      brand.setSingleLine();
      brand.setAutoSizeTextTypeUniformWithConfiguration(
          12, 21, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      flex(brand);
      symbol(button(top, "Library", mint, ink, this::launch), R.drawable.ui_head, ink);
    }
    ScrollView scroll = new ScrollView(this);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    body = box(null, false);
    scroll.addView(body);
    pad(body, n == 0 ? 8 : 18, 4);
    if (changed) appear(scroll, false);
    if (n != 0) {
      nav = box(root, true);
      nav.setBackgroundColor(bar);
      pad(nav, 0, 9);
      int[] icons = {
        R.drawable.ui_search, R.drawable.ui_down, R.drawable.ui_library, R.drawable.ui_settings
      };
      for (int i = 0; i < 4; i++) {
        int j = i;
        LinearLayout dest = box(nav, false);
        flex(dest);
        dest.setGravity(Gravity.CENTER);
        dest.setFocusable(true);
        dest.setSelected(i == n);
        dest.setBackground(ripple(bar, 28));
        dest.setOnClickListener(
            v -> {
              if (j == 2) launch();
              else show(j);
            });
        ImageView mark = new ImageView(this);
        mark.setImageDrawable(glyph(icons[i], i == n ? ink : dim, 22));
        mark.setScaleType(ImageView.ScaleType.CENTER);
        if (i == n) mark.setBackground(pill(mint, 24));
        dest.addView(mark, dp(60), dp(32));
        if (changed && i == n) appear(mark, true);
        space(dest, 4);
        TextView label = txt(dest, labels[i], 12, i == n ? ink : dim, true);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine();
        label.setAutoSizeTextTypeUniformWithConfiguration(
            9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      }
    }
    if (n == 0) discover();
    else {
      bookType(txt(body, n == 2 ? "Saved in library" : labels[n], 30, ink, false));
      space(body, 15);
      if (n == 3) settings();
      else {
        if (n == 1) {
          LinearLayout controls = card(body);
          txt(controls, "Audiobook size", 18, ink, true);
          space(controls, 6);
          txt(
              controls,
              "For new Internet Archive and LibriVox downloads with multiple formats.",
              13,
              dim,
              false);
          space(controls, 8);
          boolean stack = stackActions();
          LinearLayout chooseSize = box(controls, !stack);
          for (String mode : new String[] {"Smallest", "Ask me", "Largest"}) {
            boolean on = p.getString("mode", "Smallest").equals(mode);
            TextView option =
                button(
                    chooseSize,
                    mode,
                    on ? mint : white,
                    ink,
                    () -> {
                      p.edit().putString("mode", mode).apply();
                      show(1);
                    });
            pad(option, 1, 8);
            if (!stack) flex(option);
          }
          button(
              body,
              "+   Add a link",
              blue,
              white,
              () -> {
                show(0);
                link();
              });
          space(body, 12);
        } else {
          txt(
              body,
              "Completed downloads on this device. Manage your books and playback in Library.",
              14,
              dim,
              false);
          space(body, 12);
        }
        items = box(body, false);
        snapshot = "";
        tick.run();
      }
    }
  }

  void external(String source) {
    net.execute(
        () -> {
          try {
            String m =
                source.startsWith("abb:")
                    ? publicMagnet(source.substring(4))
                    : Peers.normalize(source);
            runOnUiThread(
                () -> {
                  if (isDestroyed()) return;
                  try {
                    startActivity(
                        Intent.createChooser(
                            new Intent(Intent.ACTION_VIEW, Uri.parse(m)),
                            "Open magnet in a torrent app"));
                  } catch (Exception e) {
                    say("No torrent app available.");
                  }
                });
          } catch (Exception e) {
            runOnUiThread(() -> say("No public magnet found. Try a direct source."));
          }
        });
  }

  void web(String u) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
    } catch (Exception e) {
      say("No browser found.");
    }
  }

  void launch() {
    startActivity(
        new Intent(this, voice.app.MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    finish();
  }

  void choose() {
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(195), 42);
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != 42) return;
    if (result != RESULT_OK || data == null) {
      pending = null;
      return;
    }
    try {
      Uri u = data.getData();
      getContentResolver().takePersistableUriPermission(u, 3);
      BookwaveLibrary.register(this, u);
      p.edit().putString("tree", u.toString()).apply();
      if (pending != null) {
        Book b = pending;
        pending = null;
        start(b);
      } else show(page);
    } catch (Exception e) {
      say("Choose a local folder with read and write access.");
    }
  }

  boolean isSaved(String id) {
    String value = p.getString("s" + id, "");
    return value.equals("Saved in library") || value.equals("Saved for Voice");
  }

  void settings() {
    LinearLayout a = card(body);
    Switch art = new Switch(this);
    art.setText("Online book covers");
    art.setTextSize(16);
    art.setTextColor(ink);
    art.setMinHeight(dp(48));
    art.setChecked(p.getBoolean("art", true));
    art.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean("art", on).apply());
    a.addView(art);
    txt(
        a,
        "Load artwork in Discover and suggestions. Cover providers receive recording IDs.",
        14,
        dim,
        false);
    a = card(body);
    txt(a, "Bookwave 2.0.3", 18, ink, true);
    space(a, 8);
    txt(
        a,
        "Find free audiobooks and save them to your download folder for offline listening.",
        14,
        dim,
        false);
    TextView github =
        button(
            a,
            "View project on GitHub",
            white,
            blue,
            () -> web("https://github.com/dungeon-compiles/Bookwave"));
    github.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    pad(github, 0, 9);
    github.setCompoundDrawablesRelative(null, null, glyph(R.drawable.ui_open, blue, 20), null);
    a = card(body);
    txt(a, "Search sources", 19, ink, true);
    space(a, 8);
    txt(
        a,
        "Suggestions use local titles. When you select AudioAZ alone, it receives typed queries"
            + " after three characters. AudioAZ and AudioBookBay receive searches only when"
            + " enabled.",
        14,
        dim,
        false);
    for (int i = 0; i < names.length; i++) {
      if (i == 6) continue;
      final int k = i;
      Switch toggle = new Switch(this);
      toggle.setText(names[k]);
      toggle.setTextSize(15);
      toggle.setTextColor(ink);
      toggle.setMinHeight(dp(48));
      toggle.setChecked(enabled(k));
      toggle.setOnCheckedChangeListener((v, on) -> p.edit().putBoolean("src" + k, on).apply());
      a.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
    }
    button(a, "Browse web directory  ↗", paper, blue, this::directory);
    a = card(body);
    txt(a, "Download folder", 19, ink, true);
    space(a, 7);
    txt(
        a,
        "Choose a folder for downloads. Each book gets its own folder in your library.",
        15,
        dim,
        false);
    space(a, 14);
    String u = p.getString("tree", "");
    if (!u.isEmpty()) {
      txt(a, DocumentsContract.getTreeDocumentId(Uri.parse(u)), 14, blue, true);
      space(a, 12);
    }
    button(
        a,
        u.isEmpty() ? "Choose folder" : "Change folder",
        blue,
        white,
        () -> {
          if (Transfer.active.isEmpty()) choose();
          else say("Wait for the queue to finish first.");
        });
    a = card(body);
    txt(a, "Archive language", 18, ink, true);
    space(a, 10);
    String[] langs = {"All", "English", "Hindi", "Marathi"};
    LinearLayout row = box(a, true);
    for (String lang : langs) {
      boolean selected = p.getString("lang", "All").equals(lang);
      TextView t =
          button(
              row,
              lang,
              selected ? mint : white,
              ink,
              () -> {
                p.edit().putString("lang", lang).apply();
                show(3);
              });
      pad(t, 1, 8);
      t.setTextSize(13);
      flex(t);
    }
    a = card(body);
    Switch sw = new Switch(this);
    sw.setText("Search AudioBookBay");
    sw.setTextColor(ink);
    sw.setTextSize(16);
    sw.setChecked(p.getBoolean("abb", false));
    sw.setOnCheckedChangeListener((v, yes) -> p.edit().putBoolean("abb", yes).apply());
    a.addView(sw);
    space(a, 8);
    txt(
        a,
        "Optional public magnets only. Searches send your query to this site. Torrent downloads"
            + " share your IP address and can upload data to peers.",
        14,
        dim,
        false);
    a = card(body);
    txt(a, "More free audio", 18, ink, true);
    space(a, 6);
    txt(
        a,
        "Open a catalog, copy a direct HTTPS audio link, then use Add link in Discover.",
        14,
        dim,
        false);
    space(a, 8);
    button(
        a,
        "LearnOutLoud · Free  ↗",
        paper,
        blue,
        () -> web("https://www.learnoutloud.com/Free-Audiobooks"));
    space(a, 6);
    button(
        a,
        "Free Classic AudioBooks  ↗",
        paper,
        blue,
        () -> web("https://freeclassicaudiobooks.com/"));
    space(a, 6);
    button(a, "Lit2Go  ↗", paper, blue, () -> web("https://etc.usf.edu/lit2go/"));
    space(a, 6);
    button(
        a,
        "Project Gutenberg  ↗",
        paper,
        blue,
        () -> web("https://www.gutenberg.org/browse/categories/1"));
    a = card(body);
    txt(a, "Storage & privacy", 18, ink, true);
    space(a, 7);
    txt(
        a,
        "Only download audio you have permission to use. Your queue and links stay on this device."
            + " Allow room for both the temporary and final files.",
        14,
        dim,
        false);
    space(a, 12);
    button(
        a,
        "Clear completed history",
        paper,
        blue,
        () -> {
          for (String id : keys()) if (isSaved(id)) forget(id);
          say("History cleared. Your audio files are unchanged.");
        });
    space(body, 6);
    txt(body, "Bookwave   /   2.0.3   ·   Independent build", 12, dim, false);
  }

  boolean enabled(int k) {
    return k == 6 ? p.getBoolean("abb", false) : p.getBoolean("src" + k, k != 9);
  }

  void directory() {
    String[] titles = new String[More.directory.length];
    for (int i = 0; i < titles.length; i++) titles[i] = More.directory[i][0] + "  ↗";
    new AlertDialog.Builder(this)
        .setTitle("Web directory · external sites")
        .setItems(
            titles,
            (d, i) -> {
              String u = More.directory[i][1];
              String t = field == null ? query : field.getText().toString().trim();
              if (i == 0 && !t.isEmpty()) u += "&q=" + Uri.encode(t);
              web(u);
            })
        .setNegativeButton("Close", null)
        .show();
  }

  void selectSource() {
    ArrayList<String> labels = new ArrayList<>();
    ArrayList<Integer> ids = new ArrayList<>();
    labels.add("All enabled sources");
    ids.add(-1);
    for (int k = 0; k < names.length; k++)
      if (enabled(k)) {
        labels.add(names[k]);
        ids.add(k);
      }
    labels.add("Search settings");
    ids.add(-2);
    new AlertDialog.Builder(this)
        .setTitle("Search in")
        .setItems(
            labels.toArray(new String[0]),
            (d, i) -> {
              int selected = ids.get(i);
              query = field.getText().toString().trim();
              if (selected == -2) {
                show(3);
                return;
              }
              p.edit().putInt("scope", selected).apply();
              show(0);
            })
        .show();
  }

  int scope() {
    int s = p.getInt("scope", -1);
    return s >= 0 && s < names.length && enabled(s) ? s : -1;
  }

  final ExecutorService lookups = Executors.newSingleThreadExecutor();
  volatile int revision;

  void autocomplete(LinearLayout panel) {
    final EditText box = field;
    box.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          public void afterTextChanged(android.text.Editable s) {
            final int screen = gen;
            if (box != field || page != 0 || !box.isFocused()) return;
            int rev = ++revision;
            String term = s.toString().trim();
            panel.removeAllViews();
            if (term.length() < 2 || screen != gen) return;
            timer.postDelayed(
                () -> {
                  if (screen != gen || rev != revision) return;
                  int selected = scope();
                  List<Integer> sources = new ArrayList<>();
                  for (int k : new int[] {0, 7, 8})
                    if (enabled(k) && (selected < 0 || selected == k)) sources.add(k);
                  if (!sources.isEmpty())
                    lookups.execute(
                        () -> {
                          if (rev != revision) return;
                          for (int k : sources)
                            try {
                              Suggest.load(
                                  k,
                                  getAssets()
                                      .open(k == 0 ? "lv.tsv" : k == 7 ? "ai.tsv" : "human.tsv"));
                            } catch (java.io.IOException ignored) {
                            }
                          if (rev != revision) return;
                          List<Suggest.Hit> hits = Suggest.suggest(term, sources);
                          runOnUiThread(
                              () -> {
                                if (screen != gen || rev != revision) return;
                                for (Suggest.Hit h : hits) suggestion(panel, h.book, h.k);
                              });
                        });
                  if (selected == 9 && term.length() >= 3)
                    timer.postDelayed(
                        () -> {
                          if (screen != gen || rev != revision) return;
                          net.execute(
                              () -> {
                                try {
                                  List<Book> results =
                                      More.audioAz(
                                          read(
                                              "https://audioaz.com/en/search?q=" + enc(term),
                                              null));
                                  runOnUiThread(
                                      () -> {
                                        if (screen == gen && rev == revision)
                                          for (int i = 0; i < Math.min(5, results.size()); i++)
                                            suggestion(panel, results.get(i), 9);
                                      });
                                } catch (Exception ignored) {
                                }
                              });
                        },
                        330);
                },
                170);
          }
        });
  }

  void suggestion(LinearLayout panel, Book b, int k) {
    space(panel, 4);
    LinearLayout tile = box(panel, true);
    tile.setBackground(ripple(surface(), 18));
    tile.setFocusable(true);
    pad(tile, 10, 10);
    tile.addView(new Cover(this, b), dp(46), dp(46));
    LinearLayout text = box(tile, false);
    flex(text);
    pad(text, 12, 0);
    caption(text, b, false, true);
    ImageView arrow = new ImageView(this);
    arrow.setImageDrawable(glyph(R.drawable.ui_arrow, dim, 19));
    tile.addView(arrow, dp(19), dp(19));
    appear(tile, true);
    tile.setOnClickListener(
        v -> {
          revision++;
          gen++;
          panel.removeAllViews();
          field.clearFocus();
          field.setText(b.title);
          field.setSelection(field.length());
          query = b.title;
          ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
              .hideSoftInputFromWindow(field.getWindowToken(), 0);
          field.clearFocus();
          results.clear();
          items.removeAllViews();
          heading.setText("Selected recording");
          errors = "";
          waiting = 1;
          append(Collections.singletonList(b), k);
          hint.setText("Tap the search icon for more editions.");
          if (k == 9) importPage(b.url.substring(4), "");
        });
  }

  void importPage(String raw, String customTitle) {
    String page = AudioPage.page(raw);
    if (page == null) {
      say("Paste an AudioAZ audiobook page.");
      return;
    }
    AlertDialog progress =
        new AlertDialog.Builder(this)
            .setTitle("Checking AudioAZ chapters…")
            .setNegativeButton("Cancel", null)
            .show();
    net.execute(
        () -> {
          try {
            AudioPage found = AudioPage.resolve(page);
            runOnUiThread(
                () -> {
                  if (isDestroyed() || !progress.isShowing()) return;
                  progress.dismiss();
                  EditText title = new EditText(this);
                  title.setSingleLine();
                  title.setHint("Book title");
                  title.setText(
                      !customTitle.isEmpty()
                          ? customTitle
                          : found.title + (found.author.isEmpty() ? "" : " - " + found.author));
                  LinearLayout form = box(null, false);
                  pad(form, 20, 8);
                  txt(
                      form,
                      found.urls.size()
                          + " audio file"
                          + (found.urls.size() == 1 ? "" : "s")
                          + " · "
                          + Uri.parse(found.urls.get(0)).getHost(),
                      14,
                      dim,
                      false);
                  form.addView(title);
                  txt(
                      form,
                      "Save to your download folder only if you have permission to download this"
                          + " recording.",
                      14,
                      dim,
                      false);
                  new AlertDialog.Builder(this)
                      .setTitle("AudioAZ download")
                      .setView(form)
                      .setPositiveButton(
                          "Download",
                          (d, w) -> {
                            String name = title.getText().toString().trim();
                            if (name.isEmpty()) {
                              say("Enter a book title.");
                              return;
                            }
                            start(new Book(name, "AudioAZ", "az:" + page));
                          })
                      .setNegativeButton("Cancel", null)
                      .show();
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (isDestroyed() || !progress.isShowing()) return;
                  progress.dismiss();
                  new AlertDialog.Builder(this)
                      .setTitle("AudioAZ download unavailable")
                      .setMessage(
                          "Bookwave could not verify a complete set of public audio files. Check"
                              + " the page or choose another recording.")
                      .setPositiveButton("Open page", (d, w) -> web(page))
                      .setNegativeButton("Close", null)
                      .show();
                });
          }
        });
  }

  void caption(LinearLayout parent, Book b, boolean big, boolean small) {
    String[] parts = b.source.split(" *· *", 2);
    String by = parts.length > 1 ? parts[1] : "";
    String sub = by.isEmpty() ? b.source : big ? by : by + " · " + parts[0];
    TextView t = txt(parent, b.title, small ? 15 : 16, ink, true);
    bookType(t);
    t.setMaxLines(2);
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    space(parent, 3);
    TextView a = txt(parent, sub, small ? 13 : 14, dim, false);
    bookType(a);
    a.setMaxLines(2);
    a.setEllipsize(android.text.TextUtils.TruncateAt.END);
  }

  void layoutLabel() {
    String label = grid ? "Switch to list" : "Switch to grid";
    layoutSwitch.setContentDescription(label);
    layoutSwitch.setTooltipText(label);
    layoutSwitch.setCompoundDrawablesRelative(
        glyph(grid ? R.drawable.ui_list : R.drawable.ui_grid, dim, 24), null, null, null);
  }

  void display(Book b, int index) {
    boolean webOnly = b.url.startsWith("web:") && AudioPage.page(b.url.substring(4)) == null;
    Runnable run =
        () -> {
          if (webOnly) web(b.url.substring(4));
          else if (b.url.startsWith("web:")) importPage(b.url.substring(4), "");
          else confirm(b);
        };
    LinearLayout tile;
    if (grid) {
      int cols =
          Math.max(2, Math.round((getResources().getConfiguration().screenWidthDp - 36) / 162f));
      if (index % cols == 0) {
        shelf = box(items, true);
        shelf.setGravity(Gravity.TOP);
        for (int i = 0; i < cols; i++) {
          if (i > 0) shelf.addView(new Space(this), dp(16), 1);
          LinearLayout cell = box(shelf, false);
          flex(cell);
        }
        space(items, 18);
      }
      tile = (LinearLayout) shelf.getChildAt((index % cols) * 2);
    } else {
      if (index > 0) {
        items.getChildAt(items.getChildCount() - 1).setBackground(grouped(index == 1, false));
        space(items, 2);
      }
      tile = box(items, true);
      pad(tile, 10, 12);
    }
    tile.setBackground(grid ? ripple(Color.TRANSPARENT, 18) : grouped(index == 0, true));
    tile.setOnClickListener(v -> run.run());
    tile.setOnLongClickListener(
        v -> {
          AlertDialog.Builder details =
              new AlertDialog.Builder(this)
                  .setTitle(b.title)
                  .setMessage(b.source)
                  .setPositiveButton(webOnly ? "Open" : "Download", (d, w) -> run.run())
                  .setNegativeButton("Cancel", null);
          if (!webOnly && b.url.startsWith("web:"))
            details.setNeutralButton("Website", (d, w) -> web(b.url.substring(4)));
          details.show();
          return true;
        });
    Cover art = new Cover(this, b);
    int icon = webOnly ? R.drawable.ui_open : voice.core.ui.R.drawable.ic_download;
    String desc = (webOnly ? "Open " : "Download ") + b.title;
    if (grid) {
      FrameLayout frame = new FrameLayout(this);
      tile.addView(frame, -1, -2);
      frame.addView(art, -1, -2);
      LinearLayout dock = box(null, false);
      pad(dock, 5, 5);
      bookAction(dock, icon, desc, run);
      frame.addView(dock, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END));
      space(tile, 9);
      caption(tile, b, true, false);
    } else {
      tile.addView(art, dp(64), dp(64));
      LinearLayout text = box(tile, false);
      flex(text);
      pad(text, 12, 0);
      caption(text, b, false, false);
      bookAction(tile, icon, desc, run);
    }
  }

  void discover() {
    LinearLayout head = box(body, false);
    LinearLayout toolbar = box(head, true);
    boolean compact = getResources().getConfiguration().screenWidthDp < 370
        || getResources().getConfiguration().fontScale > 1.15f;
    LinearLayout row = box(toolbar, true);
    flex(row);
    row.setBackground(pill(white, 32));
    pad(row, 0, 4);
    tool(row, voice.core.ui.R.drawable.ic_search, "Search", this::find);
    field = new EditText(this);
    field.setSingleLine();
    field.setHint("Title or author");
    field.setText(query);
    field.setTextColor(ink);
    field.setHintTextColor(dim);
    field.setBackground(null);
    field.setTextSize(16);
    pad(field, 2, 6);
    row.addView(field);
    flex(field);
    field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    field.setOnEditorActionListener(
        (v, i, e) -> {
          find();
          return true;
        });
    TextView clear = tool(row, R.drawable.ui_close, "Clear search", () -> {
      field.setText("");
      find();
    });
    LinearLayout shortcuts = compact ? box(head, true) : toolbar;
    if (compact) shortcuts.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    tool(shortcuts, voice.core.ui.R.drawable.ic_download, "Downloads", () -> show(1));
    tool(shortcuts, R.drawable.ui_library, "Library", this::launch);
    tool(shortcuts, voice.core.ui.R.drawable.ic_settings, "Download settings", () -> show(3));
    clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
    LinearLayout suggestions = box(head, false);
    autocomplete(suggestions);
    TextView searchAll = button(head, "Search all editions", paper, blue, this::find);
    symbol(searchAll, R.drawable.ui_search, blue);
    searchAll.setVisibility(View.GONE);
    space(head, 12);
    LinearLayout pageContent = box(body, false);
    pad(pageContent, 8, 0);
    LinearLayout controls = box(pageContent, !compact);
    int selected = scope();
    TextView scopeButton =
        button(
            controls,
            selected < 0 ? "All sources" : names[selected],
            white,
            ink,
            this::selectSource);
    scopeButton.setCompoundDrawablesRelative(null, null, glyph(R.drawable.ui_chev, ink, 17), null);
    scopeButton.setCompoundDrawablePadding(dp(6));
    scopeButton.setMaxLines(2);
    scopeButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
    LinearLayout links = controls;
    if (compact) {
      space(controls, 8);
      links = box(controls, true);
    } else {
      flex(scopeButton);
      controls.addView(new Space(this), dp(10), 1);
    }
    TextView linkButton = button(links, "Add link", mint, palette.getOnAccent(), this::link);
    symbol(linkButton, R.drawable.ui_link, linkButton.getCurrentTextColor());
    linkButton.setMinHeight(dp(48));
    scopeButton.setMinHeight(dp(48));
    if (compact) flex(linkButton);
    links.addView(new Space(this), dp(6), 1);
    tool(links, R.drawable.ui_globe, "Web directory", this::directory);
    space(pageContent, 18);
    LinearLayout content = box(pageContent, false);
    if (!p.contains("tree")) {
      button(content, "Choose download folder", mint, ink, this::choose);
      space(content, 10);
    }
    LinearLayout title = box(content, true);
    heading = txt(title, query.isEmpty() ? "Discover" : "Search results", 30, ink, false);
    bookType(heading);
    flex(heading);
    layoutSwitch = tool(title, R.drawable.ui_grid, "Change layout",
            () -> {
              grid = !grid;
              p.edit().putBoolean("grid", grid).apply();
              layoutLabel();
              items.removeAllViews();
              for (int i = 0; i < results.size(); i++) display(results.get(i), i);
              appear(items, false);
            });
    layoutLabel();
    hint = txt(content, "", 15, dim, false);
    space(content, 18);
    items = box(content, false);
    field.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          public void afterTextChanged(android.text.Editable s) {
            clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
            boolean typing = field.isFocused() && s.toString().trim().length() >= 2;
            searchAll.setVisibility(typing ? View.VISIBLE : View.GONE);
            content.setVisibility(typing ? View.GONE : View.VISIBLE);
          }
        });
    load();
  }

  void find() {
    query = field.getText().toString().trim();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
        .hideSoftInputFromWindow(field.getWindowToken(), 0);
    show(0);
  }

  void load() {
    final int ticket = gen;
    results.clear();
    errors = "";
    String lang = p.getString("lang", "All");
    final String filter =
        lang.equals("All")
            ? ""
            : lang.equals("English")
                ? "eng OR English"
                : lang.equals("Hindi") ? "hin OR Hindi" : "mar OR Marathi";
    final String term = query;
    ArrayList<Integer> selected = new ArrayList<>();
    for (int k = 0; k < names.length; k++) {
      if (!enabled(k) || (scope() != -1 && scope() != k)) continue;
      if (term.isEmpty() && (k == 6 || k == 9 || ((k == 7 || k == 8) && scope() < 0))) continue;
      selected.add(k);
    }
    waiting = selected.size();
    if (waiting == 0) {
      hint.setText(
          term.isEmpty()
              ? "Enter a title or enable sources in Settings."
              : "Enable a source in Settings.");
      return;
    }
    int count = waiting;
    hint.setText("Looking for recordings…");
    for (int i = 0; i < count; i++) {
      final int k = selected.get(i);
      String key = k + ":" + filter + ":" + term;
      if (cache.containsKey(key) && SystemClock.elapsedRealtime() - times.get(key) < 180000) {
        append(cache.get(key), k);
        continue;
      }
      net.execute(
          () -> {
            try {
              List<Book> list =
                  (k == 7 || k == 8)
                      ? More.offline(getAssets().open(k == 7 ? "ai.tsv" : "human.tsv"), k, term)
                      : k == 9
                          ? More.audioAz(read("https://audioaz.com/en/search?q=" + enc(term), null))
                          : search(k, term, filter);
              runOnUiThread(
                  () -> {
                    if (ticket != gen) return;
                    if (cache.size() > 32) {
                      cache.clear();
                      times.clear();
                    }
                    cache.put(key, list);
                    times.put(key, SystemClock.elapsedRealtime());
                    append(list, k);
                  });
            } catch (Exception e) {
              runOnUiThread(
                  () -> {
                    if (ticket == gen) {
                      errors += " " + names[k];
                      append(Collections.emptyList(), k);
                    }
                  });
            }
          });
    }
  }

  void append(List<Book> list, int k) {
    for (Book b : list) {
      boolean dupe = false;
      for (Book old : results)
        if (old.url.equals(b.url)) {
          dupe = true;
          break;
        }
      if (dupe) continue;
      results.add(b);
      display(b, results.size() - 1);
    }
    waiting--;
    hint.setText(
        (results.size() == 0 && waiting == 0 ? "No matches" : results.size() + " recordings")
            + (waiting > 0 ? "   ·   Searching…" : "")
            + (errors.isEmpty() ? "" : "\nUnavailable:" + errors));
  }

  void link() {
    LinearLayout form = box(null, false);
    pad(form, 20, 4);
    EditText url = new EditText(this), title = new EditText(this);
    url.setHint("AudioAZ page, HTTPS or magnet");
    title.setHint("Title (optional for AudioAZ)");
    form.addView(url);
    form.addView(title);
    txt(
        form,
        "Paste an AudioAZ audiobook page for automatic title and chapter detection. Direct audio,"
            + " ZIP, .torrent and magnet links also work. For a podcast or Audiobookshelf, paste an"
            + " HTTPS RSS feed and choose Browse RSS.",
        14,
        dim,
        false);
    new AlertDialog.Builder(this)
        .setTitle("Add a download")
        .setView(form)
        .setNeutralButton("Browse RSS", (dialog, which) -> browse(url.getText().toString().trim()))
        .setNegativeButton("Cancel", null)
        .setPositiveButton(
            "Next",
            (d, w) -> {
              String u = url.getText().toString().trim(), t = title.getText().toString().trim();
              if (AudioPage.page(u) != null) {
                importPage(u, t);
                return;
              }
              if (!u.startsWith("https://")) {
                try {
                  u = Peers.normalize(u);
                } catch (Exception ex) {
                  say("Enter HTTPS, a v1 magnet or its info hash.");
                  return;
                }
              }
              if (t.isEmpty() || !(u.startsWith("https://") || u.startsWith("magnet:?"))) {
                say("Enter a title and a secure link.");
                return;
              }
              confirm(new Book(t, "Your link", u));
            })
        .show();
  }

  void browse(String u) {
    if (!u.startsWith("https://")) {
      say("Enter an HTTPS feed address.");
      return;
    }
    final int request = ++gen;
    heading.setText("RSS episodes");
    hint.setText("Reading audio feed…");
    items.removeAllViews();
    results.clear();
    waiting = 1;
    errors = "";
    net.execute(
        () -> {
          try {
            List<Book> list = feed(read(u, null), "RSS audio", "");
            runOnUiThread(
                () -> {
                  if (gen == request) append(list, 2);
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (gen == request) hint.setText("Feed unavailable. Check its address.");
                });
          }
        });
  }

  void confirm(Book b) {
    if (Transfer.active.contains(b.key())) {
      show(1);
      return;
    }
    if (b.url.startsWith("ia:") && p.getString("mode", "Smallest").equals("Ask me")) {
      String item = b.url.substring(3);
      AlertDialog loading =
          new AlertDialog.Builder(this)
              .setTitle("Checking file sizes…")
              .setNegativeButton("Cancel", null)
              .show();
      net.execute(
          () -> {
            try {
              List<Edition> choices =
                  formats(item, read("https://archive.org/metadata/" + item, null));
              if (choices.isEmpty()) throw new java.io.IOException();
              String[] labels = new String[choices.size()];
              for (int i = 0; i < labels.length; i++) {
                Edition e = choices.get(i);
                labels[i] =
                    (e.bytes > 0 ? Transfer.size(e.bytes) : "Size unknown")
                        + " · "
                        + e.label
                        + " · "
                        + e.size()
                        + " tracks";
              }
              runOnUiThread(
                  () -> {
                    if (isDestroyed() || !loading.isShowing()) return;
                    loading.dismiss();
                    new AlertDialog.Builder(this)
                        .setTitle("Choose download size")
                        .setItems(
                            labels,
                            (d, i) -> {
                              p.edit().putString("pick" + b.key(), choices.get(i).label).apply();
                              confirmSave(b);
                            })
                        .setNegativeButton("Cancel", null)
                        .show();
                  });
            } catch (Exception e) {
              runOnUiThread(
                  () -> {
                    if (!isDestroyed() && loading.isShowing()) {
                      loading.dismiss();
                      say("Could not get file sizes. Try another recording.");
                    }
                  });
            }
          });
      return;
    }
    if (b.url.startsWith("ia:")) p.edit().remove("pick" + b.key()).apply();
    confirmSave(b);
  }

  void confirmSave(Book b) {
    boolean peer =
        b.url.startsWith("magnet:")
            || b.url.startsWith("abb:")
            || extension(b.url).equals("torrent");
    new AlertDialog.Builder(this)
        .setTitle(b.title)
        .setMessage(
            (peer ? "Torrent peers can see your IP address and receive uploaded data. " : "")
                + "Only download audio you have permission to use. Save to your download folder?")
        .setPositiveButton("Download", (d, w) -> start(b))
        .setNegativeButton("Cancel", null)
        .show();
  }

  void start(Book b) {
    if (!p.contains("tree")) {
      pending = b;
      choose();
      return;
    }
    String id = b.key();
    if (Transfer.active.contains(id)) {
      show(1);
      return;
    }
    if (isSaved(id)) {
      say("Already saved. Check your library.");
      return;
    }
    p.edit()
        .putString("t" + id, b.title)
        .putString("u" + id, b.url)
        .putString("s" + id, "Waiting")
        .putLong("d" + id, System.currentTimeMillis())
        .apply();
    startForegroundService(new Intent(this, Transfer.class).putExtra("id", id));
    show(1);
  }

  List<String> keys() {
    List<String> ids = new ArrayList<>();
    for (String k : p.getAll().keySet())
      if (k.startsWith("d") && k.length() == 37) ids.add(k.substring(1));
    ids.sort((a, b) -> Long.compare(p.getLong("d" + b, 0), p.getLong("d" + a, 0)));
    return ids;
  }

  private boolean stackActions() {
    return getResources().getConfiguration().screenWidthDp < 350
        || getResources().getConfiguration().fontScale > 1.15f;
  }

  private void actionPair(LinearLayout row) {
    boolean stacked = stackActions();
    row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    if (!stacked) {
      flex(row.getChildAt(0));
      flex(row.getChildAt(1));
    }
    row.addView(new Space(this), 1, new LinearLayout.LayoutParams(
        stacked ? 1 : dp(10), stacked ? dp(10) : 1));
  }

  void forget(String id) {
    p.edit()
        .remove("savedFolder" + id)
        .remove("bytes" + id)
        .remove("pick" + id)
        .remove("t" + id)
        .remove("u" + id)
        .remove("d" + id)
        .remove("s" + id)
        .apply();
  }

  private static final Set<String> deleting = ConcurrentHashMap.newKeySet();

  private void deleteFromDevice(String id, SavedBook confirmed) {
    if (!isSaved(id) || Transfer.active.contains(id) || !deleting.add(id)) return;
    // A confirmed storage operation must survive navigating away from Downloads.
    new Thread(() -> {
      try {
        if (confirmed == null) {
          SavedBook book = SavedBook.inspect(getContentResolver(), p, id);
          runOnUiThread(() -> {
            if (isDestroyed() || isFinishing() || page != 1) return;
            new AlertDialog.Builder(this)
                .setTitle("Delete from device?")
                .setMessage("Permanently delete “" + book.name + "” from phone storage?\n\n"
                    + book.tracks + (book.tracks == 1 ? " audio file" : " audio files")
                    + " · " + Transfer.size(book.bytes) + (book.cover ? " and cover.jpg" : "")
                    + "\n\nThe book folder will be deleted and removed from your library. This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteFromDevice(id, book))
                .show().getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(palette.getError());
          });
        } else {
          confirmed.delete(getContentResolver(), p, id);
          forget(id);
          BookwaveLibrary.refresh();
        }
      } catch (Exception e) {
        runOnUiThread(() -> {
          if (isDestroyed() || isFinishing()) return;
          new AlertDialog.Builder(this).setTitle("Couldn’t delete audiobook")
              .setMessage(e instanceof java.io.IOException ? e.getMessage()
                  : "Check your download folder and allow Bookwave to access it.")
              .setPositiveButton("OK", null).show();
        });
      } finally {
        deleting.remove(id);
      }
    }, "Bookwave storage").start();
  }

  final Runnable tick =
      new Runnable() {
        public void run() {
          String now =
              p.getAll().toString() + Transfer.live.toString() + Transfer.active.toString() + Transfer.cancel + Transfer.pause;
          if (!now.equals(snapshot)) {
            snapshot = now;
            items.removeAllViews();
            for (String id : keys()) {
              String status = Transfer.live.getOrDefault(id, p.getString("s" + id, "Waiting"));
              boolean saved = status.equals("Saved in library") || status.equals("Saved for Voice");
              if (Transfer.cancel.contains(id) && Transfer.active.contains(id)) status = "Cancelling…";
              else if (Transfer.pause.contains(id) && Transfer.active.contains(id)) status = "Pausing…";
              if (page == 2 && !saved) continue;
              String t = p.getString("t" + id, "");
              LinearLayout a = card(items);
              bookType(txt(a, t.replaceAll("\\s+", " ").trim(), 18, ink, false));
              long bytes = p.getLong("bytes" + id, 0);
              if (bytes > 0) txt(a, "Book size  ·  " + Transfer.size(bytes), 14, blue, true);
              space(a, 7);
              txt(
                  a,
                  status.equals("Waiting")
                      ? "Waiting · tap Resume if interrupted"
                      : saved ? "Saved in library" : status,
                  14,
                  dim,
                  false);
              space(a, 10);
              LinearLayout row = box(a, true);
              if (saved) {
                button(a, "Library", mint, ink, Home.this::launch);
                space(a, 10);
                button(a, "Delete from device", paper, palette.getError(), () -> deleteFromDevice(id, null));
                continue;
              }
              String source = p.getString("u" + id, "");
              if (source.startsWith("abb:")
                  || source.startsWith("magnet:")
                  || extension(source).equals("torrent")) {
                if (!source.startsWith("https://")) {
                  space(a, 10);
                  button(a, "Open magnet in another app  ↗", paper, blue, () -> external(source));
                }
                space(a, 10);
                button(
                    a,
                    "Find direct alternatives",
                    paper,
                    blue,
                    () -> {
                      p.edit().putInt("scope", -1).apply();
                      query = t.split(" - ", 2)[0];
                      show(0);
                    });
              }
              if (Transfer.active.contains(id)) {
                button(
                    row,
                    "Pause",
                    paper,
                    blue,
                    () -> {
                      Transfer.pause.add(id);
                      snapshot = "";
                    });
                button(
                    row,
                    "Cancel",
                    white,
                    dim,
                    () -> {
                      Transfer.cancel.add(id);
                      snapshot = "";
                    });
              } else {
                button(
                    row,
                    status.startsWith("Retry") || status.equals("Cancelled") ? "Retry" : "Resume",
                    mint,
                    ink,
                    () -> start(new Book(t, "", p.getString("u" + id, ""))));
                button(
                    row,
                    "Remove",
                    white,
                    dim,
                    () -> {
                      forget(id);
                      net.execute(() -> Transfer.clear(new java.io.File(getFilesDir(), id)));
                    });
              }
              actionPair(row);
            }
            if (items.getChildCount() == 0)
              txt(
                  card(items),
                  page == 1
                      ? "Your queue is empty. Search for a book or add a direct link."
                      : "Your finished downloads will appear here.",
                  16,
                  dim,
                  false);
          }
          timer.postDelayed(this, 900);
        }
      };
}
