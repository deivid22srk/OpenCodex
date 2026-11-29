#!/usr/bin/env python3
"""Smoke test of the real `codex app-server` JSONL protocol.

Usage:
  python3 scripts/local_app_server_smoke.py [path/to/codex-binary]

Runs the official aarch64-musl binary locally (no Android device required),
sends exactly the requests the Kotlin CodexClient sends, and asserts the
responses. Useful to validate the protocol after upgrading the pinned Codex.
"""
import json, os, subprocess, sys, tempfile, time

BIN = sys.argv[1] if len(sys.argv) > 1 else "./codex-aarch64-unknown-linux-musl"
if not os.path.exists(BIN):
    sys.exit("Informe o caminho do binário codex (*-aarch64-unknown-linux-musl).")

root = tempfile.mkdtemp(prefix="opencodex-smoke-")
home = os.path.join(root, "home")
os.makedirs(os.path.join(home, ".codex"), exist_ok=True)
with open(os.path.join(home, ".codex", "config.toml"), "w") as f:
    f.write(
        'sandbox_mode = "danger-full-access"\n'
        'approval_policy = "never"\n'
        'check_for_update_on_startup = false\n'
        'model = "gpt-5-codex"\n'
    )

env = dict(os.environ)
env.update(HOME=home, CODEX_HOME=os.path.join(home, ".codex"))
proc = subprocess.Popen(
    [os.path.abspath(BIN), "app-server", "--listen", "stdio://"],
    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
    text=True, bufsize=1, env=env, cwd=home,
)

def send(method, params=None, rid=None):
    msg = {"method": method}
    if params is not None:
        msg["params"] = params
    if rid is not None:
        msg["id"] = rid
    proc.stdin.write(json.dumps(msg) + "\n")
    proc.stdin.flush()

send("initialize", {"clientInfo": {"name": "opencodex", "title": "OpenCodex", "version": "0.1.0"}}, 0)
send("initialized", {})
send("account/read", {"refreshToken": False}, 1)
send("thread/list", {"limit": 5, "sortKey": "updated_at", "sourceKinds": ["appServer", "cli"]}, 2)
send("model/list", {"limit": 3}, 3)
send("thread/start", {"cwd": home, "serviceName": "opencodex"}, 4)

responses = {}
deadline = time.time() + 30
while time.time() < deadline and proc.poll() is None and len(responses) < 5:
    line = proc.stdout.readline()
    if not line:
        break
    try:
        obj = json.loads(line)
    except Exception:
        continue
    if "id" in obj:
        responses[obj["id"]] = obj

try:
    proc.stdin.close()
except Exception:
    pass
try:
    proc.terminate()
    proc.wait(timeout=5)
except Exception:
    proc.kill()

def check(rid, label):
    obj = responses.get(rid)
    assert obj is not None and "result" in obj, f"{label} falhou: {obj}"
    return obj["result"]

init = check(0, "initialize")
assert "userAgent" in init and "codexHome" in init, init
check(1, "account/read")
threads = check(2, "thread/list")
assert "data" in threads, threads
models = check(3, "model/list")
assert isinstance(models.get("data"), list), models
started = check(4, "thread/start")
assert started["thread"]["id"], started
print("OK: initialize, initialized, account/read, thread/list, model/list, thread/start")
print("thread:", started["thread"]["id"])
print("model:", models["data"][0]["id"] if models["data"] else "(nenhum)")
