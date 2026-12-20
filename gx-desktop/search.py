from urllib.parse import urlencode

ENGINES = {
    'Google': ('https://www.google.com/search', 'q'),
    'Bing': ('https://www.bing.com/search', 'q'),
    'DuckDuckGo': ('https://duckduckgo.com/', 'q'),
    'Brave Search': ('https://search.brave.com/search', 'q'),
    'Yahoo': ('https://search.yahoo.com/search', 'p'),
    'Wikipedia': ('https://en.wikipedia.org/w/index.php', 'search'),
}

def search_url(engine, text):
    endpoint, parameter = ENGINES[engine]
    return endpoint + '?' + urlencode({parameter: text})
