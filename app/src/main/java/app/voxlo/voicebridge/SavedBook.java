package app.voxlo.voicebridge;

import static android.provider.DocumentsContract.*;

import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Only a verified, dedicated Bookwave child folder can be removed. */
final class SavedBook {
  final Uri folder;
  final String name;
  final Map<String,String> files = new HashMap<>();
  final long expected;
  long bytes;
  int tracks;
  boolean cover;
  private final Pattern audio;

  SavedBook(Uri folder, String name, long expected) {
    this.folder = folder;
    this.name = name;
    this.expected = expected;
    audio = Pattern.compile("[0-9]{3,} - " + Pattern.quote(name)
        + "\\.(mp3|m4b|m4a|ogg|opus|flac|wav|aac)", Pattern.CASE_INSENSITIVE);
  }

  void add(String key, String file, String type, long size) throws IOException {
    if (file == null || key == null || type == null || Document.MIME_TYPE_DIR.equals(type)
        || size < 0 || files.put(key, file + "/" + size) != null) throw mismatch();
    if ("cover.jpg".equals(file) && !cover) cover = true;
    else if (audio.matcher(file).matches()) {
      tracks++;
      bytes = Math.addExact(bytes, size);
    } else throw mismatch();
  }

  void validate() throws IOException {
    if (tracks == 0 || bytes <= 0 || bytes != expected) throw mismatch();
  }

  private static IOException mismatch() {
    return new IOException("The folder doesn’t match the saved download. Check the files in your file manager.");
  }

  private static Cursor children(ContentResolver r, Uri dir, String... columns) throws IOException {
    Cursor c = r.query(buildChildDocumentsUriUsingTree(dir, getDocumentId(dir)), columns, null, null, null);
    if (c == null) throw new IOException("Cannot read the download folder.");
    if (c.getExtras().getBoolean(EXTRA_LOADING) || c.getExtras().containsKey(EXTRA_ERROR)) {
      c.close();
      throw new IOException("Folder contents unavailable. Try again later.");
    }
    return c;
  }

  static SavedBook inspect(ContentResolver r, SharedPreferences p, String id) throws IOException {
    String stored = p.getString("savedFolder" + id, null);
    String tree = stored != null ? stored : p.getString("tree", null);
    if (tree == null) throw new IOException("Select your original download folder in Download settings.");
    Uri location = Uri.parse(tree);
    String rootId = getTreeDocumentId(location);
    Uri root = buildDocumentUriUsingTree(location, rootId);
    String name = Catalog.clean(p.getString("t" + id, ""));
    Uri match = null;
    // Older releases stored only the title and byte count, never a provider document ID.
    try (Cursor c = children(r, root, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)) {
      while (c.moveToNext()) {
        if (!name.equals(c.getString(1)) || !Document.MIME_TYPE_DIR.equals(c.getString(2))) continue;
        if (match != null || rootId.equals(c.getString(0))) throw mismatch();
        match = buildDocumentUriUsingTree(root, c.getString(0));
      }
    }
    if (match == null || (stored != null && !match.equals(location))) throw mismatch();
    SavedBook book = new SavedBook(match, name, p.getLong("bytes" + id, -1));
    try (Cursor c = children(r, match, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE)) {
      while (c.moveToNext()) {
        if (c.isNull(3)) throw mismatch();
        book.add(c.getString(0), c.getString(1), c.getString(2), c.getLong(3));
      }
    }
    book.validate();
    return book;
  }

  void delete(ContentResolver r, SharedPreferences p, String id) throws IOException {
    SavedBook check = inspect(r, p, id);
    if (!folder.equals(check.folder) || !files.equals(check.files)) throw mismatch();
    if (!deleteDocument(r, folder)) throw new IOException("Your storage provider declined deletion.");
  }
}
