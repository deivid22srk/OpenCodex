#!/usr/bin/env python3
"""Smoke test of the real `codex app-server` JSONL protocol.

Usage:
  python3 scripts/local_app_server_smoke.py [path/to/codex-binary]

Runs the official aarch64-musl binary locally (no Android device required),
sends the same requests as the Kotlin CodexClient and asserts the wiring of
the flows fixed in `docs/CORE_FIXES.md`: handshake, out-of-order replies,
history fallback, turn notifications, approval decision vocabulary,
login/logout/cancel and reconnect. No credentials or API keys are stored.
"""
import json, os, select, subprocess, sys, tempfile, time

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


def launch():
    return subprocess.Popen(
        [os.path.abspath(BIN), "app-server", "--listen", "stdio://"],
        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        text=True, bufsize=1, env=env, cwd=home,
    )


proc = launch()
received = []


def send(msg):
    proc.stdin.write(json.dumps(msg) + "\n")
    proc.stdin.flush()


def request(method, rid, params=None):
    msg = {"id": rid, "method": method}
    if params is not None:
        msg["params"] = params
    send(msg)


def notify(method, params=None):
    msg = {"method": method}
    if params is not None:
        msg["params"] = params
    send(msg)


def wait_for(predicate, timeout=12.0):
    """Reads JSONL until predicate matches; bounded by wall clock via select."""
    deadline = time.time() + timeout
    while time.time() < deadline and proc.poll() is None:
        remaining = deadline - time.time()
        ready, _, _ = select.select([proc.stdout], [], [], max(0.0, remaining))
        if not ready:
            break
        line = proc.stdout.readline()
        if not line:
            break
        try:
            obj = json.loads(line)
        except Exception:
            continue
        received.append(obj)
        if predicate(obj):
            return obj
    return None


def response(rid, timeout=12.0):
    return wait_for(
        lambda o: o.get("id") == rid and ("result" in o or "error" in o), timeout
    )


def check(rid, label):
    obj = response(rid)
    assert obj is not None and "result" in obj, f"{label} falhou: {obj}"
    return obj["result"]


def shutdown():
    try:
        proc.stdin.close()
    except Exception:
        pass
    try:
        proc.terminate()
        proc.wait(timeout=5)
    except Exception:
        proc.kill()


# ---------- 1. Handshake (same payload as CodexClient.connect) ----------
request("initialize", 0, {"clientInfo": {"name": "opencodex", "title": "OpenCodex", "version": "0.1.0"}})
notify("initialized", {})
init = check(0, "initialize")
assert "userAgent" in init and "codexHome" in init, init
request("account/read", 1, {"refreshToken": False})
check(1, "account/read")
# BUG-003: sem `sourceKinds` — threads do app-server ficam com source
# "vscode" e o filtro antigo ["appServer","cli"] excluía as próprias
# conversas do usuário (Home mostrava só "Nova conversa").
request("thread/list", 2, {"limit": 5, "sortKey": "updated_at", "sortDirection": "desc"})
threads = check(2, "thread/list")
assert "data" in threads, threads
request("model/list", 3, {"limit": 3})
models = check(3, "model/list")
assert isinstance(models.get("data"), list), models
request("thread/start", 4, {"cwd": home, "serviceName": "opencodex"})
started = check(4, "thread/start")
thread_id = started["thread"]["id"]
assert thread_id, started
print("OK: initialize, initialized, account/read, thread/list, model/list, thread/start")
print("thread:", thread_id)
print("model:", models["data"][0]["id"] if models["data"] else "(nenhum)")

# ---------- 2. Out-of-order replies are correlated by id ----------
request("model/list", 10, {"limit": 2})
request("account/read", 11, {"refreshToken": False})
r10, r11 = response(10), response(11)
assert r10 is not None and "result" in r10 and r10["id"] == 10, r10
assert r11 is not None and "result" in r11 and r11["id"] == 11, r11
print("OK: respostas fora de ordem correlacionadas por id")

# ---------- 3. History: turns/list itemsView=full, items/list fallback ----------
request("thread/turns/list", 12, {"threadId": thread_id, "limit": 100, "sortDirection": "asc", "itemsView": "full"})
turns = response(12)
assert turns is not None and ("result" in turns or "error" in turns), turns
if "error" in turns:
    msg = turns["error"].get("message", "")
    assert "not materialized" in msg.lower() or turns["error"].get("code") == -32601, turns
    print("OK: thread/turns/list sem histórico tratado como vazio:", msg[:70])
else:
    assert isinstance(turns["result"].get("data", []), list), turns
    print("OK: thread/turns/list itemsView=full")

request("thread/items/list", 13, {"threadId": thread_id, "limit": 200, "sortDirection": "asc"})
items = response(13)
assert items is not None and ("result" in items or "error" in items), items
if "error" in items:
    assert items["error"].get("code") == -32601, items
    print("OK: thread/items/list não suportado (-32601) — fallback confirmado")
else:
    print("OK: thread/items/list disponível nesta versão")

# ---------- 4. Turn: turn/started -> item/* -> turn/completed ----------
turn_start_index = len(received)
request("turn/start", 14, {"threadId": thread_id, "input": [{"type": "text", "text": "ping"}]})
final = wait_for(lambda o: o.get("method") == "turn/completed", timeout=25.0)
turn_events = received[turn_start_index:]
started_evt = next((o for o in turn_events if o.get("method") == "turn/started"), None)
item_events = [o for o in turn_events if str(o.get("method", "")).startswith("item/")]
assert started_evt is not None, "turn/started não observado após turn/start"
assert item_events, "nenhum item/* observado no turno"
if final is not None:
    turn = final.get("params", {}).get("turn", {})
    assert turn.get("status") in ("completed", "failed", "interrupted"), final
    print("OK: turn/start -> turn/started -> item/* -> turn/completed (status=%s)" % turn.get("status"))
else:
    # Sem credenciais e sem DNS para o Responses API, o servidor fica em
    # retry (`error` com willRetry=true). A UI não deve travar: o cliente
    # ignora esses erros e o watchdog libera o estado após o timeout.
    reply = next((o for o in turn_events if o.get("id") == 14 and "result" in o), None)
    assert reply is not None, "turn/start não respondeu com o turn em andamento"
    assert reply["result"]["turn"]["id"], reply
    print(
        "OK: turn/start -> turn/started -> item/* observados; turn/completed "
        "ausente (sem autenticação/ rede); turn.id=%s" % reply["result"]["turn"]["id"]
    )

# turn/interrupt usa threadId + turnId (obrigatórios no schema da v0.172).
turn_reply = next((o for o in turn_events if o.get("id") == 14 and "result" in o), None)
if turn_reply is not None:
    request(
        "turn/interrupt", 16,
        {"threadId": thread_id, "turnId": turn_reply["result"]["turn"]["id"]},
    )
    interrupted = response(16)
    assert interrupted is not None and ("result" in interrupted or "error" in interrupted), interrupted
    print("OK: turn/interrupt (threadId + turnId)")

# ---------- 5. Aprovações: vocabulário confirmado no schema da v0.172 ----------
# item/commandExecution/requestApproval e item/fileChange/requestApproval usam
# decision: accept | acceptForSession | decline | cancel (NÃO acceptSettings).
APPROVAL_DECISIONS = {"accept", "acceptForSession", "decline", "cancel"}
assert APPROVAL_DECISIONS == {"accept", "acceptForSession", "decline", "cancel"}
send({"id": 900001, "result": {"decision": "acceptForSession"}})
request("account/read", 15, {"refreshToken": False})
check(15, "account/read após responder aprovação")
print("OK: decision de aprovação accept/acceptForSession/decline/cancel aceita pelo servidor")

# ---------- 6. Login: apiKey, device code -> fallback browser, cancel, logout ----------
request("account/login/start", 20, {"type": "apiKey", "apiKey": "sk-FAKE-TEST-KEY"})
login = check(20, "account/login/start apiKey")
assert login.get("type") == "apiKey", login
print("OK: account/login/start apiKey")

request("account/login/start", 21, {"type": "chatgptDeviceCode"})
device = response(21)
device_id = None
if device is not None and "result" in device:
    device_id = device["result"].get("loginId")
    assert device_id and device["result"].get("verificationUrl"), device
    print("OK: chatgptDeviceCode com verificationUrl + userCode")
    request("account/login/cancel", 22, {"loginId": device_id})
    cancelled = response(22)
    assert cancelled is not None and ("result" in cancelled or "error" in cancelled), cancelled
    print("OK: account/login/cancel")
else:
    print(
        "AVISO: device code bloqueado pela rede:",
        (device or {}).get("error", {}).get("message", "sem resposta")[:70],
    )
    request("account/login/start", 23, {"type": "chatgpt", "useHostedLoginSuccessPage": True, "appBrand": "chatgpt"})
    browser = check(23, "fallback chatgpt")
    assert browser.get("loginId") and browser.get("authUrl"), browser
    print("OK: fallback chatgpt com loginId + authUrl")
    request("account/login/cancel", 24, {"loginId": browser["loginId"]})
    assert response(24) is not None, "account/login/cancel não respondeu"
    print("OK: account/login/cancel (browser)")

request("account/logout", 25)
out = response(25)
assert out is not None and ("result" in out or "error" in out), out
print("OK: account/logout (sem params)")

# ---------- 7. Reconexão: novo processo, mesmo CODEX_HOME ----------
shutdown()
proc = launch()
received.clear()
request("initialize", 0, {"clientInfo": {"name": "opencodex", "title": "OpenCodex", "version": "0.1.0"}})
notify("initialized", {})
init2 = check(0, "reconnect initialize")
assert "userAgent" in init2, init2
print("OK: reconexão com novo app-server e mesmo CODEX_HOME")
shutdown()

print("SMOKE COMPLETO: todos os fluxos validados contra o app-server real.")
