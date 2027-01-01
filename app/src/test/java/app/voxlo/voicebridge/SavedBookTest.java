package app.voxlo.voicebridge;

import static org.junit.Assert.*;
import java.io.IOException;
import org.junit.Test;

public class SavedBookTest {
  @Test public void acceptsBookwaveChaptersAndOptionalCover() throws Exception {
    SavedBook book = new SavedBook(null, "Name (1)", 42);
    book.add("a", "001 - Name (1).mp3", "audio/mpeg", 24);
    book.add("b", "002 - Name (1).m4b", "audio/mp4", 18);
    book.add("art", "cover.jpg", "image/jpeg", 8);
    book.validate();
    assertEquals(2, book.tracks);
    assertTrue(book.cover);
  }
  @Test public void blocksUnknownOrChangedFiles() throws Exception {
    SavedBook book = new SavedBook(null, "Name", 42);
    assertThrows(IOException.class, book::validate);
    book.add("a", "001 - Name.mp3", "audio/mpeg", 41);
    assertThrows(IOException.class, book::validate);
    assertThrows(IOException.class, () -> book.add("a2","001 - Other.mp3","audio/mpeg",1));
    assertThrows(IOException.class, () -> book.add("b","notes.txt","text/plain",1));
    assertThrows(IOException.class, () -> book.add("c","cover.jpg","vnd.android.document/directory",1));
    assertThrows(IOException.class, () -> book.add("d","002 - Name.mp3","audio/mpeg",-1));
  }
}
