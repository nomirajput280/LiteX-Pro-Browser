"""Run inside the packaged app with --verify-renderer."""
from PyQt6.QtCore import QTimer

def verify(app, browser):
    tab = browser.new_tab(home=False)
    state = {'done': False}
    def finish(code):
        if not state['done']:
            state['done'] = True
            app.exit(code)
    def check(ok):
        if not ok:
            finish(1)
            return
        tab.page().runJavaScript("document.title", lambda title: finish(0 if title == 'Renderer check' else 2))
    tab.loadFinished.connect(check)
    QTimer.singleShot(30000, lambda: finish(3))
    tab.setHtml('<title>Renderer check</title><p>Local test</p>')
