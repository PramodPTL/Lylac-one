# Lylac-One — Claude Code instructions

@AGENTS.md

## Claude Code specifics
- The shared rules above (from `AGENTS.md`) apply in full. This file adds only behaviour specific to Claude Code.
- Project instructions load automatically: `Lylac-one-api/CLAUDE.md`, `Lylac-one-admin-web/CLAUDE.md` and `Lylac-One_Frontend/CLAUDE.md` are pulled in the first time you read or edit a file in that folder. Do not read them by hand unless you need one before touching its folder.
- Documentation is linked, never imported. Do not add `@docs/...` imports to any `CLAUDE.md` or `AGENTS.md`; imports load on every session and defeat selective reading. Open docs with the Read tool, guided by the matrix in [docs/README.md](docs/README.md).
- Read only the sections of a doc that the task needs (use offset and limit, or Grep for the heading).
- Keep `AGENTS.md` the single source for shared rules. Put Claude-only notes here, and project rules in the project `CLAUDE.md`.
