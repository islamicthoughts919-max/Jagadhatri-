package com.example.ui.web

import com.example.data.ExtractedItemType
import com.example.data.ExtractedZee5Link
import com.example.data.Zee5UrlGuard
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Strictly read-only DOM & structured-data link reader for official ZEE5 pages.
 * Captures episode titles, official ZEE5 card thumbnails, and badge/date metadata
 * so Android TV & mobile views can render native ZEE5-style episode cards.
 */
object Zee5EpisodeExtractor {

    val READ_ONLY_SCAN_JS: String = """
        (function() {
            try {
                var seen = {};
                var out = [];

                var pickImgUrl = function(container) {
                    if (!container) return '';
                    var img = container.querySelector('img');
                    if (!img) return '';
                    var candidates = [
                        img.currentSrc,
                        img.src,
                        img.getAttribute('data-src'),
                        img.getAttribute('data-original'),
                        img.getAttribute('data-lazy-src')
                    ];
                    var srcset = img.getAttribute('srcset') || '';
                    if (srcset) {
                        var firstSrc = srcset.split(',')[0].trim().split(' ')[0];
                        candidates.push(firstSrc);
                    }
                    for (var c = 0; c < candidates.length; c++) {
                        var u = (candidates[c] || '').trim();
                        if (u.indexOf('https://') === 0 && u.indexOf('data:') !== 0 && u.indexOf('blank') === -1) {
                            return u;
                        }
                    }
                    return '';
                };

                var anchors = document.querySelectorAll('a[href]');
                for (var i = 0; i < anchors.length && out.length < 180; i++) {
                    var a = anchors[i];
                    var href = a.href;
                    if (!href || href.indexOf('https://') !== 0) continue;
                    if (href.indexOf('zee5.com') === -1) continue;
                    if (href.indexOf('/tv-shows/') === -1) continue;
                    var cleanHref = href.split('#')[0];
                    if (seen[cleanHref]) continue;
                    seen[cleanHref] = true;

                    var card = a.closest('article, li, [class*="card"], [class*="episode"], [class*="Card"], [class*="Episode"], [class*="tray"], [class*="item"]');
                    var text = (a.getAttribute('aria-label') || a.getAttribute('title') || a.innerText || '').replace(/\s+/g, ' ').trim();
                    if (!text) {
                        var img = a.querySelector('img[alt]') || (card ? card.querySelector('img[alt]') : null);
                        if (img && img.alt) text = img.alt.trim();
                    }
                    var meta = card ? (card.innerText || '').replace(/\s+/g, ' ').trim().slice(0, 160) : '';
                    var thumb = pickImgUrl(a) || pickImgUrl(card);
                    out.push({ u: cleanHref, t: text.slice(0, 120), m: meta, i: thumb.slice(0, 420) });
                }

                // Also read official __NEXT_DATA__ episode items if DOM cards are still hydrating
                var nextEl = document.getElementById('__NEXT_DATA__');
                if (nextEl && nextEl.textContent && out.length < 40) {
                    try {
                        var root = JSON.parse(nextEl.textContent);
                        var queue = [root];
                        var visited = 0;
                        while (queue.length > 0 && visited < 450 && out.length < 180) {
                            visited++;
                            var node = queue.shift();
                            if (!node || typeof node !== 'object') continue;
                            if (Array.isArray(node)) {
                                for (var k = 0; k < node.length; k++) queue.push(node[k]);
                                continue;
                            }
                            var slug = node.slug || node.seo_url || node.web_url || '';
                            if (typeof slug === 'string' && slug.indexOf('tv-shows/') !== -1) {
                                var fullUrl = slug.indexOf('https://') === 0
                                    ? slug
                                    : ('https://www.zee5.com/' + slug.replace(/^\/+/, ''));
                                fullUrl = fullUrl.split('#')[0];
                                if (!seen[fullUrl]) {
                                    seen[fullUrl] = true;
                                    var title = (node.title || node.original_title || node.name || '').toString().trim();
                                    var imgObj = node.image || node.list_image || node.cover_image || '';
                                    var imgUrl = '';
                                    if (typeof imgObj === 'string' && imgObj.indexOf('https://') === 0) {
                                        imgUrl = imgObj;
                                    } else if (imgObj && typeof imgObj === 'object') {
                                        imgUrl = imgObj.list || imgObj.cover || imgObj.app_cover || '';
                                    }
                                    var durSec = Number(node.duration || 0);
                                    var durStr = durSec >= 60 ? (Math.round(durSec / 60) + 'm') : '';
                                    var releaseDate = (node.release_date || node.broadcast_date || '').toString().slice(0, 10);
                                    var biz = (node.business_type || '').toString();
                                    var metaStr = [releaseDate, durStr, biz].filter(Boolean).join(' ');
                                    out.push({
                                        u: fullUrl,
                                        t: title.slice(0, 120),
                                        m: metaStr.slice(0, 160),
                                        i: (imgUrl && imgUrl.indexOf('https://') === 0) ? imgUrl.slice(0, 420) : ''
                                    });
                                }
                            }
                            var keys = Object.keys(node);
                            for (var m = 0; m < keys.length; m++) {
                                var val = node[keys[m]];
                                if (val && typeof val === 'object') queue.push(val);
                            }
                        }
                    } catch (e2) {}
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
                val thumbUrl = obj.optString("i", "").takeIf { it.isNotBlank() }
                if (!seenUrls.add(url)) continue
                val classified = Zee5UrlGuard.classifyExtractedLink(url, title, cardMeta, thumbUrl)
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
