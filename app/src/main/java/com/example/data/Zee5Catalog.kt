package com.example.data

enum class SerialCategory(val label: String) {
    ALL("All"),
    DRAMA("Drama"),
    FAMILY("Family"),
    ROMANCE("Romance"),
    SUPERNATURAL("Supernatural"),
    HUB("Official Hubs")
}

data class OfficialSerialEntry(
    val id: String,
    val title: String,
    val teluguTitle: String,
    val subtitle: String,
    val category: SerialCategory,
    val url: String,
    val badge: String,
    val zee5ShowId: String? = null,
    val isDirectSeriesPage: Boolean = true
)

data class OfficialShortcut(
    val id: String,
    val label: String,
    val url: String
)

object Zee5Catalog {
    // Default landing page: official Jagadhatri serial page on ZEE5
    const val JAGADHATRI_SHOW_ID = "0-6-4z5414712"
    const val JAGADHATRI_SERIES_URL =
        "https://www.zee5.com/tv-shows/details/jagadhatri/$JAGADHATRI_SHOW_ID"

    const val DEFAULT_START_URL = JAGADHATRI_SERIES_URL
    const val DEFAULT_START_TITLE = "Jagadhatri"

    const val TELUGU_TV_SHOWS_HUB_URL = "https://www.zee5.com/tv-shows/telugu"
    const val TELUGU_REGIONAL_PORTAL_URL = "https://www.zee5.com/te/tv-shows"

    val quickHubShortcuts: List<OfficialShortcut> = listOf(
        OfficialShortcut(
            id = "jagadhatri_all",
            label = "Jagadhatri",
            url = JAGADHATRI_SERIES_URL
        ),
        OfficialShortcut(
            id = "telugu_tv",
            label = "All Telugu Serials",
            url = TELUGU_TV_SHOWS_HUB_URL
        ),
        OfficialShortcut(
            id = "telugu_portal",
            label = "తెలుగు Portal",
            url = TELUGU_REGIONAL_PORTAL_URL
        ),
        OfficialShortcut(
            id = "latest_episodes",
            label = "Latest Episodes",
            url = Zee5UrlGuard.buildTeluguSearchUrl("Zee Telugu Full Episode")
        )
    )

    val officialTeluguSerials: List<OfficialSerialEntry> = listOf(
        OfficialSerialEntry(
            id = "jagadhatri",
            title = "Jagadhatri",
            teluguTitle = "జగద్ధాత్రి",
            subtitle = "Secret officer balancing family duties & undercover missions",
            category = SerialCategory.DRAMA,
            url = JAGADHATRI_SERIES_URL,
            badge = "Featured",
            zee5ShowId = JAGADHATRI_SHOW_ID
        ),
        OfficialSerialEntry(
            id = "nindu_noorella_saavasam",
            title = "Nindu Noorella Saavasam",
            teluguTitle = "నిండు నూరేళ్ళ సావాసం",
            subtitle = "Emotional family drama following Amarendra & Bhagamati",
            category = SerialCategory.FAMILY,
            url = "https://www.zee5.com/tv-shows/details/nindu-noorella-savaasam/0-6-4357",
            badge = "Prime Time",
            zee5ShowId = "0-6-4357"
        ),
        OfficialSerialEntry(
            id = "meghasandesam",
            title = "Meghasandesam",
            teluguTitle = "మేఘసందేశం",
            subtitle = "Intertwined destinies of Gagan and Bhoomi through family intrigue",
            category = SerialCategory.ROMANCE,
            url = "https://www.zee5.com/tv-shows/details/meghasandesam/0-6-4z5573866",
            badge = "Popular",
            zee5ShowId = "0-6-4z5573866"
        ),
        OfficialSerialEntry(
            id = "prema_entha_madhuram",
            title = "Prema Entha Madhuram",
            teluguTitle = "ప్రేమ ఎంత మధురం",
            subtitle = "Beloved romantic saga of Arya & Anu across generations",
            category = SerialCategory.ROMANCE,
            url = "https://www.zee5.com/tv-shows/details/prema-entha-madhuram/0-6-2342",
            badge = "Classic Hit",
            zee5ShowId = "0-6-2342"
        ),
        OfficialSerialEntry(
            id = "trinayani",
            title = "Trinayani",
            teluguTitle = "త్రినయని",
            subtitle = "Supernatural drama of a woman gifted with visions of the future",
            category = SerialCategory.SUPERNATURAL,
            url = "https://www.zee5.com/tv-shows/details/trinayani/0-6-2917",
            badge = "Mystery",
            zee5ShowId = "0-6-2917"
        ),
        OfficialSerialEntry(
            id = "lakshmi_nivasam",
            title = "Lakshmi Nivasam",
            teluguTitle = "లక్ష్మీ నివాసం",
            subtitle = "Lakshmi and Srinivas strive to hold their family dreams together",
            category = SerialCategory.FAMILY,
            url = Zee5UrlGuard.buildTeluguSearchUrl("Lakshmi Nivasam Telugu"),
            badge = "Zee Telugu",
            isDirectSeriesPage = false
        ),
        OfficialSerialEntry(
            id = "kalavaari_kodalu",
            title = "Kalavaari Kodalu Kanakamahalakshmi",
            teluguTitle = "కలవారి కోడలు కనకమహాలక్ష్మి",
            subtitle = "A resilient bride navigating unexpected family trials",
            category = SerialCategory.DRAMA,
            url = Zee5UrlGuard.buildTeluguSearchUrl("Kalavaari Kodalu Kanakamahalakshmi"),
            badge = "Zee Telugu",
            isDirectSeriesPage = false
        ),
        OfficialSerialEntry(
            id = "chamanthi",
            title = "Chamanthi",
            teluguTitle = "చామంతి",
            subtitle = "A young woman's determined journey in the city for her mother",
            category = SerialCategory.DRAMA,
            url = Zee5UrlGuard.buildTeluguSearchUrl("Chamanthi Telugu Serial"),
            badge = "Zee Telugu",
            isDirectSeriesPage = false
        ),
        OfficialSerialEntry(
            id = "ummadi_kutumbam",
            title = "Ummadi Kutumbam",
            teluguTitle = "ఉమ్మడి కుటుంబం",
            subtitle = "Joint-family bonds tested under matriarch Ananda Bhairavi",
            category = SerialCategory.FAMILY,
            url = Zee5UrlGuard.buildTeluguSearchUrl("Ummadi Kutumbam Telugu"),
            badge = "Zee Telugu",
            isDirectSeriesPage = false
        ),
        OfficialSerialEntry(
            id = "telugu_all_hub",
            title = "ZEE5 Telugu TV Shows Hub",
            teluguTitle = "అన్ని తెలుగు సీరియల్స్",
            subtitle = "Browse the full official ZEE5 Telugu serial catalog directly",
            category = SerialCategory.HUB,
            url = TELUGU_TV_SHOWS_HUB_URL,
            badge = "Official Hub",
            isDirectSeriesPage = true
        )
    )
}
