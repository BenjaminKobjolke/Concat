# PR #916: the window lends the project it has open to an agent

- Upstream PR: https://github.com/jub0t/Concat/pull/916 (opened 2026-11-28 as a draft)
- Head: `BenjaminKobjolke:feat/lend-open-project`, base: `jub0t/Concat` `main`
- Feature description for users: [`docs/MCP.md`](../MCP.md), "The project on screen"

## What the branch is

One signed-off commit (`68224c5a`) on top of `upstream/main` at `22dcbdc7`. It is **not** a
branch of the fork's `main`: `main` carries fork-only files and changes that must not reach
the PR.

The commit was built from these fork commits, cherry-picked in this order and squashed:

| Fork commit | Content |
|---|---|
| `c3037d4c` | `concat-api`: the `Lender` trait, the lending in `adopt` / `close`, its tests |
| `c754ba61` | the window's lender, the Remote edit sheet, locales, MCP docs and tool texts |

Both applied without conflicts. `tools/mcp_setup.bat` is fork tooling and is not in the PR.

## Checked on the branch

- `cargo fmt --all --check`, `scripts/locales.py --check` (0 missing, 0 stale).
- `cargo test -p concat-api -p concat-mcp`, and the window's `i18n` tests.
- `cargo clippy -p concat-api -p concat-mcp --all-targets -- -D warnings` and
  `cargo clippy -p concat --lib --profile test -- -D warnings`.

Not run on the branch: the whole workspace's tests and Clippy.

## Changing the PR later

Work on the PR branch, never on `main`:

```sh
git fetch --no-tags upstream
git switch feat/lend-open-project
# edit, then
git commit -s -m "fix(mcp): ..."
git push origin feat/lend-open-project
```

A fix made on `main` first is cherry-picked onto the branch the same way.
