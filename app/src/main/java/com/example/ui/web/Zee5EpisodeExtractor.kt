package com.example.ui.web

import com.example.data.ExtractedItemType
import com.example.data.ExtractedZee5Link
import com.example.data.Zee5UrlGuard
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Strictly read-only DOM link reader for official ZEE5 pages.
 * Never mutates ZEE5 DOM, player state, authentication, or scripts.
 */
object Zee5EpisodeExtractor {

    val READ_ONLY_SCAN_JS: String = """
        (function() {
            try {
                var anchors = document.querySelectorAll('a[href]');
                var seen = {};
                var out = [];
                for (var i = 0; i < anchors.length && out.length < 180; i++) {
                    var a = anchors[i];
                    var href = a.href;
                    if (!href || href.indexOf('https://') !== 0) continue;
                    if (href.indexOf('zee5.com') === -1) continue;
                    if (href.indexOf('/tv-shows/') === -1) continue;
                    var cleanHref = href.split('#')[0];
                    if (seen[cleanHref]) continue;
                    seen[cleanHref] = true;
                    var text = (a.getAttribute('aria-label') || a.getAttribute('title') || a.innerText || '').replace(/\s+/g, ' ').trim();
                    if (!text) {
                        var img = a.querySelector('img[alt]');
                        if (img && img.alt) text = img.alt.trim();
                    }
                    out.push({ u: cleanHref, t: text.slice(0, 120) });
                }
                return JSON.stringify(out);
            } catch (e) {
                return "[]";
            }
        })();
    """.trimIndent()

    fun parseExtractedJson(rawEvalResult: String?): List<ExtractedZee5Link> {
        if (rawEvalResult.isNullOrBlank() || rawEvalResult == "null") return emptyList()
        return runCatching {
            // evaluateJavascript returns a JSON-encoded string literal (quoted string containing JSON)
            val unwrapped = when (val token = JSONTokener(rawEvalResult).nextValue()) {
                is String -> token
                else -> rawEvalResult
            }
            val array = JSONArray(unwrapped)
            val seenUrls = LinkedHashSet<String>()
            val results = ArrayList<ExtractedZee5Link>(array.length())

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("u", "")
                val title = obj.optString("t", "")
                if (!seenUrls.add(url)) continue
                val classified = Zee5UrlGuard.classifyExtractedLink(url, title)
                if (classified != null) {
                    results.add(classified)
                }
            }
            // Sort full episodes first, then serials, then promos/clips
            results.sortedBy { item ->
                when (item.type) {
                    ExtractedItemType.EPISODE -> 0
                    ExtractedItemType.SERIAL -> 1
                    ExtractedItemType.PROMO_OR_CLIP -> 2
                    ExtractedItemType.OTHER -> 3
                }
            }
        }.getOrDefault(emptyList())
    }
}
