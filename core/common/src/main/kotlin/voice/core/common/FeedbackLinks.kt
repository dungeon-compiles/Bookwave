package voice.core.common

import android.net.Uri

object FeedbackLinks {
  const val PROJECT = "https://github.com/dungeon-compiles/Bookwave"
  const val QUESTIONS = "$PROJECT/issues"
  const val IDEAS = "$QUESTIONS/new?title=Feature%20request%3A%20"
  const val FAQ = "$PROJECT/blob/bookwave-2.0/README.md#faq"

  fun bugReport(versionName: String): String =
    "$QUESTIONS/new?title=" + Uri.encode("Bookwave $versionName – ")
}
