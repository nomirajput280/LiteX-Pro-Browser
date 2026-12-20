import sqlite3
from datetime import datetime
from urllib.parse import urlsplit


def web_address(url):
    try:
        parsed = urlsplit(url)
        return parsed.scheme in ('http', 'https') and bool(parsed.hostname)
    except ValueError:
        return False


class BrowserDatabase:
    def __init__(self, db_name="nexus_browser.db"):
        self.conn = sqlite3.connect(db_name)
        self.conn.executescript("""
        CREATE TABLE IF NOT EXISTS history(id INTEGER PRIMARY KEY, title TEXT,url TEXT,visited_at TEXT);
        CREATE TABLE IF NOT EXISTS bookmarks(id INTEGER PRIMARY KEY,title TEXT,url TEXT UNIQUE);
        CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY CHECK(id=1),content TEXT);
        INSERT OR IGNORE INTO notes VALUES(1,'');
        """)

    def add_history(self, title, url):
        if web_address(url):
            with self.conn:
                self.conn.execute("INSERT INTO history(title,url,visited_at) VALUES(?,?,?)",
                                  (title, url, datetime.now().isoformat(timespec='minutes')))

    def get_history(self, limit=100):
        return self.conn.execute("SELECT * FROM history ORDER BY id DESC LIMIT ?", (limit,)).fetchall()

    def clear_history(self):
        with self.conn:
            self.conn.execute("DELETE FROM history")

    def add_bookmark(self, title, url):
        if not web_address(url):
            return False
        with self.conn:
            return self.conn.execute("INSERT OR IGNORE INTO bookmarks(title,url) VALUES(?,?)", (title,url)).rowcount == 1

    def get_bookmarks(self):
        return self.conn.execute("SELECT * FROM bookmarks ORDER BY id DESC").fetchall()

    def delete_bookmark(self, key):
        with self.conn:
            self.conn.execute("DELETE FROM bookmarks WHERE id=?", (key,))

    def get_notes(self):
        return self.conn.execute("SELECT content FROM notes WHERE id=1").fetchone()[0]

    def save_notes(self, text):
        with self.conn:
            self.conn.execute("UPDATE notes SET content=? WHERE id=1", (text,))
