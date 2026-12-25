---
name: full-send
description: Take the current change all the way to master unattended - open a PR, loop with a reviewer agent until it approves, then merge. Use only when the user says "full send" or types /full-send.
---

# Full send

"Full send" is the user's go-ahead to commit, push, open a PR, start reviewer agents and merge into `master`, without asking again. It covers the change they mean and nothing else. It never covers a release: only the user starts `/release`.

Write code the way the repo asks, pstack included. From step 3 on, follow this skill instead of the pstack playbooks for PRs, babysitting, shipping and autopilot.

## Steps

1. **Finish the change.**
   - If you're on `master`, make a branch. If the checkout holds other uncommitted work, leave it out of the commits and name it in the report.
   - Update `docs/` in the same PR, as `AGENTS.md` says under "When a design changes".
   - Done when `git diff origin/master` plus your uncommitted files is exactly this change.

2. **Prove it.** The repo has no CI, so these runs are the only checks. Run the ones that apply at the same time:
   - `mod/` changed: `cd mod && ./gradlew runGametest` prints "All N required tests passed".
   - Something the client draws or handles changed: `tools/clienttest.sh` passes. If `git config inkmagic.testHost` prints nothing, ask before running client tests locally.
   - Docs or code comments changed: `python -I tools/docs/check_links.py` finds 0 broken links.
   - Anything else, such as a script: run it and check its output.

3. **Open the PR.** Merge the latest `origin/master` into the branch, commit, push, and open a PR that's ready for review, not a draft. Write a short body: why, what changed, what you ran and its result, and known limits. Add screenshots if a screen changed.

4. **Review loop.** Start one reviewer agent with the [brief below](#reviewer-brief) and wait for it (`run_in_background: false`). Then:
   - **Judge each finding yourself.** Fix the ones that are right and worth it. Decline the rest with a one-line reason. Don't grow the PR: a real problem outside this change becomes a GitHub issue labelled `needs-triage`.
   - **After fixes,** rerun step 2, push, and reply on the PR with what you fixed and what you declined.
   - **Start a fresh reviewer** with the same brief plus every earlier finding and your answers.
   - Done when the verdict is `APPROVE` for the PR's current head commit. A new commit needs a new review.

5. **Merge.** Check that the PR is mergeable. If `master` moved, merge it in and rerun step 2; the approval still counts if there were no conflicts. Then:

   ```sh
   gh pr merge <number> --squash --match-head-commit <head sha>
   ```

   Never use `--admin`. Done when `gh pr view <number> --json state,mergeCommit` says `MERGED` and `origin/master` contains that commit after a fetch. Then switch to `master` and pull, unless other uncommitted work is in the way.

6. **Report:** the PR link, the merge commit, what you ran, how many review rounds it took, and the findings you declined and why. Say that players get the change in the next release.

## Reviewer brief

Give the reviewer the PR link, the head commit, the user's goal in their own words, and this:

> Review this PR as someone who didn't write it. Read `AGENTS.md`, the diff, the code around it, and the docs for the system it touches. Check `docs/dropped.md` and `docs/vision.md` for decisions it contradicts.
>
> Look for bugs, broken saves or settings, cases the tests miss, docs that no longer match the code, and anything beyond the goal. Prove a finding by running or quoting the code where you can. Don't edit files, switch branches, push or merge.
>
> Post one comment on the PR. Its first line is `APPROVE <head sha>` or `CHANGES <head sha>`. Then list the findings, each with its file and line, what goes wrong, and whether it's **blocking** or **optional**. Blocking means a player or the server would hit it, or it contradicts a decision in the docs. Use `CHANGES` only if something is blocking. If an earlier finding was declined, accept the reason or say what it gets wrong.
>
> The repo is public: no player names. Return the same text as your answer.

The verdict is a comment because GitHub doesn't let an account approve its own PR.

## When to stop and ask

Leave the PR open, then ask the user with the PR link, the problem and your recommendation when:

- the reviewer still blocks on a finding you've declined, or three rounds end without an approval;
- a test fails and you can't fix it within this change;
- the change contradicts a decision in `docs/` that the user hasn't already overruled;
- it would need something the go-ahead doesn't cover, such as a release, deleting data or restarting a server with players on it.

Decide everything else yourself and list it in the report.
