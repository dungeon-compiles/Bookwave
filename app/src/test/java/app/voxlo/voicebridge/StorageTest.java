package app.voxlo.voicebridge;

import static android.provider.DocumentsContract.*;
import static org.junit.Assert.*;
import android.app.Application;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.Bundle;
import java.io.IOException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 35)
public class StorageTest {
  public static class Library extends ContentProvider {
    boolean extra;
    Uri deleted;
    public boolean onCreate() { return true; }
    public String getType(Uri u) { return null; }
    public Uri insert(Uri u, ContentValues values) { throw new AssertionError(); }
    public int update(Uri u, ContentValues v, String s, String[] a) { throw new AssertionError(); }
    public int delete(Uri u, String s, String[] a) { throw new AssertionError(); }
    public Cursor query(Uri u, String[] cols, String s, String[] a, String sort) {
      MatrixCursor c = new MatrixCursor(cols);
      if ("root".equals(getDocumentId(u))) {
        c.addRow(new Object[]{"sibling", "Other", Document.MIME_TYPE_DIR});
        c.addRow(new Object[]{"target", "Book", Document.MIME_TYPE_DIR});
      } else {
        assertEquals("target", getDocumentId(u));
        c.addRow(new Object[]{"audio", "001 - Book.mp3", "audio/mpeg", 123});
        if (extra) c.addRow(new Object[]{"notes", "notes.txt", "text/plain", 10});
      }
      return c;
    }
    @Override public Bundle call(String method, String arg, Bundle extras) {
      assertEquals("android:deleteDocument", method);
      deleted = extras.getParcelable("uri");
      return new Bundle();
    }
  }

  @Test public void onlyDeletesVerifiedChildAndChecksAgainAfterConfirmation() throws Exception {
    Application ctx = RuntimeEnvironment.getApplication();
    ContentResolver resolver = ctx.getContentResolver();
    Library provider = Robolectric.setupContentProvider(Library.class,"books.test");
    Uri root = buildTreeDocumentUri("books.test","root");
    Uri target = buildDocumentUriUsingTree(root,"target");
    SharedPreferences prefs = ctx.getSharedPreferences("vox",0);
    prefs.edit().putString("tree",root.toString()).putString("t1","Book").putLong("bytes1",123).commit();
    SavedBook book = SavedBook.inspect(resolver,prefs,"1");
    assertEquals(target,book.folder);
    provider.extra = true;
    assertThrows(IOException.class, () -> book.delete(resolver,prefs,"1"));
    assertNull(provider.deleted);
    provider.extra = false;
    prefs.edit().putString("savedFolder1",buildDocumentUriUsingTree(root,"sibling").toString()).commit();
    assertThrows(IOException.class, () -> book.delete(resolver,prefs,"1"));
    assertNull(provider.deleted);
    prefs.edit().putString("savedFolder1",target.toString()).commit();
    book.delete(resolver,prefs,"1");
    assertEquals(target, provider.deleted);
  }
}
