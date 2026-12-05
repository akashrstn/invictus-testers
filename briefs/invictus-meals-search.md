# Brief: Invictus, meals, search and the Stuck list (fixtures)

Read AGENT_BRIEF.md first: its tools, rules and final report all apply.
Only the goal changes. Invictus is a personal day planner. It plans a week of meals from its
owner's recipes and can search everything he has captured. This build runs on invented data (no
server, no account) and its night lock is held on as if it were 22:30, so the app opens **locked
on the night screen**: no tab bar, a "+" button, four steps, one open at a time. Only the lock is
fixed: every clock and time shown in the app follows the simulator's real time of day, which is
expected, not a bug. Ignore your persona's own
goal and the onboarding part of the brief: there is no sign-up.

Out of scope: pairing, the Claude app, and any step that needs a real server. The meals, notes
and captures are invented: do not report odd names or numbers as bugs.

## Your goal, as your persona

**Part A, meals on the night screen.**
1. Open the step "Meals, gym and wishes". Tomorrow's breakfast, lunch and dinner come from the
   meal plan, with a line about protein. Write down the three meals and the protein line.
2. Tap "Swap" on dinner, pick another meal from the list, and check dinner now shows your
   pick. Swap it once more. Say whether it was clear what you were swapping and for what.
3. Tap "+" and then "What should I eat?". It shows the next planned meal and what the pantry
   can make. Tap "Ate it" and check the next meal moves on. Close it.

**Part B, search.**
4. Lift the lock: tap "Not tonight", type a reason ("search test") and tap "Unlock". On the
   Today tab, pull the screen down from near the top until a search field shows.
5. Search "heat pump". Results come in two groups, captures and notes. Report what each group
   holds. Then search "coefficient" (a word that is only inside a capture's summary) and check
   an old capture about heat pumps is found.
6. Search a word that cannot match ("zebrafinch"): check the app says nothing was found, in
   plain words, and close search.
7. Today also lists a planned meal as a block. Open one and check its Done button reads
   "Ate it"; tap it and check the block shows as done.

**Part C, the Stuck list.**
8. Open Settings and find "Stuck". For each item say whether you can tell what is stuck, why,
   and what to do about it. Clear one item if the screen lets you and check it leaves.

9. Relaunch the app once (`gesture.sh relaunch`). Expected: the lock stays lifted (you chose
   "Not tonight" for tonight). On invented data the meals, search results and the Stuck list
   go back to how they started: expected, not a bug.

## Report

In findings.json and report.md use the brief's severities. **blocker** = a step above cannot be
done or the app crashes; **major** = wrong data shown (a swap that shows another meal, a search
that misses the heat pump capture, a result under the wrong group), or a control is unreadable
or unreachable at your text size; **minor** and **cosmetic** for the rest. For each bug give the
step numbers above, the screenshots, steps to reproduce, actual and expected result.

Also add to report.md: the three searches with what each returned, and one line each on
whether the meal plan and the Stuck list told you enough to act.
