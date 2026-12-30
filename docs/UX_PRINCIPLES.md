# UX principles

Chess Lab should help players understand positions and act on what they learn. Use these principles when reviewing or changing a screen. Check the running app at the relevant screen sizes and in each interaction state.

## Give each state a purpose

Identify the player's main task in the collapsed, expanded, and exploring states. Put the information needed for that task first. Expansion should reveal useful detail or actions that justify opening it.

For example, the collapsed review card shows the selected move and its explanation. The expanded card can offer Retry and Show line when those actions are available. The game report and advantage graph belong in the expanded view.

## Establish a clear hierarchy

Lead with the chess insight. Give supporting numbers, controls, and secondary information less visual weight. Use typography, spacing, and alignment before adding another border, chip, or panel.

Check whether a label, badge, or value adds information that is already visible nearby. A suggested move can be named in an explanation; a separate chip repeating it needs a distinct purpose.

## Reveal information when it is useful

Show actions when they can be used and details when the player requests them. Keep important actions discoverable. Prefer a meaningful state or action over instructions that repeat what a familiar control does.

For example, Show line should be available when there is a continuation to explore. A persistent instruction to swipe up adds little once the card has an obvious expansion control.

## Keep positions predictable

Keep the board, card header, and navigation stable as the player steps through moves. Reserve space for changing indicators where practical. Check long explanations, captures, and transitions into and out of exploration for unexpected shifts.

## Keep settings in context

Separate persistent display preferences from the current move's explanation. If a setting is useful during review, make its effect clear and keep it visually secondary. Check that toggles consistently affect the board and any related card content.

## Preserve feedback and accessibility

Communicate meaningful states such as analysis in progress, errors, and exploration. Avoid repeating the same status across multiple surfaces. Give icon controls accessible names, preserve usable touch targets and contrast, and avoid relying on color alone.

## Review changes in context

Compare collapsed and expanded cards on a normal move, a mistake, and an explored variation. Check narrow and wide layouts, ratings and lines toggled off, and long text. Ask what each element helps the player understand or do. Remove duplication and verify the resulting layout in the running app.

## Share visual evidence

For UI changes, capture the updated running app and inspect the result before sharing it. Include screenshots of the relevant states in the handoff. Use a GIF or video when motion or transitions are part of the change. Name the platform and any limitations. If the app cannot be run or captured, report the blocker and the visual checks still needed.
