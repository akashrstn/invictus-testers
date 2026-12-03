# Brief: Invictus, planning tomorrow on the night screen (fixtures)

Read AGENT_BRIEF.md first: its tools, rules and final report all apply.
Only the goal changes. Invictus is a personal day planner. This build runs on invented data
(no server, no account) and the clock is fixed at 22:30, so the app opens **locked on the
night screen**: no tab bar, a "+" button, four steps, one open at a time. Ignore your
persona's own goal and the onboarding part of the brief: there is no sign-up.

Out of scope: pairing, the Claude app (it is not installed on this phone), and any step that
needs a real server. The data is invented: do not report odd names or numbers as bugs.

## Your goal, as your persona

**noah and clara: plan tomorrow from start to end.**
1. Open "Today in review" and look at today: what is done, not needed, carried to tomorrow.
   Change one block's state if the screen lets you.
2. Open "Next chunks": pick a next chunk and place it in tomorrow. The place-a-chunk sheet
   shows tomorrow in miniature; a free gap is a dashed block you tap; the chunk then sits in
   the slot, outlined "Here". Place it, then check it shows as picked. Try taking it off and
   placing it again once.
3. Open "Meals, gym and wishes": pick a meal, pick a gym split for tomorrow, and type a wish
   (for example "Swim before lunch") and add it.
4. Open "Review and send" and tap "Send to Claude". Expected: a "Pasted to your clipboard"
   message (Claude is not installed, so nothing else opens; that is fine and not a bug). The
   lock stays on afterwards: on invented data no plan comes back. Not a bug either.
5. Then: relaunch the app once (`gesture.sh relaunch`) and check that your picks are still
   there and the app opens on the night screen again.

**sven: refuse to plan tonight.**
1. Look at the night screen and its steps, open one step.
2. Tap "Not tonight". A sheet asks you to finish the sentence "Not tonight because …" and
   lists what it costs. Check that "Unlock" stays dimmed with 0, 1 and 2 characters typed,
   then type a reason ("too tired") and tap "Unlock".
3. Expected: the lock lifts and the normal app (with tabs) shows, with a line saying the
   morning opens on the planning sheet. Look around Today briefly, then relaunch once and
   check the lock does not come back tonight.

## Report

In findings.json and report.md use the brief's severities. **blocker** = a step of the goal
above cannot be done, the app crashes or loses what you picked; **major** = the step can be
done only with a workaround, wrong data is shown, or a control is unreadable or unreachable
at your text size; **minor** and **cosmetic** for the rest. For each bug give the step
numbers above, the screenshots, steps to reproduce, actual and expected result.
