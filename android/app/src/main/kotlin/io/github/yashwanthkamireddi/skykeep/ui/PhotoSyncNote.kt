package io.github.yashwanthkamireddi.skykeep.ui

import android.content.Context
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

// What the Library says about syncing, and whether it raises its alert by itself.
/**
 * What the Library's second line says about syncing, after its count ("1,614 items • Syncing"):
 * the short word `status`, and, when it is touched, the alert that says more (`title` and
 * `message`) with its one action: `action` runs `onAction` (a plain OK when there is none).
 */
internal class PhotoSyncNote(
  val status: String, val syncing: Boolean, val message: String,
  val action: String? = null, val onAction: (() -> Unit)? = null,
) {
  /** iCloud waits on the person's approval (Advanced Data Protection): the alert rises by itself, unless they said not to. */
  var approval = false
}

/**
 * Whether the Library raises its alert by itself when iCloud waits on an approval: on unless the
 * person chose Don't Remind Me (or turned it off in Settings), after which the Library's second
 * line alone says so. At most once each launch, so it never comes back while they are looking.
 */
internal object ApprovalAlert {
  private fun prefs(context: Context) = context.getSharedPreferences("photos_ui", Context.MODE_PRIVATE)

  fun on(context: Context) = prefs(context).getBoolean("approval_alert", true)

  fun set(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean("approval_alert", on).apply()
    // Turned back on: the next wait on an approval is said again, this launch too.
    if (on) raised = false
  }

  /** Raised already since the app started. */
  var raised = false
}
