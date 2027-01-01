package app.voxlo.voicebridge;

import android.app.Application;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(application = Application.class, sdk = 35)
public class DiscoverTest {
  @Test public void libraryDownloadOpensDiscover() {
    Application context=RuntimeEnvironment.getApplication();
    context.getSharedPreferences("vox",0).edit().putBoolean("asked",true).putInt("scope",7).putBoolean("art",false).putBoolean("src7",true).commit();
    var sources = context.getSharedPreferences("vox",0).edit();
    for (int k=0;k<Catalog.names.length;k++) sources.putBoolean("src"+k,false);
    sources.commit();
    Intent i = new Intent().setClassName(context,"app.voxlo.voicebridge.Home");
    assertNotNull(i.resolveActivity(context.getPackageManager()));
    try(var controller=Robolectric.buildActivity(Home.class,i).setup()){
      Home h=controller.get();
      assertEquals(0,h.page);
      Catalog.Book book = new Catalog.Book("Meditations","LibriVox · Marcus Aurelius","ia:meditations_0708_librivox");
      h.append(java.util.Collections.singletonList(book), 0);
      assertFalse(h.grid);
      android.view.ViewGroup row = (android.view.ViewGroup) h.items.getChildAt(0);
      android.view.View download = row.getChildAt(row.getChildCount() - 1);
      assertEquals("Download Meditations", download.getContentDescription());
      assertTrue(download.performClick());
      android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
      assertTrue(dialog.isShowing());
      dialog.dismiss();
      for(int id : new int[]{voice.app.R.drawable.ui_head,voice.app.R.drawable.ui_globe,
          voice.app.R.drawable.ui_link,voice.app.R.drawable.ui_settings,voice.app.R.drawable.ui_search}) {
        assertNotNull(h.getDrawable(id));
      }
      h.layoutSwitch.performClick();
      assertTrue(h.grid);
      assertEquals("Switch to list", h.layoutSwitch.getContentDescription());
      assertEquals(1, h.results.size());
      h.show(1);
      h.show(3);
    }
  }

  @Test public void librarySearchAndSettingsOpenCorrectPages() {
    Application context=RuntimeEnvironment.getApplication();
    context.getSharedPreferences("vox",0).edit().putBoolean("asked",true).putInt("theme",2)
        .putInt("scope",7).putBoolean("art",false).putBoolean("src7",true).commit();
    Intent i=new Intent(context, Home.class).putExtra("search","deep work");
    try(var controller=Robolectric.buildActivity(Home.class,i).setup()){
      Home h=controller.get();
      assertEquals("deep work",h.field.getText().toString());
      h.onNewIntent(new Intent(context, Home.class).putExtra("downloads",true));
      assertEquals(1,h.page);
      h.onNewIntent(new Intent(context, Home.class).putExtra("settings",true));
      assertEquals(3,h.page);
    }
  }

  @Test public void sharedPaletteHonorsModeAndAccent() {
    try (var controller = Robolectric.buildActivity(android.app.Activity.class).setup()) {
      var ctx = controller.get();
      var dark = voice.core.ui.ThemeMode.Dark;
      var light = voice.core.ui.ThemeMode.Light;
      var forest = voice.core.ui.ThemeColorScheme.Forest;
      var sunset = voice.core.ui.ThemeColorScheme.Sunset;
      assertEquals(android.graphics.Color.BLACK,
          voice.app.BookwavePalette.resolve(ctx, dark, forest, true).getSurface());
      assertNotEquals(android.graphics.Color.BLACK,
          voice.app.BookwavePalette.resolve(ctx, dark, forest, false).getSurface());
      assertNotEquals(voice.app.BookwavePalette.resolve(ctx, light, forest, true).getPrimary(),
          voice.app.BookwavePalette.resolve(ctx, light, sunset, true).getPrimary());
      assertFalse(voice.app.BookwavePalette.resolve(ctx, light, forest, true).getDark());
    }
  }
}
