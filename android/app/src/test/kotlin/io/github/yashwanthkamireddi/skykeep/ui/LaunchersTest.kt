package io.github.yashwanthkamireddi.skykeep.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.w3c.dom.Element

/**
 * Each app's launcher entry opens that app's tab, and Skykeep's own entry opens no tab of its
 * own (the person stays where they were). Read from AndroidManifest.xml itself, so an entry added
 * there with a value [tabFor] doesn't know fails here rather than opening Home on a phone.
 */
class LaunchersTest {
  private val android = "http://schemas.android.com/apk/res/android"

  /** Each launcher entry in the manifest (an activity that names an app in its meta-data): its name to that app. */
  private fun aliases(): Map<String, String?> {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val doc = factory.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
    val list = doc.getElementsByTagName("activity")
    return (0 until list.length).map { list.item(it) as Element }.mapNotNull { entry ->
      val meta = entry.getElementsByTagName("meta-data")
      val app = (0 until meta.length).map { meta.item(it) as Element }
        .firstOrNull { it.getAttributeNS(android, "name") == LAUNCHER_APP }?.getAttributeNS(android, "value")
      // MainActivity names no app (its own entry); the others are one task each.
      app?.let { entry.getAttributeNS(android, "name") to it }
    }.toMap()
  }

  @Test fun eachAppsEntryOpensItsTab() {
    assertEquals(
      mapOf(".RemindersEntryActivity" to Tab.Reminders, ".NotesEntryActivity" to Tab.Notes, ".PhotosEntryActivity" to Tab.Photos, ".DriveEntryActivity" to Tab.Drive),
      aliases().mapValues { (_, app) -> tabFor(app) },
    )
  }

  @Test fun eachTabButHomeHasAnEntry() {
    assertEquals(Tab.entries - Tab.Home, aliases().values.map { tabFor(it) })
  }

  /** The manifest's own defaults are LauncherIcons': Photos has its icon, the others only when chosen. */
  @Test fun onlyPhotosHasItsOwnIconUnlessChosen() {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val list = factory.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml")).getElementsByTagName("activity")
    val enabled = (0 until list.length).map { list.item(it) as Element }.associate {
      it.getAttributeNS(android, "name") to (it.getAttributeNS(android, "enabled") != "false")
    }
    for (entry in io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.entries) {
      assertEquals(entry.name, entry.default, enabled[".${entry.activity.simpleName}"])
    }
    assertEquals(listOf("Photos"), io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.entries.filter { it.default }.map { it.name })
  }

  @Test fun skykeepsOwnEntryLeavesTheTabAsItWas() {
    assertNull(tabFor(null))
    assertNull(tabFor(""))
    assertNull(tabFor("home"))
    assertNull(tabFor("calendar"))
    assertNull(tabFor("Notes"))
  }
}
