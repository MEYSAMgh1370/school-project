# AGENTS.md

These instructions apply to future Codex sessions in this repository.

## Codex Workflow

- Use this file and the repository skills under `.codex/skills/` and `.agents/skills/`. `CLAUDE.md` and `.claude/` govern Claude sessions.
- Use `docs/superpowers/` for historical implementation context. Confirm status in OpenSpec and the working tree before acting on an old checklist.

## Documentation Discipline

- Read [`openspec/project.md`](openspec/project.md) first, then the relevant current specification, change proposal, decision record, or legacy source document before modifying code.
- For implementation, refactoring, bug-fixing, review, security, performance, module-boundary, database, or transaction work, apply [`disciplined-engineering`](.codex/skills/disciplined-engineering/SKILL.md).
- Apply [`new-module`](.agents/skills/new-module/SKILL.md) for new top-level modules, [`design-page`](.agents/skills/design-page/SKILL.md) for new or substantially reworked pages, and [`ux-review`](.agents/skills/ux-review/SKILL.md) for reviews of existing pages.
- Inspect the implementation and tests to confirm current behavior. Source code and tests are stronger evidence than existing Markdown.
- Report conflicts between documentation and code instead of silently choosing one.
- Never assume AI-generated Markdown is correct.
- Create or update a change proposal before substantial behavioral changes.
- Keep current specifications separate from future ideas, roadmaps, and historical notes.
- Update the relevant specification or decision record when behavior intentionally changes.
- Do not change documentation merely to justify a bug or accidental behavior.
- Run the relevant tests after implementation and report what was run.
- Keep documentation concise, evidence-based, and linked to implementation when practical.

## IntelliJ MCP

- When the `idea` MCP server is available and IntelliJ has the active checkout open, prefer its symbol search, call hierarchy, and inspections for Java work. Use `get_file_problems` or `lint_files` to inspect edited Java files when available. Run the relevant Maven tests as usual.
- IntelliJ tools operate on the checkout open in the IDE. Confirm the checkout before using IDE tools that modify files.
- If IntelliJ is unavailable or has a different checkout open, use `codegraphcontext` for targeted Java symbol and call-chain queries when the session's worktree is indexed. Scope queries to that worktree and verify important results against the current source. Use local search when the index is missing or stale, and use Maven for verification in the active worktree.

## Safety Boundaries

- Do not expose secrets from configuration files.
- Do not delete historical or unclear documentation unless the user explicitly approves the move or removal.
- Do not invent business rules to fill gaps in the docs. Mark gaps as unresolved questions.
- Do not modify application behavior as part of a documentation-only task.
