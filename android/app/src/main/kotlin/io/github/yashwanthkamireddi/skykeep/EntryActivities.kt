package io.github.yashwanthkamireddi.skykeep

/**
 * One desktop entry is one Android task. Every class here inherits the whole app from
 * [MainActivity] and only differs in the manifest: its own name, icon, label, meta-data and
 * `taskAffinity`. That gives each icon its own back stack and its own Recent Apps card, while
 * the screens, account and sync stay exactly the same.
 */

/** Reminders in its own task. */
class RemindersEntryActivity : MainActivity()

/** Notes in its own task. */
class NotesEntryActivity : MainActivity()

/** The photo library in its own task. */
class PhotosEntryActivity : MainActivity()

/** iCloud Drive in its own task. */
class DriveEntryActivity : MainActivity()
