## For agents working here

Codex: at the start of a session, run `git omni arrive --agent codex` once. It prints what changed in this repo since you last looked, or nothing if nothing did. If the command fails, carry on.

When you commit, end the message with these two trailer lines, together in its last paragraph, so the next agent knows who changed what and why:

    Agent: <your tool, and your role if you have one>
    Why: <the reason for the change, in one line>

## To-do list

This project's shared to-do list is `TODO.md`, one task per line as `- [ ] task`. When you finish a task on it, tick it as `- [x]`. Add work you find but won't do now. Commit the list with the change it belongs to.

## Sending work to the owner's PC

To hand a task to an agent on the owner's PC, push a branch named `omni/orders/<short-id>` to origin. If your git access only lets you push `claude/*` branches, push one of those instead. The branch's newest commit adds `order.md`, saying what to do and how, and ends its message with:

    Omni-To: Claude Code
    Omni-Status: open

Use `Omni-To: Codex` for Codex. To ask a read-only question about another of the owner's projects, also add `Omni-Ask: <that project's folder name>`. Commit any code the order needs on the same branch. The owner approves the order on their PC. The result comes back on the same branch as `report.md`, in a commit with `Omni-Status: done`.
