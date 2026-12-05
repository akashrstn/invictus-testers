# Brief: Invictus, Autonomy settings and the Activity log (fixtures)

Read AGENT_BRIEF.md first: its tools, rules and final report all apply.
Only the goal changes. Invictus is a personal day planner. Things its owner captures (text,
links, photos) are filed either by the app itself or only after he says yes: the Autonomy
screen sets which, per kind of capture. The Activity screen lists everything the app or he did,
newest first, with Undo where one exists. This build runs on invented data (no server, no
account) and its night lock is held on as if it were 22:30, so the app opens **locked on the
night screen**: no tab bar. Only the lock is fixed: every clock and time shown in the app
follows the simulator's real time of day, which is expected, not a bug. Ignore your persona's
own goal and the onboarding part of the brief: there is no sign-up.

Out of scope: pairing, the Claude app, and any step that needs a real server. On invented data
a level you choose is saved and shown, but it does not change how the next capture is filed: do
not test that, and do not report it. The rows in Activity are invented.

## Your goal, as your persona

1. Lift the lock first: tap "Not tonight", type a reason ("settings test") and tap "Unlock".
   The normal app with tabs shows. On the Today tab, open Settings (the gear at the top).
2. Open **Autonomy**. Nine kinds of capture are listed, each with a line saying what the level
   decides, three levels ("Ask first", "Do and tell me", "Do quietly") and a line under them
   saying what happens now. For each kind write down: its name, which level is selected at the
   start (none selected means the line starts "Default:"), and whether you can read all three
   level names in full at your text size.
3. Choose "Do quietly" for Links and "Ask first" for Thoughts. After each tap check that the
   level you tapped shows as selected, that only one level is selected for that kind, and that
   the line under it now describes that level. Say in your own words what each of the three
   levels would do, from the screen alone, and whether "Do and tell me" and "Do quietly" are
   clearly different.
4. Tap Done, open Autonomy again, and check both choices are still selected.
5. Open **Activity**. Check the rows are newest first (read the times), and for each row say
   whether you can tell what was done, to what, by whom ("You" or "Invictus") and when.
6. One row has an **Undo** button (a shift added to Events). Tap it and check the row says it
   was undone. Tap Done, open Activity again: a new row on top should say the capture was
   undone, and the row you undid should offer no second Undo. Rows with nothing to undo must
   not show the button.
7. Close Settings. If Today shows a row that offers to plan tomorrow (it shows only in the
   evening by the simulator's clock), open it, then the step "Review and send": the shift you
   undid should now wait in the review inbox. Say whether it does and how it reads there. If
   the row is not there, say so and move on: not a bug.
8. Relaunch the app once (`gesture.sh relaunch`). Expected: the lock stays lifted. On invented
   data the levels and the Activity rows go back to how they started: expected, not a bug.

## Report

In findings.json and report.md use the brief's severities. **blocker** = a step above cannot be
done or the app crashes; **major** = a level that does not stay selected or shows two levels
selected, an Undo that does nothing or can be used twice, a row whose meaning cannot be told,
or a control that is unreadable or unreachable at your text size; **minor** and **cosmetic**
for the rest. For each bug give the step numbers above, the screenshots, steps to reproduce,
actual and expected result.

Also add to report.md: a table of the nine kinds (name, starting level, all three level names
readable: yes or no), and one line each on whether Autonomy and Activity told you enough to
trust the app to file things on its own.
