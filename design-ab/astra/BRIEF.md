# Brief: redesigned Today screen for the Invictus iPhone app (interactive prototype)

You are designing the next look and feel of Akash's personal planner app (iPhone, SwiftUI, iOS 26). Build ONE self-contained interactive HTML prototype of the Today screen that a person judges on a phone-sized frame (390 x 844 CSS px) for both looks and motion. Another designer gets the same brief separately; the owner will compare the two blind.

## Output
- One file `index.html`, all CSS and JS inline, no network except Google Fonts if you want one. No frameworks, no build step.
- Centre a 390x844 phone frame on the page. Everything happens inside it.
- Works with mouse and touch (pointer events).

## Real data (use exactly this; today is Wednesday 23 December, time now 11:40)
Wake 09:30, sleep 00:30 (set for today).
Done earlier: Morning Teeth Routine 09:35 (4 min), Morning Skin Routine 09:40 (5 min), Medication and Supplements 10:00 (5 min).
Now: COMP0035 "CW1: Read the Brief and List the Deliverables" 11:00 to 12:15, step "Open the CW1 brief", 35 min left. Board Education, module COMP0035.
Later:
- 12:30 to 13:00 Lunch: Tuna and Sweetcorn Pasta (Routines)
- 13:00 to 15:00 free (2 h)
- 15:00 to 16:30 MECH0023: Dam Case Study, Section 2 (Education, module MECH0023)
- 16:30 Afternoon Water (Routines, 2 min)
- 17:00 to 18:15 Gym: Day B (Interests)
- 18:30 to 19:00 Dinner (Routines)
- 19:30 to 21:00 Apply: Markel Summer Internship (Applications)
- 00:15 Night Teeth Routine (Routines, 7 min)

## Decisions already made by the owner (must hold)
1. The block you are in now is the hero of the screen, with Start and Done as real buttons.
2. Swipe a block: right = reschedule (opens a time picker or "later today / tomorrow"), left = not needed. Show it working with real swipe physics, undo toast after.
3. Press and hold a block, then drag it to any time; it snaps to 5 min, shows the exact time while dragging.
4. Free time: gaps under 45 min are just space; bigger gaps are a dashed slot you tap to fill.
5. Header shows wake and sleep time for today (editable later, a tap target is enough), and blocks left.
6. Tabs: Today, Gym, Money, plus a separate floating + button. Goals is NOT a tab; it lives behind a round "You" button at the top right.
7. The + opens quick add: a text field plus a "When" row (Next free gap, Later today, Tomorrow, Pick a time); adding drops it into the timeline with animation.
8. Done on a block that ran over shows a small sheet: "Push the rest of the day back by N min" or "Let me reschedule some". Nothing interrupts while a block runs over.
9. Labels in sentence case ("Plan tomorrow", "Free"); names of things in Title Case ("Night Teeth Routine").
10. Overdue is shown only as a red outline (#FF3B30), never red fill or red text.

## Colour
Board colours, already chosen by the owner and shared with the laptop app (keep these hues; you may derive tints/shades):
Education #3FAFF3, Interests #0C969C, Adventures #726EFF, Applications #B098FA, Routines #08C6AB, Work #8ED86F; modules inside Education: COMP0035 #0993C1, MECH0020 #3FAFF3, MECH0026 #A4C0F9, MECH0023 #6E8BF0.
Text on a coloured block is dark ink, not white.
Everything else is your call: page background, light or dark (or both with a toggle), accent colour, depth, materials.
The owner avoids: yellow, brown, orange, plain red, plain pink, plain blue. No pastel washes or faint tints for blocks: he likes vivid solid colour.

## Craft bar
- Type: SF Pro (use -apple-system, system-ui fallbacks). One display face for the big title is allowed.
- Icons: thin precise line icons (SF Symbols style), consistent size and weight. Draw them as inline SVG.
- Motion: springs for anything that follows a finger (swipe, drag, sheet); quick ease-out (about 200 ms) for taps and state changes; nothing blocks input; respect prefers-reduced-motion.
- Haptic moments (Start, Done, drop at a time, undo): show them with a subtle visual pulse since a browser can't buzz.
- Done should feel satisfying (the block ticks and folds away, the "left" count updates).
- No lorem ipsum, no invented features beyond this brief.
- It should feel like a top-tier Apple Design Award app, not a template.

## Judge
Owner picks blind which prototype he prefers on looks, motion and how well it works for his day.
