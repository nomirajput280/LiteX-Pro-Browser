import sys
from pathlib import Path
from urllib.parse import urlencode, urlsplit

from PyQt6.QtCore import Qt, QUrl, QStandardPaths, QSettings
from PyQt6.QtGui import QAction, QActionGroup
from PyQt6.QtNetwork import QNetworkProxy
from PyQt6.QtWidgets import (QApplication,QMainWindow,QTabWidget,QToolBar,QLineEdit,QDockWidget,
    QWidget,QVBoxLayout,QListWidget,QListWidgetItem,QTextEdit,QPushButton,QFileDialog,QInputDialog,QMessageBox)
from PyQt6.QtWebEngineCore import QWebEnginePage,QWebEngineProfile
from PyQt6.QtWebEngineWidgets import QWebEngineView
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
        self.setWindowTitle("GX Browser | Nexora Tech")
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
        self.downloads.setContextMenuPolicy(Qt.ContextMenuPolicy.CustomContextMenu)
        self.downloads.customContextMenuRequested.connect(self.download_menu)
        self.transfers = {}
        self.notes = QTextEdit()
        self.notes.setPlainText(self.db.get_notes())
        self.notes.textChanged.connect(lambda:self.db.save_notes(self.notes.toPlainText()))
        for name,fn,key in [('Address',self.address.setFocus,'Ctrl+L'),('Close tab',lambda:self.close_tab(self.tabs.currentIndex()),'Ctrl+W'),
                            ('Reload',lambda:self.view().reload(),'F5'),('Save bookmark',self.bookmark,'Ctrl+D'),
                            ('Bookmarks',lambda:self.records(False),'Ctrl+Shift+B'),('History',lambda:self.records(True),'Ctrl+H'),
                            ('Notes',lambda:self.panel('Notes',self.notes),''),
                            ('Downloads',lambda:self.panel('Downloads',self.downloads),'Ctrl+J'),
                            ('WhatsApp',lambda:self.web_panel('WhatsApp','https://web.whatsapp.com'),''),
                            ('Nexora AI',lambda:self.web_panel('Nexora AI','https://ai.nexoratech.xyz'),''),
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
        self.dark=self.toggle(menu,'Dark interface',True,lambda on:self.setStyleSheet(theme(on)))
        self.night=self.toggle(menu,'Night pages',False,self.apply_night)
        self.toggle(menu,'Block tracker hosts',True,lambda on:self.filter('adblock_enabled',on))
        self.toggle(menu,'Block images and media',False,lambda on:self.filter('data_saver_enabled',on))
        self.setStyleSheet(theme(True))
        self.new_tab()

    def toggle(self,menu,name,checked,callback):
        action=QAction(name,self);action.setCheckable(True);action.setChecked(checked)
        action.toggled.connect(callback);menu.addAction(action)
        return action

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
                self.db.clear_history();items.clear()
            elif items.currentItem():
                self.db.delete_bookmark(items.currentItem().data(Qt.ItemDataRole.UserRole)[0]);items.takeItem(items.currentRow())
        btn.clicked.connect(remove);layout.addWidget(btn);self.panel('History' if history else 'Bookmarks',box)

    def download_menu(self, point):
        from PyQt6.QtWidgets import QMenu
        item = self.downloads.itemAt(point)
        request = self.transfers.get(id(item))
        if request is None or request.isFinished():
            return
        menu = QMenu(self)
        toggle = menu.addAction("Resume" if request.isPaused() else "Pause")
        cancel = menu.addAction("Cancel download")
        choice = menu.exec(self.downloads.viewport().mapToGlobal(point))
        if request.isFinished():
            return
        if choice == toggle:
            if request.isPaused():
                request.resume()
            else:
                request.pause()
        elif choice == cancel:
            request.cancel()

    def download(self,request):
        path,_=QFileDialog.getSaveFileName(self,'Save download',Path(request.downloadFileName()).name)
        if not path:request.cancel();return
        dest=Path(path);request.setDownloadDirectory(str(dest.parent));request.setDownloadFileName(dest.name)
        item=QListWidgetItem(self.downloads)
        self.transfers[id(item)] = request
        item.setToolTip("Right-click for download controls")
        def update(*_):
            item.setText(f'{dest.name} · {"Paused" if request.isPaused() else request.state().name.removeprefix("Download")} · {request.receivedBytes():,} bytes')
        request.stateChanged.connect(update);request.receivedBytesChanged.connect(update)
        request.isPausedChanged.connect(update)
        request.isFinishedChanged.connect(lambda *_: self.transfers.pop(id(item), None))
        request.accept();update();self.panel('Downloads',self.downloads)

    def night_style(self,tab,on):
        tab.page().runJavaScript("""(()=>{const id='nexus-night';document.getElementById(id)?.remove();
        if(ON){const s=document.createElement('style');s.id=id;s.textContent='html{background:white;filter:invert(.9) hue-rotate(180deg)} img,video,canvas{filter:invert(1) hue-rotate(180deg)}';document.head.append(s)}})()""".replace('ON','true' if on else 'false'))

    def apply_night(self,on):
        for i in range(self.tabs.count()):self.night_style(self.tabs.widget(i),on)

    def capture(self):
        path,_=QFileDialog.getSaveFileName(self,'Save visible page','GX-capture.png','PNG (*.png)')
        if path and not self.view().grab().save(path,'PNG'):QMessageBox.warning(self,'Capture','Save failed.')

    def pip(self):
        self.view().page().runJavaScript("""(()=>{const v=document.querySelector('video');if(!v||!document.pictureInPictureEnabled)return false;
        (document.pictureInPictureElement?document.exitPictureInPicture():v.requestPictureInPicture()).catch(()=>{});return true})()""",
            lambda found:self.statusBar().showMessage('PiP requested' if found else 'No supported video on this page',3000))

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
    app.setOrganizationName('Nexora Tech')
    app.setApplicationName('GX Browser')
    window=Browser();window.show()
    if '--verify-renderer' in sys.argv:
        from verify_windows import verify
        verify(app, window)
    result=app.exec()
    from PyQt6 import sip
    for view in window.findChildren(QWebEngineView):
        if not sip.isdeleted(view):
            sip.delete(view)
    window.db.conn.close()
    sip.delete(window)
    sys.exit(result)
