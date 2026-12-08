package com.railtrace.mailimporter.mail

import jakarta.mail.Session
import jakarta.mail.internet.MimeBodyPart
import jakarta.mail.internet.MimeMessage
import jakarta.mail.internet.MimeMultipart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Properties

class AngusMailGatewayTest {
    @Test
    fun preservesHtmlRowBoundaries() {
        val html = """
            <table>
              <tr><td>乘车人：张三</td></tr>
              <tr><td>2026年08月10日09:12开，成都东-重庆北，G8681次列车</td></tr>
            </table>
        """.trimIndent()

        val text = AngusMailGateway().htmlToText(html)

        assertTrue(text.contains("张三"))
        assertTrue(text.contains('\n'))
    }

    @Test
    fun readsOnlyPlainPartFromMultipartAlternative() {
        val multipart = MimeMultipart("alternative").apply {
            addBodyPart(MimeBodyPart().apply { setText("plain version") })
            addBodyPart(
                MimeBodyPart().apply {
                    setContent("<p>html version</p>", "text/html; charset=UTF-8")
                },
            )
        }
        val message = MimeMessage(Session.getInstance(Properties())).apply {
            setContent(multipart)
            saveChanges()
        }

        val text = AngusMailGateway().extractBody(message)

        assertEquals("plain version", text.trim())
    }

    @Test
    fun fallsBackToHtmlWhenPlainAlternativeIsEmpty() {
        val multipart = MimeMultipart("alternative").apply {
            addBodyPart(MimeBodyPart().apply { setText("") })
            addBodyPart(
                MimeBodyPart().apply {
                    setContent("<p>html version</p>", "text/html; charset=UTF-8")
                },
            )
        }
        val message = MimeMessage(Session.getInstance(Properties())).apply {
            setContent(multipart)
            saveChanges()
        }

        val text = AngusMailGateway().extractBody(message)

        assertEquals("html version", text.trim())
    }
}
