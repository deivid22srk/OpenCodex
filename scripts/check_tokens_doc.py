#!/usr/bin/env python3
"""check_tokens_doc.py — verificação mecânica doc <-> código do design system.

Fecha o resíduo do MAIOR #2 da R2 / problema 4 da R3: a tabela §2.1 de
`docs/design/02_DESIGN_SYSTEM.md` precisa ser 1:1 com `ui/theme/Color.kt`.

O que é verificado (a partir de "### 2.1" até "### 2.2" do doc):

1. **Todo hex citado na tabela existe em Color.kt** — qualquer `#RRGGBB` que
   não corresponda a um token do código é MISMATCH. Menções HISTÓRICAS
   ("era `#6F6C7B`") são ignoradas: citam valores antigos de propósito.
2. **Hexes-chave do código presentes na doc, na LINHA do token** — para
   textFaint, textMuted, codeComment e os pares de autor (authorUser/
   authorAgent + onAuthorUser/onAuthorAgent), o valor escuro e o claro de
   Color.kt devem aparecer na linha da tabela que nomeia o token (resolvendo
   referências `OC.*` como `authorUser = OC.Purple` -> #A78BFA).

Saída: "OK" (exit 0) ou uma linha "MISMATCH: ..." por divergência (exit 1).
Ritual manual das rodadas de design — NÃO rodado no CI (o CI não lê docs).
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DOC = ROOT / "docs" / "design" / "02_DESIGN_SYSTEM.md"
COLOR_KT = ROOT / "app" / "src" / "main" / "kotlin" / "app" / "opencodex" / "ui" / "theme" / "Color.kt"

HEX_RE = re.compile(r"#([0-9A-Fa-f]{6})\b")
# Menção histórica: "era `#ABCDEF`" / "era #ABCDEF" (sem distinção de caixa).
ERA_RE = re.compile(r"era\s+`?#([0-9A-Fa-f]{6})`?", re.IGNORECASE)
# `val Nome = Color(0xFFRRGGBB)` — constantes do objeto OC.
OC_VAL_RE = re.compile(r"val\s+(\w+)\s*=\s*Color\(0x[0-9A-Fa-f]{2}([0-9A-Fa-f]{6})\)")
# `token = Color(0xFFRRGGBB)` OU `token = OC.Referencia` — entradas dos
# construtores OCDarkColors / OCLightColors.
ASSIGN_RE = re.compile(
    r"(\w+)\s*=\s*Color\(0x[0-9A-Fa-f]{2}([0-9A-Fa-f]{6})\)|(\w+)\s*=\s*OC\.(\w+)"
)

# (token, [alias para achar a linha da tabela]) — os hexes vêm de Color.kt.
REQUIRED_TOKENS: list[tuple[str, list[str]]] = [
    ("textFaint", ["textFaint"]),
    ("textMuted", ["textMuted"]),
    ("codeComment", ["codeComment", "Comment"]),
    ("authorUser", ["authorUser"]),
    ("authorAgent", ["authorAgent"]),
    ("onAuthorUser", ["onAuthorUser", "authorUser"]),
    ("onAuthorAgent", ["onAuthorAgent", "authorAgent"]),
]


def kt_object_consts(source: str) -> dict[str, str]:
    """Constantes `val X = Color(...)` (objeto OC) -> {nome: '#RRGGBB'}."""
    consts = {
        name.upper(): f"#{value.upper()}"
        for name, value in OC_VAL_RE.findall(source)
    }
    if not consts:
        sys.exit(f"MISMATCH: nenhuma constante `val ... = Color(...)` em {COLOR_KT}")
    return consts


def kt_theme_palette(source: str, marker: str, oc: dict[str, str]) -> dict[str, str]:
    """Construtor OCDarkColors/OCLightColors -> {token: '#RRGGBB'}."""
    start = source.find(marker)
    if start < 0:
        sys.exit(f"MISMATCH: `{marker}` não encontrado em {COLOR_KT}")
    open_paren = source.find("(", start)
    depth, end = 0, open_paren
    for i in range(open_paren, len(source)):
        if source[i] == "(":
            depth += 1
        elif source[i] == ")":
            depth -= 1
            if depth == 0:
                end = i
                break
    block = source[open_paren : end + 1]
    palette: dict[str, str] = {}
    for direct_name, hex_value, ref_name, ref_target in ASSIGN_RE.findall(block):
        if ref_name:
            target = oc.get(ref_target.upper())
            if target is None:
                sys.exit(f"MISMATCH: `{marker}` refere OC.{ref_target} sem constante em Color.kt")
            palette[ref_name] = target
        else:
            palette[direct_name] = f"#{hex_value.upper()}"
    if not palette:
        sys.exit(f"MISMATCH: nenhum token extraído de `{marker}` em {COLOR_KT}")
    return palette


def doc_section_21(doc_text: str) -> str:
    start = doc_text.find("### 2.1")
    end = doc_text.find("### 2.2", start)
    if start < 0 or end < 0:
        sys.exit("MISMATCH: seção `### 2.1` não encontrada em 02_DESIGN_SYSTEM.md")
    return doc_text[start:end]


def table_rows(section: str) -> list[str]:
    return [line for line in section.splitlines() if line.lstrip().startswith("|")]


def strip_historical(line: str) -> str:
    return ERA_RE.sub("", line)


def main() -> int:
    mismatches: list[str] = []

    kt_source = COLOR_KT.read_text(encoding="utf-8")
    oc = kt_object_consts(kt_source)
    dark = kt_theme_palette(kt_source, "OCDarkColors = OCColors(", oc)
    light = kt_theme_palette(kt_source, "OCLightColors = OCColors(", oc)
    known_hexes = {hexe for palette in (dark, light) for hexe in palette.values()}

    section = doc_section_21(DOC.read_text(encoding="utf-8"))
    rows = table_rows(section)

    # 1) todo hex citado (fora de menções "era #...") existe em Color.kt
    for line in rows:
        cleaned = strip_historical(line)
        for hexe in HEX_RE.findall(cleaned):
            if f"#{hexe.upper()}" not in known_hexes:
                mismatches.append(
                    f"MISMATCH: hex #{hexe.upper()} citado na tabela §2.1 não existe em Color.kt"
                )

    # 2) hexes-chave (escuro + claro) presentes na LINHA do token
    for token, aliases in REQUIRED_TOKENS:
        for theme_name, palette in (("escuro", dark), ("claro", light)):
            expected = palette.get(token)
            if expected is None:
                mismatches.append(f"MISMATCH: token `{token}` ({theme_name}) não existe em Color.kt")
                continue
            row = next(
                (r for alias in aliases if (r := next((x for x in rows if alias in x), None))),
                None,
            )
            if row is None:
                mismatches.append(
                    f"MISMATCH: token `{token}` ausente na tabela §2.1 do design system"
                )
                continue
            if expected not in strip_historical(row).upper():
                mismatches.append(
                    f"MISMATCH: linha do token `{token}` não cita o hex {theme_name} "
                    f"{expected} (valor de Color.kt)"
                )

    if mismatches:
        for m in mismatches:
            print(m)
        return 1
    print("OK — tabela §2.1 está 1:1 com ui/theme/Color.kt "
          f"({len(dark)} tokens escuros, {len(light)} claros, {len(known_hexes)} hexes distintos)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
