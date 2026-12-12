package com.example.ui.web

import com.example.data.ExtractedItemType
import com.example.data.ExtractedZee5Link
import com.example.data.Zee5UrlGuard
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Strictly read-only DOM link reader for official ZEE5 pages.
 * Captures anchor titles plus surrounding card badge text so promos/previews are accurately filtered.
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
                    var card = a.closest('article, li, [class*="card"], [class*="episode"], [class*="Card"], [class*="Episode"]');
                    var meta = card ? (card.innerText || '').replace(/\s+/g, ' ').trim().slice(0, 140) : '';
                    out.push({ u: cleanHref, t: text.slice(0, 120), m: meta });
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
                val cardMeta = obj.optString("m", "")
                if (!seenUrls.add(url)) continue
                val classified = Zee5UrlGuard.classifyExtractedLink(url, title, cardMeta)
                if (classified != null) {
                    results.add(classified)
                }
            }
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
