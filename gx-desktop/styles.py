from html import escape
from search import ENGINES

# Locally drawn shortcut badges. Opening the start page makes no network requests.
SITES = [
    ('Nexora AI', 'ai.nexoratech.xyz', 'AI', '#3456BC'),
    ('Noor360 Pro', 'noor360.pro', 'N', '#047661'),
    ('Facebook', 'www.facebook.com', 'f', '#2059ae'),
    ('Instagram', 'www.instagram.com', '◎', '#a12c68'),
    ('YouTube', 'www.youtube.com', '▶', '#b52434'),
    ('TikTok', 'www.tiktok.com', '♫', '#23323c'),
    ('WhatsApp', 'web.whatsapp.com', '☎', '#176b4c'),
    ('GitHub', 'github.com', 'GH', '#374151'),
    ('AI Markaz', 'aimarkaz.xyz', 'AI', '#4a4596'),
    ('Nexora Office', 'office.nexoratech.xyz', 'R', '#07645b'),
]

def speed_dial(engine):
    endpoint, key = ENGINES[engine]
    cards = ''.join(f'<a href="https://{host}"><b aria-hidden="true" style="background:{color}">{icon}</b>{title}</a>'
                    for title,host,icon,color in SITES)
    return """<!doctype html><html lang="en"><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
    <title>Speed Dial</title><style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;background:radial-gradient(ellipse at top right,#392641,#10131e 65%);color:#fff;font:16px system-ui}main{width:min(740px,92vw);padding:30px 0}h1{font-size:clamp(30px,6vw,58px);letter-spacing:-.055em;margin:.3em 0}.brand{color:#ff97ae;font-weight:600}form{display:flex;gap:6px;margin:26px 0}input,button,a{border-radius:12px;border:0;padding:14px}input{min-width:0;flex:1;font:inherit}button{background:#ff91ab;font-weight:bold;color:#241421}nav{display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:10px}a{background:#242837;color:#fff;text-decoration:none;display:flex;align-items:center;gap:10px}a:hover,a:focus-visible{background:#39384c}b{display:grid;place-items:center;height:32px;width:32px;border-radius:9px;font-size:17px}</style>
    """ + f'<main><span class="brand">Powered by Nexora Tech</span><h1>GX Browser</h1><form action="{endpoint}"><input name="{key}" aria-label="Search {engine}" placeholder="Search {engine}"><button>Search</button></form><nav>{cards}</nav></main></html>'

def theme(dark):
    bg, panel, ink = ('#101320','#202537','#eef1f7') if dark else ('#f5f7fa','#e3e8ef','#172033')
    return f"""QMainWindow,QDockWidget,QToolBar,QTabWidget::pane{{background:{bg};color:{ink}}}
    QLineEdit,QTextEdit,QListWidget,QTabBar::tab,QToolButton,QPushButton{{background:{panel};color:{ink};padding:6px;border:0}}
    QTabBar::tab:selected,QToolButton:checked{{border-bottom:3px solid #ee4167}} QToolBar{{spacing:3px}}"""
