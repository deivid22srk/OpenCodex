# GitHub device flow — proxy opcional (sem segredo no APK)

O GitHub **não** exige `client_secret` no device flow de OAuth Apps: apenas o
`client_id`. Use este proxy somente se você optar por um OAuth App
**confidencial** (por exemplo, com tokens de expiração curta + `refresh_token`)
e não quiser que o app fale diretamente com o endpoint de token.

O app **nunca** guarda o `client_secret`. Ele chama o seu endpoint
(`Prefs.githubTokenEndpoint`) com os mesmos campos do device flow; o proxy injeta
o segredo no servidor e repassa a resposta.

## Contrato

Requisição do app (form-urlencoded):

```
POST https://SEU-PROXY/token
client_id=<client_id público>
device_code=<device_code>
grant_type=urn:ietf:params:oauth:grant-type:device_code
Accept: application/json
```

O proxy acrescenta `client_secret` e chama
`https://github.com/login/oauth/access_token`, devolvendo o JSON do GitHub
(`access_token`, `scope`, `token_type`, ou `error`/`error_description`).

## Exemplo: Cloudflare Worker

```js
export default {
  async fetch(req, env) {
    if (req.method !== "POST") return new Response("method", { status: 405 });
    const form = await req.formData();
    const body = new URLSearchParams({
      client_id: form.get("client_id"),
      device_code: form.get("device_code"),
      grant_type: "urn:ietf:params:oauth:grant-type:device_code",
      client_secret: env.GITHUB_CLIENT_SECRET, // secreto só no servidor
    });
    const r = await fetch("https://github.com/login/oauth/access_token", {
      method: "POST",
      headers: { Accept: "application/json" },
      body,
    });
    return new Response(await r.text(), {
      status: r.status,
      headers: { "content-type": "application/json" },
    });
  },
};
```

Configure `GITHUB_CLIENT_SECRET` como secret do Worker (`wrangler secret put`).
No app, defina `Prefs.githubTokenEndpoint = https://SEU-PROXY/token`.

## Cuidados

- Restrinja o proxy por origem/rate-limit; ele fala com o GitHub em seu nome.
- Nunca logue o corpo da resposta (`access_token`).
- Rotacione o `client_secret` se ele vazar; o app não precisa ser recompilado.
- Alternativa recomendada: **PAT fine-grained** — nenhum backend, nenhum segredo.