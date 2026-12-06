---
name: dev-loop
description: Plan, delegate, and verify multi-file development work in Codex. Use for substantial features, bug fixes, refactors, or an explicit Dev Loop request. Handle small edits directly.
---

# Dev Loop

## Plan

1. Read `openspec/project.md` first and apply the repository's [disciplined-engineering workflow](../../../.codex/skills/disciplined-engineering/SKILL.md). Confirm the relevant OpenSpec expectations against source and tests.
2. Define observable acceptance criteria and the smallest set of changes that meets them. Identify file ownership, dependency order, and any required OpenSpec update.
3. Apply [new-module](../new-module/SKILL.md) before planning a new module. Apply [design-page](../design-page/SKILL.md) before implementing a new or substantially reworked page.

## Execute

Use Codex subagents for independent, file-scoped work when the session allows delegation and it would help. Keep small or tightly coupled work in the main session. The main session keeps its selected model.

- `code_explorer` maps current behavior and module boundaries without editing.
- `task_implementer` owns a backend task, including targeted verification.
- `ui_implementer` owns a JTE, Alpine.js, or Bulma task, including targeted verification.

Choose the matching project agent when the spawn tool supports custom roles. Its TOML file in `.codex/agents/` defines the model and reasoning effort. With generic subagents, read the matching TOML, include the relevant instructions in a self-contained prompt, and pass its model and effort when the tool and session support those overrides. Use session defaults if the configured model or override is unavailable. If delegation is unavailable, implement directly and use the same acceptance criteria.

Give each worker the goal, relevant OpenSpec and source references, permitted files, acceptance criteria, and verification commands. For UI work include `DESIGN.md`, neighboring templates, and the `:root` tokens in `src/main/resources/static/css/app.css`. Ask for changed files, commands and results, and blockers. Run parallel work only for non-overlapping edits and checks that can safely run together. Sequence dependent work and pass along the verified interfaces or decisions it needs.

## Review and verify

Review the integrated diff against the acceptance criteria. Check that module calls use public facades, named interfaces, or events and that tenant and authorization behavior follows the current conventions. For UI work, check direction, date and digit formatting, and the school's week start against the locale and school settings.

Run the smallest applicable check on the integrated changes:

- Affected flow: `./mvnw test -Dtest=<RelevantFlowIntegrationTest>`. Most flow tests need Docker for Testcontainers.
- Module boundary change: `./mvnw test -Dtest=ModularityTests`.
- JTE changes: verify template compilation and the affected page flow.
- Broader CI check when warranted: `./mvnw -B verify`.
- Documentation-only changes: `git diff --check`.

Fix issues within scope and rerun affected checks. Report the result, commands run, and any verification that was blocked. Commit, push, or merge only when authorized.
