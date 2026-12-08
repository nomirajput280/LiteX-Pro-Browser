import sys
from pathlib import Path
from urllib.parse import urlsplit

from PySide6.QtCore import Qt, QUrl, QStandardPaths, QSettings
from PySide6.QtGui import QAction, QActionGroup, QIcon
from PySide6.QtNetwork import QNetworkProxy
from PySide6.QtWidgets import (QApplication,QMainWindow,QTabWidget,QToolBar,QLineEdit,QDockWidget,
    QWidget,QVBoxLayout,QListWidget,QListWidgetItem,QTextEdit,QPushButton,QFileDialog,QInputDialog,QMessageBox)
from PySide6.QtWebEngineCore import QWebEnginePage,QWebEngineProfile
from PySide6.QtWebEngineWidgets import QWebEngineView
from blocker import NexusRequestInterceptor
from database import BrowserDatabase,web_address
from styles import theme, speed_dial
from search import ENGINES, search_url


class Tab(QWebEngineView):
    def __init__(self, window, private):
        super().__init__()
        self.window = window
        self.private = private
        self.setPage(QWebEnginePage(window.secret if private else window.normal,self))

    def createWindow(self, kind):
        return self.window.new_tab(private=self.private, home=False)


class Browser(QMainWindow):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("Nexus GX Pro | RRR Tech")
        self.setWindowIcon(QIcon(str(Path(__file__).resolve().parents[1] / "nexus.ico")))
        self.resize(1280,800)
        path = Path(QStandardPaths.writableLocation(QStandardPaths.StandardLocation.AppDataLocation))
        path.mkdir(parents=True,exist_ok=True)
        self.db = BrowserDatabase(path/'nexus_browser.db')
        self.normal = QWebEngineProfile('Nexus', self)
        self.secret = QWebEngineProfile(self)
        self.blocker = NexusRequestInterceptor(self)
        for profile in [self.normal,self.secret]:
            profile.setUrlRequestInterceptor(self.blocker)
            profile.downloadRequested.connect(self.download)
        self.tabs = QTabWidget()
        self.tabs.setTabsClosable(True)
        self.tabs.setMovable(True)
        self.setCentralWidget(self.tabs)
        self.tabs.tabCloseRequested.connect(self.close_tab)
        self.tabs.currentChanged.connect(self.refresh)
        self.preferences = QSettings()
        self.engine = self.preferences.value('search/engine', 'Google')
        if self.engine not in ENGINES:
            self.engine = 'Google'
        self.nav = self.addToolBar('Navigation')
        for name,fn in [('Back',lambda:self.view().back()),('Forward',lambda:self.view().forward()),
                        ('Reload',lambda:self.view().reload()),('Home',self.home)]:
            self.nav.addAction(name,fn)
        self.address = QLineEdit()
        self.address.setPlaceholderText('Search or enter URL')
        self.address.returnPressed.connect(self.navigate)
        self.nav.addWidget(self.address)
        self.nav.addAction('+ Tab',self.new_tab).setShortcut('Ctrl+T')
        self.nav.addAction('Private',lambda:self.new_tab(private=True)).setShortcut('Ctrl+Shift+N')
        menu = self.menuBar().addMenu('Browser')
        self.dock = QDockWidget(self)
        self.addDockWidget(Qt.DockWidgetArea.LeftDockWidgetArea,self.dock)
        self.dock.hide()
        self.web_panels = {}
        self.downloads = QListWidget()
        self.notes = QTextEdit()
        self.notes.setPlainText(self.db.get_notes())
        self.notes.textChanged.connect(lambda:self.db.save_notes(self.notes.toPlainText()))
        for name,fn,key in [('Address',self.address.setFocus,'Ctrl+L'),('Close tab',lambda:self.close_tab(self.tabs.currentIndex()),'Ctrl+W'),
                            ('Reload',lambda:self.view().reload(),'F5'),('Save bookmark',self.bookmark,'Ctrl+D'),
                            ('Bookmarks',lambda:self.records(False),'Ctrl+Shift+B'),('History',lambda:self.records(True),'Ctrl+H'),
                            ('Notes',lambda:self.panel('Notes',self.notes),''),
                            ('Downloads',lambda:self.panel('Downloads',self.downloads),'Ctrl+J'),
                            ('WhatsApp',lambda:self.web_panel('WhatsApp','https://web.whatsapp.com'),''),
                            ('AI Chat',lambda:self.web_panel('AI Chat','https://duck.ai'),''),
                            ('Screenshot',self.capture,''),('HTTP proxy',self.proxy,''),('Video picture-in-picture',self.pip,'')]:
            act=menu.addAction(name,fn)
            if key: act.setShortcut(key)
        search_menu = menu.addMenu('Default search engine')
        self.engines = QActionGroup(self)
        for name in ENGINES:
            action = search_menu.addAction(name)
            action.setCheckable(True)
            self.engines.addAction(action)
            action.setChecked(name == self.engine)
            action.triggered.connect(lambda checked, selected=name: self.select_engine(selected))
        for name, shortcut, callback in [
            ('Find text', 'Ctrl+F', self.find_text),
            ('Zoom in', 'Ctrl++', lambda: self.zoom(.1)),
            ('Zoom out', 'Ctrl+-', lambda: self.zoom(-.1)),
            ('Actual size', 'Ctrl+0', lambda: self.view().setZoomFactor(1)),
            ('Save page as PDF', 'Ctrl+P', self.pdf),
            ('Full screen', 'F11', lambda: self.showNormal() if self.isFullScreen() else self.showFullScreen()),
        ]:
            menu.addAction(name, callback).setShortcut(shortcut)
        self.dark = self.preference_toggle(menu, 'Dark interface', 'dark', True, lambda on: self.setStyleSheet(theme(on)))
        self.night = self.preference_toggle(menu, 'Night pages', 'night', False, self.apply_night)
        trackers = self.preference_toggle(menu, 'Block tracker hosts', 'trackers', True, lambda on: self.filter('adblock_enabled', on))
        saver = self.preference_toggle(menu, 'Block images and media', 'saveData', False, lambda on: self.filter('data_saver_enabled', on))
        self.resume = self.preference_toggle(menu, 'Restore normal tabs at startup', 'restoreTabs', False, self.change_restore)
        self.blocker.adblock_enabled = trackers.isChecked()
        self.blocker.data_saver_enabled = saver.isChecked()
        self.setStyleSheet(theme(self.dark.isChecked()))
        saved = self.preferences.value('session/urls', [], type=list) if self.resume.isChecked() else []
        for url in saved[:32]:
            if isinstance(url, str) and web_address(url):
                self.new_tab(url=url)
        if not self.tabs.count():
            self.new_tab()

    def preference_toggle(self, menu, label, key, default, callback):
        action = QAction(label, self)
        action.setCheckable(True)
        action.setChecked(self.preferences.value('options/' + key, default, type=bool))

        def changed(on):
            self.preferences.setValue('options/' + key, on)
            callback(on)

        action.toggled.connect(changed)
        menu.addAction(action)
        return action

    def change_restore(self, enabled):
        if not enabled:
            self.preferences.remove('session/urls')

    def closeEvent(self, event):
        if self.resume.isChecked():
            tabs = [self.tabs.widget(i) for i in range(self.tabs.count())]
            urls = [t.url().toString() for t in tabs if not t.private and web_address(t.url().toString())]
            self.preferences.setValue('session/urls', urls[:32])
        super().closeEvent(event)

    def filter(self,attr,on):
        setattr(self.blocker,attr,on)
        self.view().reload()

    def view(self):
        return self.tabs.currentWidget()

    def new_tab(self, checked=False, *,private=False,home=True,url=None):
        tab=Tab(self,private)
        self.tabs.addTab(tab,'Private' if private else 'New tab')
        self.tabs.setCurrentWidget(tab)
        tab.urlChanged.connect(lambda _:self.refresh())
        tab.loadFinished.connect(lambda ok:self.loaded(tab,ok))
        if url: tab.setUrl(QUrl(url))
        elif home: self.home()
        return tab

    def select_engine(self, name):
        self.engine = name
        self.preferences.setValue('search/engine', name)
        for i in range(self.tabs.count()):
            tab = self.tabs.widget(i)
            if tab.url() == QUrl('about:blank') and tab.title() == 'Speed Dial':
                tab.setHtml(speed_dial(name), QUrl('about:blank'))

    def find_text(self):
        term, ok = QInputDialog.getText(self, 'Find on page', 'Text')
        if ok:
            self.view().findText(term)

    def zoom(self, change):
        view = self.view()
        view.setZoomFactor(max(.25, min(5, view.zoomFactor() + change)))

    def pdf(self):
        path, _ = QFileDialog.getSaveFileName(self, 'Save page as PDF', 'Page.pdf', 'PDF (*.pdf)')
        if path:
            self.view().page().printToPdf(path)

    def home(self):
        self.view().setHtml(speed_dial(self.engine),QUrl('about:blank'))

    def refresh(self,*_):
        if self.view():
            url=self.view().url().toString()
            self.address.setText(url if web_address(url) else '')

    def loaded(self,tab,ok):
        i=self.tabs.indexOf(tab)
        if i<0:return
        url=tab.url().toString()
        title=tab.title() if web_address(url) else 'Speed Dial'
        self.tabs.setTabText(i,('Private · ' if tab.private else '')+(title or url)[:30])
        if ok and not tab.private:self.db.add_history(title,url)
        if self.night.isChecked():self.night_style(tab,True)

    def close_tab(self,i):
        tab=self.tabs.widget(i)
        if tab:
            self.tabs.removeTab(i);tab.deleteLater()
        if not self.tabs.count():self.new_tab()

    def navigate(self):
        text=self.address.text().strip()
        if not text:return
        if not web_address(text):
            candidate='https://'+text
            text=candidate if '.' in text and ' ' not in text and '://' not in text and web_address(candidate) else search_url(self.engine,text)
        self.view().setUrl(QUrl(text))

    def web_panel(self,title,url):
        if self.view().private:
            self.new_tab(private=True,url=url)
            return
        if title not in self.web_panels:
            tab=Tab(self,False)
            tab.setUrl(QUrl(url))
            self.web_panels[title]=tab
        self.panel(title,self.web_panels[title])

    def panel(self,title,widget):
        old=self.dock.widget()
        if old is not None and old is not widget:
            old.setParent(None)
            if old not in (self.notes,self.downloads) and old not in self.web_panels.values():old.deleteLater()
        self.dock.setWindowTitle(title);self.dock.setWidget(widget);self.dock.show()

    def bookmark(self):
        saved=self.db.add_bookmark(self.view().title(),self.view().url().toString())
        self.statusBar().showMessage('Bookmark saved' if saved else 'Already saved or internal page',3500)

    def records(self,history):
        box=QWidget();layout=QVBoxLayout(box);items=QListWidget();layout.addWidget(items)
        for row in (self.db.get_history() if history else self.db.get_bookmarks()):
            item=QListWidgetItem(f'{row[1]}\n{row[2]}'+(f'\n{row[3]}' if history else ''))
            item.setData(Qt.ItemDataRole.UserRole,(row[0],row[2]));items.addItem(item)
        items.itemDoubleClicked.connect(lambda item:self.new_tab(url=item.data(Qt.ItemDataRole.UserRole)[1],private=self.view().private))
        btn=QPushButton('Clear history' if history else 'Delete selected bookmark')
        def remove():
            if history:
                if QMessageBox.question(self,'History','Clear saved history?')!=QMessageBox.StandardButton.Yes:return
                self.db.clear_history();self.preferences.remove('session/urls');items.clear()
            elif items.currentItem():
                self.db.delete_bookmark(items.currentItem().data(Qt.ItemDataRole.UserRole)[0]);items.takeItem(items.currentRow())
        btn.clicked.connect(remove);layout.addWidget(btn);self.panel('History' if history else 'Bookmarks',box)

    def download(self,request):
        path,_=QFileDialog.getSaveFileName(self,'Save download',Path(request.downloadFileName()).name)
        if not path:request.cancel();return
        dest=Path(path);request.setDownloadDirectory(str(dest.parent));request.setDownloadFileName(dest.name)
        item=QListWidgetItem(self.downloads)
        def update(*_):
            item.setText(f'{dest.name} · {request.state().name.removeprefix("Download")} · {request.receivedBytes():,} bytes')
        request.stateChanged.connect(update);request.receivedBytesChanged.connect(update)
        request.accept();update();self.panel('Downloads',self.downloads)

    def night_style(self,tab,on):
        tab.page().runJavaScript("""(()=>{const id='nexus-night';document.getElementById(id)?.remove();
        if(ON){const s=document.createElement('style');s.id=id;s.textContent='html{background:white;filter:invert(.9) hue-rotate(180deg)} img,video,canvas{filter:invert(1) hue-rotate(180deg)}';document.head.append(s)}})()""".replace('ON','true' if on else 'false'))

    def apply_night(self,on):
        for i in range(self.tabs.count()):self.night_style(self.tabs.widget(i),on)

    def capture(self):
        path,_=QFileDialog.getSaveFileName(self,'Save visible page','Nexus-capture.png','PNG (*.png)')
        if path and not self.view().grab().save(path,'PNG'):QMessageBox.warning(self,'Capture','Save failed.')

    def pip(self):
        self.view().page().runJavaScript("""(()=>{const v=document.querySelector('video');if(!v||!document.pictureInPictureEnabled)return false;
        (document.pictureInPictureElement?document.exitPictureInPicture():v.requestPictureInPicture()).catch(()=>{});return true})()""",
            0, lambda found:self.statusBar().showMessage('PiP requested' if found else 'No supported video on this page',3000))

    def proxy(self):
        value,ok=QInputDialog.getText(self,'HTTP proxy','Host:port (empty restores direct connection)')
        if not ok:return
        proxy=QNetworkProxy(QNetworkProxy.ProxyType.NoProxy)
        if value.strip():
            try:
                parsed=urlsplit('//'+value.strip())
                if not parsed.hostname or not parsed.port or parsed.username or parsed.path or parsed.query or parsed.fragment:raise ValueError
                proxy=QNetworkProxy(QNetworkProxy.ProxyType.HttpProxy,parsed.hostname,parsed.port)
            except ValueError:
                QMessageBox.warning(self,'Proxy','Enter a valid host and port.');return
        QNetworkProxy.setApplicationProxy(proxy)
        self.statusBar().showMessage('Proxy setting applied to new connections',3000)


if __name__=='__main__':
    app=QApplication(sys.argv)
    app.setOrganizationName('RRR Tech')
    app.setApplicationName('Nexus GX Pro')
    window=Browser();window.show()
    if '--verify-renderer' in sys.argv:
        from verify_windows import verify
        verify(app, window)
    sys.exit(app.exec())
