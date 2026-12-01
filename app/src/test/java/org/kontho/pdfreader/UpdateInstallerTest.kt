package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateInstallerTest {
    @Test fun readsVersionFromName() {
        assertEquals("0.9.7", UpdateInstaller.versionOf("Kontho-PDF-Reader-v0.9.7.apk"))
        assertEquals("0.9.7", UpdateInstaller.versionOf("Kontho-PDF-Reader-v0.9.7 (1).apk"))
        assertNull(UpdateInstaller.versionOf("other.apk"))
    }

    @Test fun picksNewestNewerThanInstalled() {
        val names = listOf("Kontho-PDF-Reader-v0.9.5.apk", "Kontho-PDF-Reader-v0.9.7.apk", "Kontho-PDF-Reader-v0.9.6.apk", "a.pdf")
        assertEquals("Kontho-PDF-Reader-v0.9.7.apk", UpdateInstaller.newest(names, "0.9.6"))
        assertNull(UpdateInstaller.newest(names, "0.9.7"))
    }
}
