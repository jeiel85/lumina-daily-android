"""스토어 그림을 store-screenshots/2.0 에 만든다. 먼저 단위 시험으로 android/app/build/press 를 뽑아 둔다. 사용: python art/store/make.py"""
import http.server, pathlib, threading, urllib.parse
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "store-screenshots/2.0"
DIRS = {"fonts": pathlib.Path("C:/Windows/Fonts"), "raw": ROOT / "android/app/src/main/res/raw", "build": ROOT / "android/app/build/press"}
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        p = urllib.parse.urlparse(self.path).path.strip("/").split("/")
        f = DIRS[p[0]] / p[1] if len(p) == 2 and p[0] in DIRS else ROOT / ("art/preview" if p[0] == "press.js" else "art/store") / p[0]
        if not f.is_file(): self.send_error(404); return
        self.send_response(200); self.send_header("content-type", {".html": "text/html", ".js": "text/javascript"}.get(f.suffix, "application/octet-stream")); self.end_headers(); self.wfile.write(f.read_bytes())
    def log_message(self, *a): pass
srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
OUT.mkdir(parents=True, exist_ok=True)
with sync_playwright() as pw:
    b = pw.chromium.launch(channel="chrome", args=["--use-angle=d3d11", "--enable-gpu"])
    g = b.new_page(viewport={"width": 1700, "height": 1000})
    g.on("console", lambda m: print(m.text) if "404" not in m.text else None); g.on("pageerror", lambda e: print("오류", e))
    g.goto(f"http://127.0.0.1:{srv.server_port}/store.html"); g.wait_for_function("document.title==='ready'", timeout=60000)
    for i in g.eval_on_selector_all(".s", "a=>a.map(e=>e.id)"):
        g.locator("#" + i).screenshot(path=str(OUT / f"{i}.png")); print(i)
    b.close()
