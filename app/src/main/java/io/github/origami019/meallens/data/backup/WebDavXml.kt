package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.domain.backup.WebDavResource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

object WebDavXml {
    fun parseMultiStatus(xml: String): List<WebDavResource> {
        if (xml.isBlank()) throw WebDavXmlException("服务器返回空 XML")
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isExpandEntityReferences = false
                runCatching {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                }
                runCatching {
                    setFeature("http://xml.org/sax/features/external-general-entities", false)
                }
                runCatching {
                    setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                }
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val responses = document.getElementsByTagNameNS("*", "response")
            buildList {
                for (index in 0 until responses.length) {
                    val response = responses.item(index) as? Element ?: continue
                    val href = firstText(response, "href") ?: continue
                    add(
                        WebDavResource(
                            href = href,
                            contentLength = firstText(response, "getcontentlength")?.toLongOrNull(),
                            lastModified = firstText(response, "getlastmodified"),
                        ),
                    )
                }
            }
        } catch (e: WebDavXmlException) {
            throw e
        } catch (e: Exception) {
            throw WebDavXmlException("无法解析 WebDAV 响应")
        }
    }

    private fun firstText(parent: Element, localName: String): String? {
        val nodes = parent.getElementsByTagNameNS("*", localName)
        if (nodes.length == 0) return null
        return nodes.item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
    }
}

class WebDavXmlException(message: String) : Exception(message)
