# Minfullness

A meditation tracker with a frog. One file, no build step: `index.html`.

- **Today**: log meditations for today or an earlier day, and mark the challenge done
- **Challenge**: commit to one meditation for 30 days and hop across 30 lily pads
- **Notes**: goals, and benefits you've noticed
- **History**: calendar, totals, longest streak

Rules worth knowing:

- A streak is consecutive days with at least one meditation. It survives until the end of today.
- A challenge needs 30 completed days. A missed day pauses it and does not reset it.

Published as a claude.ai artifact it saves to the artifact's private per-person database
(capabilities `db` and `user`). Opened anywhere else it saves to that browser's localStorage.
