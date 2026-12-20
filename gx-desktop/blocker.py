from PyQt6.QtWebEngineCore import QWebEngineUrlRequestInterceptor, QWebEngineUrlRequestInfo

DOMAINS = frozenset("""google-analytics.com bat.bing.com analytics.tiktok.com hotjar.com clarity.ms doubleclick.net googlesyndication.com googleadservices.com adnxs.com ads.yahoo.com amazon-adsystem.com taboola.com outbrain.com popads.net propellerads.com scorecardresearch.com criteo.com pubmatic.com rubiconproject.com zedo.com moatads.com adroll.com advertising.com exponential.com""".split())


class NexusRequestInterceptor(QWebEngineUrlRequestInterceptor):
    adblock_enabled = True
    data_saver_enabled = False
    blocked_count = 0

    def interceptRequest(self, info):
        if info.resourceType() == QWebEngineUrlRequestInfo.ResourceType.ResourceTypeMainFrame:
            return
        labels = info.requestUrl().host().lower().rstrip('.').split('.')
        if self.adblock_enabled and any('.'.join(labels[i:]) in DOMAINS for i in range(len(labels))):
            self.blocked_count += 1
            info.block(True)
        elif self.data_saver_enabled:
            types = QWebEngineUrlRequestInfo.ResourceType
            if info.resourceType() in (types.ResourceTypeImage, types.ResourceTypeMedia):
                info.block(True)
