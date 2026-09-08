package com.litex.pro.utils

/**
 * Stronger Ad Blocker - Common ad & tracker domains
 * Can be expanded with EasyList later
 */
object AdBlocker {

    private val adHosts = setOf(
        // Google
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com", "tpc.googlesyndication.com",
        "googleads.g.doubleclick.net", "ad.doubleclick.net", "g.doubleclick.net",
        "partner.googleadservices.com", "www.googleadservices.com",

        // Facebook / Meta
        "facebook.com/tr", "connect.facebook.net", "facebook.net",
        "fbcdn.net", "fbevents.js",

        // Common Ad Networks
        "adnxs.com", "advertising.com", "adsrvr.org", "adform.net",
        "adtechus.com", "advertising.com", "adbrn.com", "adition.com",
        "adsafeprotected.com", "adsrvr.org", "adsymptotic.com",
        "amazon-adsystem.com", "aax.amazon-adsystem.com",
        "outbrain.com", "taboola.com", "taboola.com", "trc.taboola.com",
        "criteo.com", "criteo.net", "casalemedia.com",
        "pubmatic.com", "rubiconproject.com", "openx.net",
        "scorecardresearch.com", "quantserve.com", "quantcast.com",
        "moatads.com", "moatpixel.com", "yieldmo.com",
        "sharethrough.com", "sovrn.com", "lijit.com",
        "bidswitch.net", "rlcdn.com", "bluekai.com",
        "exelator.com", "krxd.net", "demdex.net",
        "everesttech.net", "agkn.com", "mathtag.com",
        "turn.com", "contextweb.com", "admob.com",

        // Analytics / Trackers often blocked with ads
        "google-analytics.com", "googletagmanager.com", "googletagservices.com",
        "hotjar.com", "clarity.ms", "segment.io", "mixpanel.com",
        "amplitude.com", "newrelic.com", "nr-data.net",

        // Others
        "popads.net", "popcash.net", "propellerads.com", "adsterra.com",
        "exoclick.com", "juicyads.com", "trafficjunky.com",
        "adskeeper.com", "mgid.com", "revcontent.com"
    )

    fun isAd(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return adHosts.any { lower.contains(it) }
    }

    fun isAdHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val lower = host.lowercase()
        return adHosts.any { lower.contains(it) || lower.endsWith(it) }
    }
}
