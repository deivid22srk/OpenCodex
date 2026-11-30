#!/usr/bin/env python3
"""Manual smoke test of the generated `opencodex-gh` against a local mock.

Not part of the app or CI: validates that the shim's `api` / `repo create` /
`repo list` / `pr create` / `auth status` subcommands work end to end.
Run: python3 scripts/opencodex_gh_smoke.py
"""
import json
import os
import subprocess
import sys
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

PORT = 8799
BIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                   "app", "src", "main", "kotlin", "app", "opencodex", "github", "GitHubRuntimeEnv.kt")


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, obj):
        body = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/user":
            self._send(200, {"login": "octocat"})
        elif self.path.startswith("/user/repos"):
            self._send(200, [{"id": 1, "name": "demo", "full_name": "octo/demo"}])
        else:
            self._send(404, {"message": "Not Found"})

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        raw = self.rfile.read(n).decode()
        if self.path == "/user/repos":
            data = json.loads(raw)
            self._send(201, {"id": 2, "name": data["name"], "full_name": "octo/" + data["name"]})
        elif self.path.endswith("/pulls"):
            self._send(201, {"url": "http://127.0.0.1:%d%s" % (PORT, self.path)})
        else:
            self._send(404, {"message": "Not Found"})

    def log_message(self, *a):
        pass


def build_shim(tmp: str) -> str:
    """Extracts the ghShimScript() template from the Kotlin source and renders it."""
    src = open(BIN, encoding="utf-8").read()
    start = src.index('fun ghShimScript(): String = shell(')
    body = src[start:src.index('""".trimIndent() + "\\n",', start)]
    body = body[body.index('"""') + 3:].replace('§', '$')
    body = body.replace('https://api.github.com', 'http://127.0.0.1:%d' % PORT)
    path = os.path.join(tmp, "opencodex-gh")
    with open(path, "w", encoding="utf-8") as f:
        f.write(body)
    os.chmod(path, 0o755)
    return path


def main() -> int:
    server = HTTPServer(("127.0.0.1", PORT), Handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    env = dict(os.environ, GH_TOKEN="fake-token", GITHUB_TOKEN="fake-token")
    with tempfile.TemporaryDirectory() as tmp:
        shim = build_shim(tmp)
        checks = [
            (["auth", "status"], "logado como octocat"),
            (["repo", "create", "meu-repo", "--private"], '"full_name": "octo/meu-repo"'),
            (["repo", "list"], '"full_name": "octo/demo"'),
            (["pr", "create", "--repo", "octo/demo", "--title", "T", "--body", "B"],
             "/repos/octo/demo/pulls"),
            (["api", "user"], '"login": "octocat"'),
        ]
        failures = 0
        for args, needle in checks:
            out = subprocess.run(["sh", shim] + args, env=env, capture_output=True, text=True)
            ok = needle in out.stdout and out.returncode == 0
            print(("PASS" if ok else "FAIL"), "opencodex-gh", " ".join(args))
            if not ok:
                failures += 1
                print("   rc=%s out=%r err=%r" % (out.returncode, out.stdout, out.stderr))
        server.shutdown()
        print("smoke:", "OK" if failures == 0 else "FAILED")
        return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
