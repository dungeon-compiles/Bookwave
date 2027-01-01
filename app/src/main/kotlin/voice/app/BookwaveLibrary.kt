package voice.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import voice.core.common.rootGraphAs
import voice.core.data.folders.AudiobookFolders
import voice.core.data.folders.FolderType
import voice.core.scanner.MediaScanTrigger

@ContributesTo(AppScope::class)
interface BookwaveGraph {
  val downloadMode: voice.core.ui.ThemeModeStore
  val downloadScheme: voice.core.ui.ThemeColorSchemeStore
  val downloadBlack: voice.core.ui.PureBlackStore
  val downloadFolders: AudiobookFolders
  val downloadScanner: MediaScanTrigger
}

object BookwaveLibrary {
  fun importExistingFolder(context: Context) {
    val prefs = context.getSharedPreferences("vox", Context.MODE_PRIVATE)
    val stored = prefs.getString("tree", null) ?: return
    if (stored == prefs.getString("playerRoot", null)) return
    val grant = context.contentResolver.persistedUriPermissions.firstOrNull {
      it.isReadPermission && it.uri.toString() == stored
    }
    if (grant == null) {
      prefs.edit().remove("tree").apply()
      return
    }
    register(context, grant.uri)
  }

  @JvmStatic
  fun register(context: Context, uri: Uri) {
    val prefs = context.getSharedPreferences("vox", Context.MODE_PRIVATE)
    rootGraphAs<BookwaveGraph>().downloadFolders.add(uri, FolderType.Root)
    prefs.edit().putString("playerRoot", uri.toString()).apply()
  }

  @JvmStatic
  fun refresh() {
    Handler(Looper.getMainLooper()).post {
      rootGraphAs<BookwaveGraph>().downloadScanner.scan(restartIfScanning = true)
    }
  }
}
