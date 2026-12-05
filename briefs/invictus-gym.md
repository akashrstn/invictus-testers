# Brief: Invictus, logging gym sessions (fixtures)

Read AGENT_BRIEF.md first: its tools, rules and final report all apply.
Only the goal changes. Invictus is a personal day planner with a gym section. This build runs on
invented data (no server, no account) and its night lock is held on as if it were 22:30, so the
app opens **locked on the night screen**: no tab bar. Only the lock is fixed: every clock and
time shown in the app follows the simulator's real time of day, which is expected, not a bug. Ignore your persona's own goal and the onboarding part of the
brief: there is no sign-up.

Out of scope: pairing, the Claude app, and any step that needs a real server. The splits,
exercises and weights are invented: do not report odd names or numbers as bugs.

## Your goal, as your persona

1. Lift the lock first: tap "Not tonight", type a reason ("gym test") and tap "Unlock". The
   normal app with tabs shows. Open the **Gym** tab.
2. Session one. The top card names the next exercise. Tap Start. On the exercise screen each
   set is a button marked "to do". Tap set 1: the log screen shows reps and weight with plus
   and minus columns for your thumb. Change reps and weight at least once each way, save the
   set, and carry on until every set of that exercise is saved. Go back and check each set
   shows as done. Then do the same for **every other exercise in that split**.
3. Note for each exercise: the reps and weight the screen offered first, what you saved, and
   whether anything was missing ("?" for sets, "No weight") or confusing.
4. Session two. Open a **different split** from the split buttons at the top and log every
   set of at least two exercises there.
5. Suggested targets. Some exercises show a suggestion line with a "Use target" button (in the
   invented data, "Cable row" in the Pull split has one). Open it, read the suggestion, tap the
   button, then open set 1 and check the reps and weight offered match the suggestion. Say
   whether the suggestion read as a sensible next step from the last session shown.
6. After your two sessions, look again at an exercise you logged in session one: does it now
   suggest a target, or show your last numbers? Report exactly what it shows.
7. Relaunch the app once (`gesture.sh relaunch`). Expected: the lock stays lifted (you chose
   "Not tonight" for tonight), and the sets you saved today still show as done on their
   splits, because the phone keeps them. Only the "Last sessions" list under an exercise goes
   back to the invented history: on invented data the server side resets on every launch.
   Report anything else that changed.

## Report

In findings.json and report.md use the brief's severities. **blocker** = a step above cannot be
done, the app crashes, or a saved set is lost before the relaunch; **major** = wrong numbers
shown (a set saved as other reps or weight than you chose, a target that does not match its
suggestion), or a control is unreadable or unreachable at your text size or with one thumb;
**minor** and **cosmetic** for the rest. For each bug give the step numbers above, the
screenshots, steps to reproduce, actual and expected result.

Also add to report.md a table of every set you logged (split, exercise, set, offered, saved),
and one line: how many taps one set took you from the exercise screen to saved.
