package io.github.yashwanthkamireddi.skykeep

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Which apps have an icon of their own on the phone's home screen (EntryActivities.kt), as the
 * person chose on Home. Photos has one unless turned off; Reminders, Notes and Drive open from
 * DroiCloud's own icon unless turned on. The manifest holds those defaults (`android:enabled`),
 * so a choice back to the default is Android's DEFAULT state, not a stored one.
 */
object LauncherIcons {
  enum class Entry(val activity: Class<*>, val default: Boolean) {
    Reminders(RemindersEntryActivity::class.java, false),
    Notes(NotesEntryActivity::class.java, false),
    Photos(PhotosEntryActivity::class.java, true),
    Drive(DriveEntryActivity::class.java, false),
  }

  private fun component(context: Context, entry: Entry) = ComponentName(context, entry.activity)

  /** Whether `entry` has its own icon now. */
  fun shown(context: Context, entry: Entry): Boolean =
    when (context.packageManager.getComponentEnabledSetting(component(context, entry))) {
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
      PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> entry.default
      else -> false
    }

  /**
   * Its own icon shown or taken away. The app keeps running (DONT_KILL_APP); the launcher may
   * take a few seconds to show the change.
   */
  fun set(context: Context, entry: Entry, on: Boolean) {
    val state = when {
      on == entry.default -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
      on -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      else -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
    context.packageManager.setComponentEnabledSetting(component(context, entry), state, PackageManager.DONT_KILL_APP)
  }
}
