#!/usr/bin/env python3
"""Teste do BUG-003: threads persistem e reaparecem no thread/list?

Reproduz o ciclo real do app: inicia app-server → cria N threads com turnos
(thread/start + turn/start) → MATA o processo → reinicia → thread/list com os
EXATOS params do CodexClient.listThreads() → reporta o que voltou.
"""
import json
import os
import subprocess
import sys
import tempfile
import threading
import time

# Binário do codex parametrizável (CI baixa a versão fixada; local usa o
# caminho padrão do smoke). Requer 0.172.0 — a mesma versão do app.
BIN = os.environ.get("CODEX_BIN", "/tmp/codex-x86_64-unknown-linux-musl")
if len(sys.argv) > 1:
    BIN = sys.argv[1]
if not os.path.exists(BIN):
    sys.exit(f"binário codex não encontrado: {BIN} (use CODEX_BIN ou argv[1])")


class Server:
    def __init__(self, home, cwd):
        self.home = home
        self.cwd = cwd
        self.proc = None
        self.notifications = []
        self.lock = threading.Lock()

    def start(self):
        env = dict(os.environ)
        env.update(HOME=self.home, CODEX_HOME=os.path.join(self.home, ".codex"),
                   MOCK_API_KEY="dummy")
        self.proc = subprocess.Popen(
            [BIN, "app-server", "--listen", "stdio://"],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
            text=True, bufsize=1, env=env, cwd=self.home)

        def reader():
            for line in self.proc.stdout:
                try:
                    self.notifications.append(json.loads(line))
                except Exception:
                    pass
        threading.Thread(target=reader, daemon=True).start()

    def send(self, obj):
        self.proc.stdin.write(json.dumps(obj) + "\n")
        self.proc.stdin.flush()

    def rpc(self, rid, method, params=None, timeout=30):
        msg = {"id": rid, "method": method}
        if params is not None:
            msg["params"] = params
        self.send(msg)
        deadline = time.time() + timeout
        seen = len(self.notifications)
        while time.time() < deadline:
            for o in self.notifications[seen:]:
                if o.get("id") == rid and ("result" in o or "error" in o):
                    return o
            time.sleep(0.05)
        return None


def handshake(s):
    r = s.rpc(0, "initialize", {"clientInfo": {"name": "opencodex", "title": "OpenCodex", "version": "0.1.0"}})
    assert r and "result" in r, r
    s.send({"method": "initialized", "params": {}})


def main():
    root = tempfile.mkdtemp(prefix="oc-threads-")
    ws = os.path.join(root, "ws")
    os.makedirs(ws)
    os.makedirs(os.path.join(root, ".codex"))
    with open(os.path.join(root, ".codex", "config.toml"), "w") as f:
        f.write('sandbox_mode = "danger-full-access"\napproval_policy = "never"\n'
                'check_for_update_on_startup = false\nmodel = "mock-model"\n'
                'model_provider = "mock"\n\n[model_providers.mock]\nname = "Mock"\n'
                'base_url = "http://127.0.0.1:8901/v1"\nwire_api = "responses"\n'
                'env_key = "MOCK_API_KEY"\nrequires_openai_auth = false\n')
    # mock próprio nesta porta
    mock_script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "mock_responses_provider.py")
    open("/tmp/threads-scenario.json", "w").write(json.dumps(
        {"steps": [{"type": "message", "text": "feito"}]}))
    mock = subprocess.Popen([sys.executable, mock_script, "--port", "8901",
                             "--scenario", "/tmp/threads-scenario.json"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(1)

    s = Server(root, ws)
    s.start()
    handshake(s)
    ids = []
    for i in range(3):
        r = s.rpc(10 + i, "thread/start", {"cwd": ws, "serviceName": "opencodex"})
        tid = r["result"]["thread"]["id"]
        ids.append(tid)
        rt = s.rpc(50 + i, "turn/start", {"threadId": tid,
                   "input": [{"type": "text", "text": f"mensagem {i}"}]})
        assert rt and "result" in rt, rt
        # espera turn/completed
        deadline = time.time() + 30
        while time.time() < deadline:
            if any((o.get("method") == "turn/completed") for o in s.notifications):
                break
            time.sleep(0.1)
        s.notifications.clear()
    r = s.rpc(99, "thread/list", {"limit": 50, "sortKey": "updated_at",
                                  "sortDirection": "desc",
                                  })
    antes = r["result"]["data"]
    print(f"[sessão 1] threads criadas={len(ids)} listadas={len(antes)}")
    for t in antes:
        print("  -", t.get("id")[:8], "| name=", t.get("name"), "| preview=", (t.get("preview") or "")[:30])
    if len(antes) < len(ids):
        print("FALHA (BUG-003): thread/list NÃO retorna as threads recém-criadas "
              "(params dos EXATOS de CodexClient.listThreads)", file=sys.stderr)
        mock.terminate()
        sys.exit(1)
    s.proc.terminate()
    s.proc.wait(timeout=5)

    # REINICIA o processo (fechar e reabrir o app)
    time.sleep(1)
    s2 = Server(root, ws)
    s2.start()
    handshake(s2)
    r2 = s2.rpc(99, "thread/list", {"limit": 50, "sortKey": "updated_at",
                                    "sortDirection": "desc"})
    depois = r2["result"]["data"]
    print(f"[sessão 2 — após restart] listadas={len(depois)}")
    for t in depois:
        print("  -", t.get("id")[:8], "| name=", t.get("name"), "| preview=", (t.get("preview") or "")[:30])
    ids_set = set(ids)
    found = [t for t in depois if t["id"] in ids_set]
    print(f"VEREDITO: {len(found)}/{len(ids)} threads criadas reapareceram após restart")
    if len(found) < len(ids):
        print("FALHA (BUG-003): threads NÃO sobrevivem a fechar e reabrir o app", file=sys.stderr)
        mock.terminate()
        sys.exit(1)
    # histórico: thread/turns/list de uma thread retomada
    if found:
        tid = found[0]["id"]
        rr = s2.rpc(70, "thread/resume", {"threadId": tid, "excludeTurns": True})
        print("thread/resume:", "ok" if rr and "result" in rr else rr)
        rl = s2.rpc(71, "thread/turns/list", {"threadId": tid, "limit": 100,
                                              "sortDirection": "asc", "itemsView": "full"})
        if rl and "result" in rl:
            turns = rl["result"].get("data") or []
            n_items = sum(len((t.get("items") or [])) for t in turns)
            print(f"thread/turns/list: {len(turns)} turno(s), {n_items} item(ns)")
        else:
            print("thread/turns/list:", rl)
    mock.terminate()


if __name__ == "__main__":
    main()
