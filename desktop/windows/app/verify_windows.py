"""Smoke test the installed Qt engine, browser navigation and in-memory profile."""
from PySide6.QtCore import QTimer, QUrl


def verify(app, browser):
    if not browser.secret.isOffTheRecord() or browser.normal.isOffTheRecord():
        QTimer.singleShot(0, lambda: app.exit(1))
        return
    tab = browser.new_tab(private=True, home=False)
    if tab.page().profile() != browser.secret or browser.tabs.count() < 2:
        QTimer.singleShot(0, lambda: app.exit(2))
        return
    url = "https://example.com/"
    def loaded(ok):
        if not ok:
            app.exit(3)
            return
        def inspected(title):
            if title == 'Example Domain' and all(row[2] != url for row in browser.db.get_history()):
                app.exit(0)
            else:
                app.exit(4)
        tab.page().runJavaScript("document.title", 0, inspected)
    tab.loadFinished.connect(loaded)
    QTimer.singleShot(75000, lambda: app.exit(5))
    tab.setUrl(QUrl(url))
