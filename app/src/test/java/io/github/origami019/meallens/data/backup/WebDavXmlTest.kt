package io.github.origami019.meallens.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebDavXmlTest {
    @Test
    fun parsesNamespacedMultiStatusResources() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/dav/MealLens/backups/2026/a.clb</d:href>
                <d:propstat>
                  <d:prop>
                    <d:getcontentlength>12345</d:getcontentlength>
                    <d:getlastmodified>Fri, 07 Nov 2026 00:00:00 GMT</d:getlastmodified>
                  </d:prop>
                </d:propstat>
              </d:response>
            </d:multistatus>
        """.trimIndent()

        val resources = WebDavXml.parseMultiStatus(xml)

        assertEquals(1, resources.size)
        assertEquals("/dav/MealLens/backups/2026/a.clb", resources.single().href)
        assertEquals(12345L, resources.single().contentLength)
        assertEquals("Fri, 07 Nov 2026 00:00:00 GMT", resources.single().lastModified)
    }

    @Test
    fun missingLengthIsNull() {
        val xml = """
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/dav/MealLens/backups/2026/a.clb</d:href>
              </d:response>
            </d:multistatus>
        """.trimIndent()

        val resource = WebDavXml.parseMultiStatus(xml).single()

        assertNull(resource.contentLength)
        assertNull(resource.lastModified)
    }
}
