#!/usr/bin/env python3
"""Prints a Markdown coverage table per module from JaCoCo's CSV report (QUA-07).

Usage: coverage_summary.py target/site/jacoco/jacoco.csv

There is no minimum goal: the table is for the reviewer. The "requests" module holds the
core request rules (overlap, approvals), so it is highlighted (SOL-11).
"""

import csv
import sys
from collections import defaultdict

BASE_PACKAGE = "br.edu.ucsal.as.scea"

# Module package -> name shown in the PR (Portuguese, like the issues).
MODULE_NAMES = {
    "academic": "Estrutura Acadêmica",
    "identity": "Identidade e Acesso",
    "spaces": "Espaços",
    "requests": "Solicitações",
    "audit": "Auditoria",
    "shared": "Transversal (shared)",
}
CORE_MODULE = "requests"


def module_of(package):
    rest = package.removeprefix(BASE_PACKAGE).lstrip(".")
    return rest.split(".")[0] if rest else "(raiz)"


def percent(covered, missed):
    total = covered + missed
    return "—" if total == 0 else f"{100 * covered / total:.1f}%"


def main(csv_path):
    # module -> [line_missed, line_covered, branch_missed, branch_covered]
    totals = defaultdict(lambda: [0, 0, 0, 0])
    with open(csv_path, newline="", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            counters = totals[module_of(row["PACKAGE"])]
            counters[0] += int(row["LINE_MISSED"])
            counters[1] += int(row["LINE_COVERED"])
            counters[2] += int(row["BRANCH_MISSED"])
            counters[3] += int(row["BRANCH_COVERED"])

    lines = [
        "## Cobertura de testes (JaCoCo)",
        "",
        "| Módulo | Linhas | Desvios (if/switch) |",
        "|---|---:|---:|",
    ]
    order = [m for m in MODULE_NAMES if m in totals] + sorted(m for m in totals if m not in MODULE_NAMES)
    for module in order:
        lm, lc, bm, bc = totals[module]
        name = MODULE_NAMES.get(module, module)
        if module == CORE_MODULE:
            name = f"**{name}** (núcleo, SOL-11)"
        lines.append(f"| {name} | {percent(lc, lm)} ({lc}/{lc + lm}) | {percent(bc, bm)} ({bc}/{bc + bm}) |")

    lm, lc, bm, bc = (sum(c[i] for c in totals.values()) for i in range(4))
    lines.append(f"| **Total** | **{percent(lc, lm)}** ({lc}/{lc + lm}) | **{percent(bc, bm)}** ({bc}/{bc + bm}) |")
    lines += [
        "",
        "Sem meta mínima. O relatório completo, classe a classe, está no artifact `relatorio-cobertura` da execução.",
    ]
    print("\n".join(lines))


if __name__ == "__main__":
    main(sys.argv[1])
