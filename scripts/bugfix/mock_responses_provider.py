#!/usr/bin/env python3
"""Mock do provedor-modelo (API Responses) para reprodução determinística do
protocolo do `codex app-server` SEM credenciais reais.

Reproduz o caminho REAL de execução de comandos: o app-server declara as tools
de execução no request; o mock responde com function_call roteado para a tool
declarada; o app-server executa o comando e devolve function_call_output no
request seguinte (logado como evidência do que o modelo enxerga).

Uso:  python3 mock_responses_provider.py [--port 8899] [--scenario FILE]
Cenário: JSON {"steps":[{...}]} — cada step é um item de saída:
  {"type":"message","text":"..."}                      → mensagem final do agente
  {"type":"function_call","cmd":"...", "workdir": ...} → execução de shell
Cenários se repetem em loop quando esgotados. Cada request é logado em
/tmp/mock-requests.log (sem segredos: só corpo JSON).
"""
import argparse
import json
import os
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

STATE = {
    "steps": [],
    "call_counter": 0,
    "requests": 0,
    "lock": threading.Lock(),
}

LOG_PATH = "/tmp/mock-requests.log"


def load_scenario(path):
    try:
        with open(path) as f:
            data = json.load(f)
        steps = data.get("steps", [])
    except Exception as exc:  # noqa: BLE001
        print(f"[mock] cenário inválido: {exc}", file=sys.stderr)
        steps = [{"type": "message", "text": "ok"}]
    with STATE["lock"]:
        STATE["steps"] = steps
    print(f"[mock] cenário carregado: {len(steps)} step(s)", flush=True)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):  # silencia o default
        pass

    def do_POST(self):  # noqa: N802
        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length) if length else b"{}"
        try:
            request = json.loads(body)
        except Exception:
            request = {}

        with open(LOG_PATH, "a") as log:
            log.write(json.dumps(request, ensure_ascii=False) + "\n")

        # Identifica a tool de execução declarada pelo app-server neste request.
        tool_name = None
        for tool in request.get("tools", []) or []:
            name = tool.get("name") or ""
            ttype = tool.get("type") or ""
            if name in ("shell", "exec_command", "local_shell"):
                tool_name = name
                break
            if ttype == "local_shell":
                tool_name = "local_shell"
                break

        with STATE["lock"]:
            steps = STATE["steps"]
            # Rotação POR FASE olhando a ÚLTIMA entrada do input (o histórico
            # acumula function_call_output de turnos anteriores — olhar "qualquer
            # entrada" faria o turno 2+ nunca mais executar comando).
            input_entries = [e for e in (request.get("input") or []) if isinstance(e, dict)]
            last_tool_output = ""
            last_is_tool_result = False
            if input_entries and input_entries[-1].get("type") == "function_call_output":
                last_is_tool_result = True
                last_tool_output = str(input_entries[-1].get("output") or "")
            idx = 0 if not last_is_tool_result else 1
            STATE["requests"] += 1

        # Emula um modelo competente com o unified-exec da 0.172: enquanto a
        # saída do tool indicar sessão ainda ativa, polla com write_stdin
        # (protocolo real: {"session_id": N, "chars": "", "yield_time_ms": …}).
        import re as _re
        m = _re.search(r"Process running with session ID (\d+)", last_tool_output)
        if m:
            STATE["call_counter"] += 1
            args = {"session_id": int(m.group(1)), "chars": "", "yield_time_ms": 20000}
            items = [{
                "type": "function_call",
                "id": f"fc_{STATE['call_counter']}",
                "call_id": f"call_{STATE['call_counter']}",
                "name": "write_stdin",
                "arguments": json.dumps(args, ensure_ascii=False),
            }]
        else:
            step = steps[idx] if steps else {"type": "message", "text": "ok"}
            items = []
            if step.get("type") == "function_call":
                if tool_name is None:
                    items.append(message_item(
                        "[mock] nenhum tool de execução foi declarado neste request "
                        f"(tools={json.dumps(request.get('tools', []))[:400]})",
                    ))
                else:
                    STATE["call_counter"] += 1
                    args = {"cmd": step.get("cmd", "echo ok")}
                    if step.get("workdir"):
                        args["workdir"] = step["workdir"]
                    if step.get("yield_time_ms"):
                        args["yield_time_ms"] = step["yield_time_ms"]
                    items.append({
                        "type": "function_call",
                        "id": f"fc_{STATE['call_counter']}",
                        "call_id": f"call_{STATE['call_counter']}",
                        "name": tool_name,
                        "arguments": json.dumps(args, ensure_ascii=False),
                    })
            else:
                items.append(message_item(step.get("text", "ok")))

        response_id = f"resp_mock_{int(time.time() * 1000)}"
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Cache-Control", "no-cache")
        self.end_headers()

        def sse(event, payload):
            self.wfile.write(f"event: {event}\ndata: {json.dumps(payload, ensure_ascii=False)}\n\n".encode())
            self.wfile.flush()

        sse("response.created", {"type": "response.created", "response": {"id": response_id}})
        for item in items:
            sse("response.output_item.done", {"type": "response.output_item.done", "item": item})
        sse("response.completed", {
            "type": "response.completed",
            "response": {
                "id": response_id,
                "usage": {
                    "input_tokens": 10,
                    "input_tokens_details": {"cached_tokens": 0},
                    "output_tokens": 20,
                    "output_tokens_details": {"reasoning_tokens": 0},
                    "total_tokens": 30,
                },
            },
        })


def message_item(text):
    return {
        "type": "message",
        "id": "msg_mock",
        "role": "assistant",
        "content": [{"type": "output_text", "text": text, "annotations": []}],
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=8899)
    parser.add_argument("--scenario", default="/tmp/mock-scenario.json")
    args = parser.parse_args()
    load_scenario(args.scenario)
    watcher = threading.Thread(target=watch_scenario, args=(args.scenario,), daemon=True)
    watcher.start()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    print(f"[mock] ouvindo em http://127.0.0.1:{args.port}", flush=True)
    server.serve_forever()


def watch_scenario(path):
    """Recarrega o cenário quando o arquivo muda (matrix reescreve por comando)."""
    last_mtime = None
    while True:
        time.sleep(0.2)
        try:
            mtime = os.path.getmtime(path)
        except OSError:
            continue
        if last_mtime is None:
            last_mtime = mtime
        elif mtime != last_mtime:
            last_mtime = mtime
            load_scenario(path)


if __name__ == "__main__":
    main()
