#!/usr/bin/env python3
"""Matriz de diagnóstico do ambiente de execução de comandos (BUG-001).

Roda o binário REAL `codex app-server` (mesma versão fixada no app) contra um
provedor-modelo mockado (scripts/bugfix/mock_responses_provider.py) e executa,
um a um, os comandos da matriz de aceite do PROMPT — reproduzindo o caminho
REAL `turn/start → exec → item/commandExecution` sem aparelho Android.

Dois modos de ambiente, para evidenciar a diferença:
  --env vanilla  → exatamente o env que o RuntimeManager.buildCommand injeta
                   hoje (env -i: HOME/LANG/TERM/PATH=/usr/local/bin:/usr/bin:/bin
                   + CODEX_HOME)
  --env fixed    → env corrigido (PATH com /usr/sbin:/sbin, USER, SHELL, TMPDIR,
                   DEBIAN_FRONTEND=noninteractive, LC_ALL)

Saída: /tmp/bugfix-matrix-<env>/report.json + relatório markdown impresso no
stdout. O que o modelo enxerga (function_call_output) fica em /tmp/mock-requests.log.
"""
import argparse
import json
import os
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
import urllib.request

TURN_TIMEOUT_S = 120

# Comandos cuja falha BLOQUEIA (regressão de BUG-001 no CI): a camada
# exec + env corrigido deve funcionar em qualquer Linux; apt exige root e
# é validado apenas no modo proot (o app roda como root no rootfs).
CORE_IDS = {
    "echo-ok", "pwd", "ls-la", "whoami", "env", "which-apt-git",
    "git-matrix", "curl-https", "pipes-heredoc", "exit-code",
    "large-output", "stdin-wait",
}

MATRIX = [
    ("echo-ok",        "echo ok"),
    ("pwd",            "pwd"),
    ("ls-la",          "ls -la"),
    ("whoami",         "whoami"),
    ("env",            "env | sort"),
    ("which-apt-git",  "command -v apt apt-get git curl bash; echo PATH=$PATH"),
    ("apt-update",     "apt-get update -o Acquire::Retries=1 2>&1 | tail -n 5; echo EXIT:$?"),
    ("apt-install",    "DEBIAN_FRONTEND=noninteractive apt-get install -y curl 2>&1 | tail -n 4; echo EXIT:$?"),
    ("git-matrix",     "git --version && git init demo >/dev/null && cd demo && git status --short && git config --global user.name x && git config --global user.email x@example.com && git config --global --list"),
    ("curl-https",     "curl -sI https://example.com | head -n 3; echo EXIT:$?"),
    ("pipes-heredoc",  "echo hello | tr h H; printf 'x' > /tmp/oc-matrix-f; cat /tmp/oc-matrix-f; cat <<'EOF'\nheredoc-ok\nEOF; true && echo and-ok; false; echo semi-ok"),
    ("exit-code",      "bash -c 'echo to-stderr >&2; exit 42'"),
    ("large-output",   "seq 1 200000 | tail -n 1"),
    ("stdin-wait",     "cat <&- ; echo stdin-closed-ok"),
]


def wait_for(predicate, proc, timeout=TURN_TIMEOUT_S):
    """Lê JSONL do stdout até o predicado bater; bounded por tempo."""
    deadline = time.time() + timeout
    while time.time() < deadline and proc.poll() is None:
        line = proc.stdout.readline()
        if not line:
            time.sleep(0.05)
            continue
        try:
            obj = json.loads(line)
        except Exception:
            continue
        if predicate(obj):
            return obj, obj
    return None, None


class AppServer:
    """Lança o app-server direto (host) ou dentro do rootfs via proot,
    espelhando EXATAMENTE o RuntimeManager.buildCommand do app."""

    def __init__(self, binary, home, env_mode, extra_timeout=None,
                 proot=None, rootfs=None, mock_port=None, workspace="/root/workspace"):
        self.home = home
        self.proc = None
        self.binary = binary
        self.env_mode = env_mode
        self.notifications = []
        self.lock = threading.Lock()
        self._answered_approvals = set()
        self.proot = proot
        self.rootfs = rootfs
        self.mock_port = mock_port
        self.workspace = workspace
        self.env = None if rootfs else build_env(env_mode, home, extra_timeout)

    def _command_and_env(self):
        """(argv, host_env) — vanilla espelha buildCommand linha a linha."""
        if self.rootfs:
            # Env INLINE via `env -i` (o app não herda nada do Android).
            env_list = ["HOME=/root", "LANG=C.UTF-8", "TERM=dumb"]
            if self.env_mode == "vanilla":
                env_list.append("PATH=/usr/local/bin:/usr/bin:/bin")
            else:
                env_list.append(
                    "PATH=/usr/local/bin:/usr/local/sbin:/usr/bin:/usr/sbin:/bin:/sbin")
                env_list += ["USER=root", "LOGNAME=root", "SHELL=/bin/bash",
                             "TMPDIR=/tmp", "DEBIAN_FRONTEND=noninteractive",
                             "LC_ALL=C.UTF-8"]
            env_list.append("CODEX_HOME=/root/.codex")
            if self.mock_port:
                env_list.append(f"MOCK_API_KEY=mock-dummy-key")
            argv = [
                self.proot,
                "--kill-on-exit", "--link2symlink", "-0",
                "-r", self.rootfs,
                "-b", "/dev", "-b", "/proc", "-b", "/sys",
                "-w", self.workspace,
                "/usr/bin/env", "-i",
            ] + env_list + [
                "/usr/local/bin/codex", "app-server", "--listen", "stdio://",
            ]
            host_env = dict(os.environ)
            host_env["PROOT_TMP_DIR"] = "/tmp/proot-tmp"
            host_env["PROOT_NO_SECCOMP"] = "1"
            return argv, host_env
        argv = [os.path.abspath(self.binary), "app-server", "--listen", "stdio://"]
        return argv, build_env(self.env_mode, self.home, extra_timeout=None)

    def start(self):
        argv, host_env = self._command_and_env()
        self.proc = subprocess.Popen(
            argv,
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
            text=True, bufsize=1, env=host_env, cwd=self.home,
        )
        threading.Thread(target=self._reader, daemon=True).start()

    def _reader(self):
        for line in self.proc.stdout:
            try:
                obj = json.loads(line)
            except Exception:
                continue
            with self.lock:
                self.notifications.append(obj)

    def send(self, msg):
        self.proc.stdin.write(json.dumps(msg) + "\n")
        self.proc.stdin.flush()

    def request(self, rid, method, params=None):
        msg = {"id": rid, "method": method}
        if params is not None:
            msg["params"] = params
        self.send(msg)

    def approve_like_app(self, decision="accept"):
        """Responde a pendências de aprovação EXATAMENTE como o
        CodexClient.respondToApproval responde na 0.172 (método ≠
        applyPatch/execCommandApproval → vocabulário accept/decline/cancel)."""
        with self.lock:
            pending = [
                o for o in self.notifications
                if o.get("id") is not None
                and o.get("method")
                and "requestApproval" in o["method"]
                and o.get("id") not in self._answered_approvals
            ]
        for obj in pending:
            self._answered_approvals.add(obj["id"])
            self.send({"id": obj["id"], "result": {"decision": decision}})

    def wait_response(self, rid, timeout=60):
        deadline = time.time() + timeout
        while time.time() < deadline:
            with self.lock:
                for obj in self.notifications:
                    if obj.get("id") == rid and ("result" in obj or "error" in obj):
                        return obj
            time.sleep(0.05)
        return None

    def stop(self):
        try:
            self.proc.stdin.close()
        except Exception:
            pass
        try:
            self.proc.terminate()
            self.proc.wait(timeout=5)
        except Exception:
            self.proc.kill()


def build_env(env_mode, home, extra_timeout):
    env = dict(os.environ)  # host baseline (sandbox do CI/local)
    # Zera o que o app realmente controla (paridade com env -i do proot).
    for key in ("PATH", "HOME", "LANG", "TERM", "CODEX_HOME", "USER", "LOGNAME",
                "SHELL", "TMPDIR", "DEBIAN_FRONTEND", "LC_ALL"):
        env.pop(key, None)
    env["HOME"] = home
    env["CODEX_HOME"] = os.path.join(home, ".codex")
    env["MOCK_API_KEY"] = "mock-dummy-key"  # env_key do provider mockado
    if env_mode == "vanilla":
        # Espelho EXATO de RuntimeManager.buildCommand (RuntimeManager.kt).
        env["LANG"] = "C.UTF-8"
        env["TERM"] = "dumb"
        env["PATH"] = "/usr/local/bin:/usr/bin:/bin"
    else:
        # Ambiente corrigido (proposta da rodada 1) — ver BUG_REPORT BUG-001.
        env["LANG"] = "C.UTF-8"
        env["LC_ALL"] = "C.UTF-8"
        env["TERM"] = "dumb"
        env["PATH"] = "/usr/local/bin:/usr/local/sbin:/usr/bin:/usr/sbin:/bin:/sbin"
        env["USER"] = "root"
        env["LOGNAME"] = "root"
        env["SHELL"] = "/bin/bash"
        env["TMPDIR"] = "/tmp"
        env["DEBIAN_FRONTEND"] = "noninteractive"
    return env


def write_scenario(path, cmd):
    with open(path, "w") as f:
        json.dump({"steps": [
            {"type": "function_call", "cmd": cmd},
            {"type": "message", "text": "MATRIX-DONE"},
        ]}, f)
    # O mock recarrega por polling (0,2 s) — garante que o cenário novo vence
    # a corrida contra o turn/start seguinte.
    time.sleep(0.6)


def run_command(app, thread_id, turn_rid_base, cmd, scenario_path, approve=None):
    write_scenario(scenario_path, cmd)
    with app.lock:
        before = len(app.notifications)
    app.request(turn_rid_base, "turn/start", {
        "threadId": thread_id,
        "input": [{"type": "text", "text": f"rode: {cmd}"}],
    })
    # O turn/start deve ser aceito; erro de resposta é documentado no relatório.
    deadline = time.time() + TURN_TIMEOUT_S
    turn_completed = None
    while time.time() < deadline:
        time.sleep(0.2)
        if approve is not None:
            app.approve_like_app(approve)
        with app.lock:
            new = app.notifications[before:]
        for obj in new:
            method = obj.get("method") or ""
            if method == "turn/completed":
                turn_completed = obj
                break
            if method == "error" and not obj.get("params", {}).get("willRetry"):
                turn_completed = obj  # erro fatal (não-retryable) também encerra
                break
        if turn_completed:
            break
    with app.lock:
        events = [o for o in app.notifications[before:] if o.get("method")]
    # Evidência bruta por comando (auditoria do Crítico).
    with open(os.path.join(os.path.dirname(scenario_path), f"events-{turn_rid_base}.jsonl"), "a") as f:
        for obj in events:
            f.write(json.dumps(obj, ensure_ascii=False) + "\n")
    return events, turn_completed


def summarize(events):
    items = {}
    for obj in events:
        method = obj.get("method") or ""
        params = obj.get("params") or {}
        if method.startswith("item/"):
            item = params.get("item") or {}
            iid = params.get("itemId") or item.get("id") or "?"
            slot = items.setdefault(iid, {"kinds": [], "type": None, "output": "", "status": None, "exit_code": None, "duration": None})
            slot["kinds"].append(method)
            if item.get("type"):
                slot["type"] = item["type"]
            if item.get("type") == "commandExecution":
                out = item.get("aggregatedOutput") or item.get("output") or ""
                if out:
                    slot["output"] = (slot["output"] + out)[-4000:]
                if item.get("status"):
                    slot["status"] = item["status"]
                if item.get("exitCode") is not None:
                    slot["exit_code"] = item["exitCode"]
                if item.get("durationMs") is not None:
                    slot["duration"] = item["durationMs"]
            if method.endswith("outputDelta") and params.get("delta"):
                slot["output"] = (slot["output"] + params["delta"])[-4000:]
    return items


def free_port():
    sock = socket.socket()
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
    sock.close()
    return port


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--binary", required=True, help="caminho do binário codex")
    parser.add_argument("--env", choices=["vanilla", "fixed"], default="vanilla")
    parser.add_argument("--filter", default="", help="executa só ids contendo este trecho")
    parser.add_argument("--report-dir", default=None)
    parser.add_argument("--config-extra", default="", help="toml extra no config.toml")
    parser.add_argument("--proot", default=None, help="caminho do proot estático")
    parser.add_argument("--rootfs", default=None, help="caminho do rootfs amd64")
    parser.add_argument("--approvals", choices=["never", "once"], default="never",
                        help="once = approval_policy on-request + respostas com o vocabulário do app")
    parser.add_argument("--assert-core", action="store_true",
                        help="exit não-zero se qualquer comando CORE falhar (uso no CI)")
    args = parser.parse_args()

    # Sempre sobe o próprio mock em porta dedicada com o cenário do relatório —
    # um mock externo teria caminho de cenário desconhecido (fonte de desync).
    report_dir = args.report_dir or f"/tmp/bugfix-matrix-{args.env}"
    os.makedirs(report_dir, exist_ok=True)
    scenario_path = os.path.join(report_dir, "scenario.json")
    write_scenario(scenario_path, "echo boot")
    mock_port = free_port()
    mock_url = f"http://127.0.0.1:{mock_port}"
    repo_root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    mock_script = os.path.join(repo_root, "scripts", "bugfix", "mock_responses_provider.py")
    mock_proc = subprocess.Popen(
        [sys.executable, mock_script, "--port", str(mock_port), "--scenario", scenario_path],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )
    deadline = time.time() + 10
    while time.time() < deadline:
        try:
            urllib.request.urlopen(mock_url + "/", timeout=1)
            break
        except urllib.error.HTTPError:
            break  # mock no ar (rota desconhecida → 501)
        except Exception:
            time.sleep(0.2)
    else:
        print("ERRO: mock não subiu", file=sys.stderr)
        sys.exit(2)
    home = tempfile.mkdtemp(prefix=f"oc-matrix-{args.env}-")
    os.makedirs(os.path.join(home, ".codex"))
    os.makedirs(os.path.join(home, "ws"))
    if args.rootfs:
        # Modo proot: config mora DENTRO do rootfs (/root/.codex) e o workspace
        # é /root/workspace (RuntimeConfig.WORKSPACE) — igual ao app.
        home = args.rootfs  # inofensivo: só cwd do Popen no host
        os.makedirs(os.path.join(args.rootfs, "root/.codex"), exist_ok=True)
        os.makedirs(os.path.join(args.rootfs, "root/workspace"), exist_ok=True)
        codex_target = os.path.join(args.rootfs, "usr/local/bin/codex")
        os.makedirs(os.path.dirname(codex_target), exist_ok=True)
        shutil.copy2(args.binary, codex_target)
        os.chmod(codex_target, 0o755)
        thread_cwd = "/root/workspace"
    else:
        thread_cwd = os.path.join(home, "ws")
    config = (
        'sandbox_mode = "danger-full-access"\n'
        'approval_policy = "never"\n'
        'check_for_update_on_startup = false\n'
        'model = "mock-model"\n'
        'model_provider = "mock"\n'
        'model_reasoning_effort = "low"\n'
        "\n"
        '[model_providers.mock]\n'
        'name = "Mock"\n'
        'base_url = "http://127.0.0.1:' + str(mock_port) + '/v1"\n'
        'wire_api = "responses"\n'
        'env_key = "MOCK_API_KEY"\n'
        'requires_openai_auth = false\n'
    ) + args.config_extra
    if args.approvals == "once":
        config += 'approval_policy = "on-request"\n'
    config_home = os.path.join(args.rootfs, "root/.codex") if args.rootfs else os.path.join(home, ".codex")
    with open(os.path.join(config_home, "config.toml"), "w") as f:
        f.write(config)

    app = AppServer(args.binary, home, args.env,
                    proot=args.proot, rootfs=args.rootfs, mock_port=mock_port)
    app.start()
    app.request(0, "initialize", {"clientInfo": {"name": "opencodex", "title": "OpenCodex", "version": "0.1.0"}})
    resp = app.wait_response(0, 30)
    assert resp and "result" in resp, f"initialize falhou: {resp}"
    app.send({"method": "initialized", "params": {}})
    app.request(1, "thread/start", {"cwd": thread_cwd, "serviceName": "opencodex"})
    resp = app.wait_response(1, 30)
    assert resp and "result" in resp, f"thread/start falhou: {resp}"
    thread_id = (resp["result"].get("thread") or {}).get("id")
    assert thread_id, f"thread.id ausente: {resp}"

    results = []
    for idx, (name, cmd) in enumerate(MATRIX):
        if args.filter and args.filter not in name:
            continue
        t0 = time.time()
        events, completed = run_command(app, thread_id, 100 + idx, cmd, scenario_path,
                                        approve="accept" if args.approvals == "once" else None)
        wall = round(time.time() - t0, 1)
        items = summarize(events)
        status = None
        if completed and completed.get("method") == "turn/completed":
            status = ((completed.get("params") or {}).get("turn") or {}).get("status")
        fatal_errors = [
            (o.get("params") or {}).get("error", {}).get("message", "?")
            for o in events
            if o.get("method") == "error" and not (o.get("params") or {}).get("willRetry")
        ]
        approval_methods = sorted({
            o["method"] for o in events
            if o.get("method") and "requestApproval" in o["method"]
        })
        results.append({
            "name": name,
            "cmd": cmd,
            "wall_s": wall,
            "turn_status": status,
            "fatal_errors": fatal_errors,
            "item_status": None,  # preenchido abaixo
            "exit_code": None,
            "duration_ms": None,
            "output_tail": "",
            "approval_methods": approval_methods,
            "methods": sorted({m for i in items.values() for m in i["kinds"]}),
        })
        cmd_item = next((i for i in items.values() if i.get("type") == "commandExecution"), None)
        if cmd_item:
            results[-1]["item_status"] = cmd_item.get("status")
            results[-1]["exit_code"] = cmd_item.get("exit_code")
            results[-1]["duration_ms"] = cmd_item.get("duration")
            results[-1]["output_tail"] = (cmd_item.get("output") or "")[-800:]
        print(f"[{name}] status={status} exit={results[-1]['exit_code']} wall={wall}s errors={fatal_errors[:1]}", flush=True)

    app.stop()
    if mock_proc is not None:
        mock_proc.terminate()
    with open(os.path.join(report_dir, "report.json"), "w") as f:
        json.dump({"env": args.env, "results": results}, f, ensure_ascii=False, indent=2)

    print(f"\n===== RELATÓRIO ({args.env}) — {report_dir}/report.json =====")
    for r in results:
        print(f"\n## {r['name']}: {r['cmd']}")
        print(f"   turn={r['turn_status']} item={r['item_status']} exit={r['exit_code']} dur={r['duration_ms']}ms wall={r['wall_s']}s")
        tail = (r["output_tail"] or "").strip().replace("\n", " ⏎ ")
        print(f"   out: {tail[:600] if tail else '(vazio!)'}")

    if args.assert_core:
        failures = []
        for r in results:
            if r["name"] not in CORE_IDS:
                continue
            expected_exit = r["cmd"].startswith("bash -c 'echo to-stderr") and 42
            ok = (
                r["turn_status"] == "completed"
                and r["exit_code"] is not None
                and (r["exit_code"] == 0 or r["exit_code"] == expected_exit)
            )
            if not ok:
                failures.append(f"{r['name']}: turn={r['turn_status']} exit={r['exit_code']}")
        if failures:
            print("\nFALHAS DE REGRESSÃO (core):", *failures, sep="\n  - ", file=sys.stderr)
            sys.exit(1)
        print("\nASSERT-CORE OK — todos os comandos core passaram (BUG-001 sem regressão).")


if __name__ == "__main__":
    main()
