# Brief: Invictus, reviewing ten summarised captures (fixtures)

Read AGENT_BRIEF.md first: its tools, rules and final report all apply.
Only the goal changes. Invictus is a personal day planner. During the day its owner shares
links, screenshots and videos from the phone; each evening a summariser reads them and writes
a short summary with a suggested place to file it. This build runs on invented data (no
server, no account) and the clock is fixed at 22:30, so the app opens **locked on the night
screen**: no tab bar, four steps, one open at a time. Ignore your persona's own goal and the
onboarding part of the brief: there is no sign-up.

Out of scope: pairing, the Claude app, Settings (not reachable while the night lock is on), and
any step that needs a real server. The data is invented: do not report odd names, links or
numbers as bugs.

## Your goal, as your persona

1. Open the last step, "Review and send". At the top is the "Review inbox". Find the captures
   whose line starts "Summarised: suggests ...". There should be **ten** of them. Count them and
   report the number you found.
2. For each of the ten, in order:
   a. Tap "Read the summary" and read it. It has "What it is", up to five points, "Dated" and
      "Suggested route". Tap "Show less" to fold it again.
   b. Decide where it should go using the buttons on that capture (for example Task, Thought,
      Keep, Bin). Judge for yourself whether the summary's suggestion is sensible; you may
      disagree with it. Note, per capture: title, suggested route, the button you chose, and
      whether the summary told you enough to decide (yes / partly / no, with one reason).
   c. Check the capture leaves the list or shows it was filed, and that "Undo" appears if the
      screen offers it. Use Undo once, on any one capture, and check it comes back.
3. One capture says it "could not read" a video (title only). Check the app makes this clear
   before you open the summary, and that the summary does not pretend to know what the video
   says.
4. Relaunch the app once (`gesture.sh relaunch`). Note which captures are still waiting. On
   invented data the list resets on every launch: that is expected, not a bug.

## Report

In findings.json and report.md use the brief's severities. **blocker** = a step above cannot be
done or the app crashes; **major** = wrong data shown (for example a summary under the wrong
capture, a missing summary, fewer than ten), or a control is unreadable or unreachable at your
text size; **minor** and **cosmetic** for the rest. For each bug give the step numbers above,
the screenshots, steps to reproduce, actual and expected result.

Also add to report.md a table of the ten captures (title, suggested route, your choice, enough
to decide?), and one line: how long the whole review took you, in taps.
