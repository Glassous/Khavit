package com.glassous.khavit.ui

object HtmlMailRenderer {

    private val REMOTE_SRC_REGEX = Regex(
        """(<img\b[^>]*?)\bsrc\s*=\s*(["'])(https?://[^"']+)\2""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val SCRIPT_REGEX = Regex(
        """<script\b[^>]*>[\s\S]*?</script>""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val ON_EVENT_REGEX = Regex(
        """\s+on[a-z]+\s*=\s*(["'])[\s\S]*?\1""",
        setOf(RegexOption.IGNORE_CASE),
    )

    data class ProcessedHtml(
        val html: String,
        val blockedRemoteImages: Boolean,
    )

    fun process(rawHtml: String, allowRemoteImages: Boolean, darkMode: Boolean): ProcessedHtml {
        var blocked = false
        var cleaned = rawHtml
            .replace(SCRIPT_REGEX, "")
            .replace(ON_EVENT_REGEX, "")

        if (!allowRemoteImages) {
            cleaned = REMOTE_SRC_REGEX.replace(cleaned) { match ->
                blocked = true
                "${match.groupValues[1]}data-blocked-src=${match.groupValues[2]}${match.groupValues[3]}${match.groupValues[2]}"
            }
        }

        val textColor = if (darkMode) "#e8ecf3" else "#0f1520"
        val bgColor = if (darkMode) "#151a22" else "#ffffff"
        val linkColor = if (darkMode) "#6d8bff" else "#2f5bea"
        val quoteBorder = if (darkMode) "#35404f" else "#cfd6e2"
        val mutedColor = if (darkMode) "#a7b0bd" else "#5a6474"

        val wrapped = """
            <!doctype html>
            <html lang="zh-CN">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0">
              <style>
                * { box-sizing: border-box; }
                html, body {
                  margin: 0;
                  padding: 0;
                  background: $bgColor;
                  color: $textColor;
                  font-family: -apple-system, BlinkMacSystemFont, "Noto Sans SC", "Roboto", sans-serif;
                  font-size: 14.5px;
                  line-height: 1.65;
                  word-wrap: break-word;
                  overflow-wrap: break-word;
                }
                body { padding: 4px 0 12px; }
                img { max-width: 100%; height: auto; border-radius: 6px; }
                a { color: $linkColor; text-decoration: none; }
                blockquote {
                  margin: 10px 0;
                  padding: 2px 0 2px 12px;
                  border-left: 3px solid $quoteBorder;
                  color: $mutedColor;
                }
                pre, code {
                  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
                  font-size: 12.5px;
                  overflow-x: auto;
                }
                table { max-width: 100% !important; border-collapse: collapse; }
              </style>
            </head>
            <body>$cleaned</body>
            </html>
        """.trimIndent()

        return ProcessedHtml(wrapped, blocked)
    }

    fun plainTextToHtml(text: String, darkMode: Boolean): ProcessedHtml {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br>")
        return process("<div>$escaped</div>", allowRemoteImages = true, darkMode = darkMode)
    }
}
