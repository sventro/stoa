"""Tiny receiver: the browser POSTs rendered PNGs here, this writes them to disk.

The browser is the only rasteriser on this machine (no resvg, no inkscape, no cairosvg), and
passing 20 PNGs back through CDP chat would be megabytes of base64. A local POST is simpler.
"""
import os
import re
from http.server import BaseHTTPRequestHandler, HTTPServer

OUT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".council", "layers", "png"))
os.makedirs(OUT, exist_ok=True)
SAFE = re.compile(r"^[a-z0-9_]+$")


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        name = self.path.split("name=")[-1].strip("/")
        if not SAFE.match(name):
            self.send_response(400)
            self.end_headers()
            return
        length = int(self.headers.get("Content-Length", 0))
        data = self.rfile.read(length)
        with open(os.path.join(OUT, name + ".png"), "wb") as fh:
            fh.write(data)
        self.send_response(200)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(b"ok")
        print(f"saved {name}.png {len(data)} bytes", flush=True)

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "*")
        self.end_headers()

    def log_message(self, *args):
        pass


HTTPServer(("127.0.0.1", 8792), Handler).serve_forever()
