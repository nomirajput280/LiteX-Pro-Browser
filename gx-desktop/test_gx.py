from urllib.parse import urlsplit,parse_qs
from database import BrowserDatabase
from styles import speed_dial
from search import ENGINES,search_url
for name,(endpoint,key) in ENGINES.items():
    q="پاکستان + a&b"
    u=urlsplit(search_url(name,q))
    assert u.scheme=="https" and parse_qs(u.query)=={key:[q]}
    assert endpoint in speed_dial(name) and "Nexora Tech" in speed_dial(name)
db=BrowserDatabase(":memory:")
assert not db.add_bookmark("bad","javascript:alert(1)")
assert db.add_bookmark("GX","https://gx.nexoratech.xyz/")
assert not db.add_bookmark("GX","https://gx.nexoratech.xyz/")
db.add_history("Home","about:blank")
assert not db.get_history()
db.save_notes("نوٹس")
assert db.get_notes()=="نوٹس"
db.conn.close()
