package app.opencodex.github

/**
 * Builds the child-process environment that lets the agent use GitHub.
 *
 * SECURITY MODEL
 * - The token is passed ONLY through the proot child environment
 *   (`GITHUB_TOKEN`, `GH_TOKEN`), exactly like the provider key.
 * - It is never written to `config.toml`, never added to a URL and never
 *   logged. The helper scripts/config files produced here reference
 *   `$GITHUB_TOKEN` from the environment instead of embedding the value.
 * - Git is prevented from prompting or caching the token on disk:
 *   `credential.helper` points to a script, and `GIT_TERMINAL_PROMPT=0`.
 *
 * Everything in this file is pure (no Android/Context) so it is unit-tested
 * on the JVM — including the guarantee that no produced file contains the
 * token.
 *
 * NOTE: shell scripts are written with `§` as a `$` placeholder and expanded by
 * [shell] at the end; this keeps the scripts readable while avoiding Kotlin
 * string-template interpolation.
 */
object GitHubRuntimeEnv {

    /** Names of the environment variables the agent (and `gh`) read. */
    const val TOKEN_ENV = "GITHUB_TOKEN"
    const val GH_TOKEN_ENV = "GH_TOKEN"

    /** Absolute paths inside the Debian rootfs. */
    const val CREDENTIAL_HELPER_PATH = "/usr/local/bin/opencodex-git-credential"
    const val GH_SHIM_PATH = "/usr/local/bin/opencodex-gh"
    const val GITCONFIG_PATH = "/root/.gitconfig"
    const val GH_HOSTS_PATH = "/root/.config/gh/hosts.yml"

    /** Scopes requested by the app. See docs/github/AUTH.md for the rationale. */
    const val DEFAULT_SCOPES = "repo read:org workflow"

    private fun shell(template: String): String = template.replace('§', '$')

    /** `''` → a real `$` inside the generated scripts (see the class docs). */
    private val String.dollar: String get() = replace('§', '$')

    /**
     * Env entries appended to `RuntimeManager.buildCommand()`.
     *
     * `GIT_CONFIG_*` makes the credential helper effective even before/without
     * the generated `.gitconfig` (belt and braces; no secret in either).
     */
    fun env(token: String?): List<String> {
        val clean = token?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val helper = "!f() { echo username=x-access-token; echo password=\$${TOKEN_ENV}; }; f"
        return listOf(
            "$TOKEN_ENV=$clean",
            "$GH_TOKEN_ENV=$clean",
            "GIT_TERMINAL_PROMPT=0",
            "GIT_ASKPASS=/bin/true",
            "GIT_CONFIG_COUNT=1",
            "GIT_CONFIG_KEY_0=credential.helper",
            "GIT_CONFIG_VALUE_0=$helper",
        )
    }

    /**
     * Contents of `/root/.gitconfig`: a credential helper that reads the token
     * from the environment. Contains no secret.
     */
    fun gitConfig(): String = """
        # Gerado pelo OpenCodex — o token NUNCA fica neste arquivo.
        [credential]
            helper = $CREDENTIAL_HELPER_PATH
        [credential "https://github.com"]
            helper = $CREDENTIAL_HELPER_PATH
        [init]
            defaultBranch = main
        [safe]
            directory = *
    """.trimIndent() + "\n"

    /**
     * `/usr/local/bin/opencodex-git-credential` — speaks the `git credential`
     * protocol and prints the token from the environment. Never logs it.
     */
    fun credentialHelperScript(): String = shell(
        """
        #!/bin/sh
        # Gerado pelo OpenCodex. O token vem do ambiente (GITHUB_TOKEN),
        # nunca é gravado em disco e nunca é impresso em log.
        action="§1"
        if [ "§action" != "get" ]; then
            exit 0
        fi
        if [ -z "§{GITHUB_TOKEN}" ]; then
            echo "opencodex: GITHUB_TOKEN ausente no ambiente" >&2
            exit 1
        fi
        printf 'username=x-access-token\npassword=%s\n' "§{GITHUB_TOKEN}"
        """.trimIndent() + "\n",
    )

    /**
     * `/usr/local/bin/opencodex-gh` — `gh`-like shim.
     *
     * If the real `gh` is installed it is executed unchanged (it already
     * honours `GH_TOKEN`). Otherwise a small curl-based subset covers the
     * common agent tasks: `repo create`, `repo list`, `pr create`, and a raw
     * `api` passthrough. The token is only sent in the Authorization header.
     */
    fun ghShimScript(): String = shell(
        """
        #!/bin/sh
        # Gerado pelo OpenCodex. Usa GH_TOKEN/GITHUB_TOKEN do ambiente.
        # Se o `gh` oficial existir, delega para ele (sem reimplementar nada).
        set -eu
        self="§0"
        for candidate in /usr/bin/gh /usr/local/bin/gh /bin/gh; do
            if [ -x "§candidate" ] && [ "§candidate" != "§self" ]; then
                exec "§candidate" "§@"
            fi
        done

        token="§{GH_TOKEN:-§{GITHUB_TOKEN:-}}"
        if [ -z "§token" ]; then
            echo "opencodex-gh: token ausente (faça login em OpenCodex > GitHub)" >&2
            exit 1
        fi
        api="https://api.github.com"
        header="Authorization: Bearer §token"
        cmd="§{1:-}"
        shift || true

        gh_api() {
            curl -sS -f \
                -H "§header" \
                -H "Accept: application/vnd.github+json" \
                -H "X-GitHub-Api-Version: 2026-03-10" \
                "§@"
        }

        case "§cmd" in
            api)
                gh_api "§api/§1"
                ;;
            repo)
                sub="§{1:-}"; shift || true
                case "§sub" in
                    create)
                        name=""
                        private="false"
                        while [ "§#" -gt 0 ]; do
                            case "§1" in
                                --private) private="true" ;;
                                --public) private="false" ;;
                                -*) ;;
                                *) [ -z "§name" ] && name="§1" ;;
                            esac
                            shift || true
                        done
                        [ -n "§name" ] || { echo "uso: opencodex-gh repo create <nome> [--private]" >&2; exit 2; }
                        gh_api -X POST "§api/user/repos" \
                            -d "{\"name\":\"§name\",\"private\":§private}"
                        ;;
                    list)
                        gh_api "§api/user/repos?per_page=100"
                        ;;
                    *)
                        echo "opencodex-gh repo: use 'create <nome>' ou 'list'" >&2
                        exit 2
                        ;;
                esac
                ;;
            pr)
                sub="§{1:-}"; shift || true
                if [ "§sub" != "create" ]; then
                    echo "opencodex-gh pr: use 'create --title ... --body ... --base ... --head ...'" >&2
                    exit 2
                fi
                repo=""; title=""; body=""; base=""; head=""
                while [ "§#" -gt 0 ]; do
                    case "§1" in
                        --repo) repo="§2"; shift ;;
                        --title) title="§2"; shift ;;
                        --body) body="§2"; shift ;;
                        --base) base="§2"; shift ;;
                        --head) head="§2"; shift ;;
                    esac
                    shift || true
                done
                [ -n "§repo" ] || repo="§(git config --get remote.origin.url | sed -E 's#.*[:/]([^/]+/[^/]+)(\.git)?§#\1#')"
                gh_api -X POST "§api/repos/§repo/pulls" \
                    -d "{\"title\":\"§title\",\"body\":\"§body\",\"base\":\"§base\",\"head\":\"§head\"}"
                ;;
            auth)
                if [ "§{1:-}" = "status" ]; then
                    gh_api "§api/user" | sed -E 's/.*"login"[[:space:]]*:[[:space:]]*"([^"]+)".*/logado como \1/'
                else
                    echo "opencodex-gh auth: token já configurado pelo OpenCodex" >&2
                fi
                ;;
            *)
                echo "opencodex-gh: comandos: api | repo create|list | pr create | auth status" >&2
                exit 2
                ;;
        esac
        """.trimIndent() + "\n",
    )

    /** Guard used by tests/docs: a rendered artifact must never contain [token]. */
    fun containsSecret(rendered: String, token: String?): Boolean =
        !token.isNullOrBlank() && rendered.contains(token)
}