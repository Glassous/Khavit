package com.glassous.khavit.util

import com.glassous.khavit.data.AuthVerdict
import com.glassous.khavit.data.Email
import com.glassous.khavit.data.EmailAuthResults
import java.time.Instant

object AuthResultsParser {

    private fun extractVerdict(header: String, mechanism: String): AuthVerdict {
        val match = Regex("\\b$mechanism\\s*=\\s*([a-z]+)", RegexOption.IGNORE_CASE).find(header)
            ?: return AuthVerdict.NONE
        return when (match.groupValues[1].lowercase()) {
            "pass" -> AuthVerdict.PASS
            "fail", "permerror", "reject" -> AuthVerdict.FAIL
            "softfail", "neutral", "temperror" -> AuthVerdict.SOFTFAIL
            else -> AuthVerdict.NONE
        }
    }

    /**
     * 解析邮件的 Authentication-Results / Received-SPF 头，提取 SPF / DKIM / DMARC 状态。
     */
    fun parse(email: Email?): EmailAuthResults? {
        if (email == null) return null
        val raw = email.headerAuthResults?.takeIf { it.isNotBlank() }
            ?: email.headers.firstOrNull { it.name.equals("authentication-results", ignoreCase = true) }?.value
            ?: ""
        val spfRaw = email.headerReceivedSpf?.takeIf { it.isNotBlank() }
            ?: email.headers.firstOrNull { it.name.equals("received-spf", ignoreCase = true) }?.value
            ?: ""

        if (raw.isBlank() && spfRaw.isBlank()) return null

        var spf = extractVerdict(raw, "spf")
        if (spf == AuthVerdict.NONE && spfRaw.isNotBlank()) {
            spf = when {
                Regex("^\\s*pass\\b", RegexOption.IGNORE_CASE).containsMatchIn(spfRaw) -> AuthVerdict.PASS
                Regex("^\\s*fail\\b", RegexOption.IGNORE_CASE).containsMatchIn(spfRaw) -> AuthVerdict.FAIL
                Regex("^\\s*(softfail|neutral)\\b", RegexOption.IGNORE_CASE).containsMatchIn(spfRaw) -> AuthVerdict.SOFTFAIL
                else -> AuthVerdict.NONE
            }
        }
        val dkim = extractVerdict(raw, "dkim")
        val dmarc = extractVerdict(raw, "dmarc")
        if (spf == AuthVerdict.NONE && dkim == AuthVerdict.NONE && dmarc == AuthVerdict.NONE) return null

        return EmailAuthResults(
            spf = spf,
            dkim = dkim,
            dmarc = dmarc,
            raw = raw.ifBlank { spfRaw },
        )
    }

    /**
     * 将邮件头和正文拼成基础 .eml 内容（当服务端未提供原始 blobId 时兜底）。
     */
    fun buildFallbackEml(email: Email): String {
        val from = email.from.joinToString(", ") { a ->
            if (!a.name.isNullOrBlank()) "${a.name} <${a.email}>" else a.email
        }
        val to = email.to.joinToString(", ") { a ->
            if (!a.name.isNullOrBlank()) "${a.name} <${a.email}>" else a.email
        }
        val body = email.bodyValues.values.joinToString("\n\n") { it.value }
            .ifBlank { email.preview }
        val date = email.receivedAt ?: email.sentAt ?: Instant.now().toString()
        val msgId = email.messageId.firstOrNull() ?: "<${email.id}@khavit.local>"
        return listOf(
            "From: $from",
            "To: $to",
            "Subject: ${email.subject.orEmpty()}",
            "Date: $date",
            "Message-ID: $msgId",
            "MIME-Version: 1.0",
            "Content-Type: text/plain; charset=\"utf-8\"",
            "",
            body,
        ).joinToString("\r\n")
    }
}
