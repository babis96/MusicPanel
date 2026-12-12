# MusicPanel - project control (3.10)

## Purpose
A small control panel that sits in the lower ~30% of a split screen while ChatGPT uses the upper ~70%.
Opening MusicPanel opens ChatGPT beside it, sets the split to 70% chat / 30% panel, and waits. The user picks the conversation in ChatGPT
and presses "Ενεργοποίηση"; from then on the helper follows the newest text and taps the continuation button the chat shows.
No projects, tasks, history, exports, imports or share intake exist any more (removed in 3.8).

## Behavior
- **Start / reopen**: auto-tap is paused, ChatGPT is launched with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_LAUNCH_ADJACENT` (package launch intent, so the
  open conversation is resumed), and the service is asked to fix the layout.
- **Layout 70/30** (`LayoutPlan`, service `layoutTick`): finds the MusicPanel window, the ChatGPT window and the split divider with the accessibility
  window list; if the panel is not within 26-36% it drags the divider (500 ms gesture) towards 30% panel; up to 3 attempts in 25 s; the system snaps
  to its own 1/3 point, which is accepted. Works while auto-tap is paused. The "Διάταξη 70/30" button repeats it.
- **Scroll (follow the newest text)**, active while auto-tap is on, also while the chat is thinking: every scan it scrolls if the chat can move and stops
  when it is at the end; it starts again as soon as it can move. Methods in order: the chat list's own `ACTION_SCROLL_FORWARD` (false at the end, so no
  overscroll), the round "jump to bottom" arrow (`JumpArrow`), swipes verified by the upper half of the screen really moving (`SwipeFollow`, 4 s backoff
  after a swipe that moves nothing, so the pull-up "New chat" gesture is not provoked). Setting `auto_scroll=false` turns it off.
- **Tap** (`AutoTapEngine`): candidates are dark filled wide buttons (accessibility labels plus a screenshot search; outlined buttons are ignored; labels like
  Send/Delete/Pay are never tapped). A button is tapped only after a finished answer, when exactly one new button appeared. Right after activation it first
  scrolls to the end, then taps the button waiting there once (the lowest if several). Safety stops: several new buttons at once, a tap not confirmed within 25 s.
  No tap limit unless `auto_tap_cap` is set above 0.
- **Error recovery (3.9)** (`ChatError`, `RecoveryFlow`, service `runRecovery`): when the chat shows "You've reached the maximum length for this conversation"
  or a failed message stream ("Error in message stream", "Something went wrong", ...; the error text must be the lowest content on screen, seen on two
  consecutive scans), the helper opens a new conversation and sends the command that could not run: the button waiting at the end (maximum length) or the
  last tapped command (stream error). New conversation: the banner's "Start new chat" button, else the menu button (top-left) and the sidebar's "New chat".
  Then it writes the command into the composer (`ACTION_SET_TEXT`), checks it, taps send (send button, else the composer's right edge) and waits for the
  answer to start. Every step has a time limit; on failure it stops, copies the command to the clipboard and says why. At most 3 recoveries in 10 minutes.
  It never deletes anything (see Known limits). Setting `auto_recover=false` turns it off.
- **Reopening after a close (3.10)** (`RestartPolicy`, `CrashDialog`, `MusicPanelApp`; only while the helper is running):
  (1) the app records every uncaught crash (shown in the panel for 10 minutes) and schedules the panel to reopen 2.5 s later via `AlarmManager`
  (not again if it crashed less than 30 s before); (2) the service writes a heartbeat; a start that finds state "running" and a heartbeat younger than
  2 minutes was a crash or kill, so it relaunches the panel, which reopens ChatGPT and the split without pausing the helper (max 3 per 10 minutes, then
  it pauses); (3) while running, if ChatGPT is missing for 15 s while the MusicPanel window is on screen, the service launches ChatGPT again (45 s
  apart, max 4 per 10 minutes, then it stops) and re-arms the scroll-to-end plus one tap; (4) the system dialog "... keeps stopping / isn't responding"
  (package `android`, known wording only) is closed with its "Close app" button. If the user left for another app (panel not visible) nothing is relaunched.
  The panel has a button to the battery optimization settings; exempt MusicPanel so Android does not kill it.
- **Panel**: status line with what the service sees, one big toggle (Ενεργοποίηση / Παύση), "Άνοιγμα ChatGPT", "Διάταξη 70/30", and a hint when the
  Accessibility service is off.

## Files
`MainActivity` (panel UI), `CompanionTapService` (scan loop, screenshot, tap, scroll, layout), `CompanionTapConfig` (prefs, accessibility helpers),
`AutoTapEngine` and `AutoTapPolicy` (tap decisions and label rules), `JumpArrow`, `ScreenSignature`, `SwipeFollow` (scroll helpers),
`ChatError` and `RecoveryFlow` (error text rules and the recovery state machine), `RestartPolicy`, `CrashDialog` and `MusicPanelApp` (reopening after a close), `LayoutPlan` (split geometry), `SplitLayout` (panel percentage caption), `PanelUx` (palette). `ProjectBook` is an empty placeholder kept only so the
unchanged CI test step still compiles; delete it together with the `ProjectBookTest` line of `.github/workflows/music-panel.yml`.

## Signing
Debug builds are signed with the committed `app/musicpanel-stable.p12` (alias and passwords `musicpanel-stable`, SHA-256
48:44:C2:26:59:E3:1F:A0:8A:26:04:86:CC:EE:13:AA:23:1C:2C:96:F7:47:2D:F9:4C:53:EC:08:B4:1D:FC:FB), so every build updates the installed app in place.
Install only the artifact `MusicPanel-debug-APK`. It is a convenience key, not a secret: keep the repository private. The pinned permanent certificate and
the `MUSICPANEL_SIGNING` secret path in the workflow are unchanged and not used for installs.

## Tests (JVM, no device)
`tests/`: `AutoTapEngineTest`, `LayoutPlanTest`, `SwipeFollowTest`, `ChatErrorTest`, `RecoveryFlowTest`, `RestartPolicyTest`, `SplitLayoutTest`, `PanelUxTest` (pure), `JumpArrowTest` and `ScreenSignatureTest`
(need screenshots/frames: `java ... JumpArrowTest <screenshots> <frames>`). CI runs the three it already knew (`PanelUxTest`, `SplitLayoutTest`, placeholder `ProjectBookTest`).

## Known limits
- Android may refuse to start an activity from the background after a crash (the panel then shows "το Android δεν επέτρεψε"), and it may leave a crashed
  Accessibility service switched off: if the panel says the service is not active, toggle it in Settings > Accessibility. Whether this phone allows both is unverified.
- Deleting the old conversation after a recovery is NOT implemented on purpose: it is irreversible and the menu labels are unverified on the device. To add it
  safely we need screenshots of the conversation menu and the delete confirmation, and it should start as an opt-in setting.
- Recovery text rules cover English and basic Greek; the exact wording of the stream error on this phone is unverified (add its text to `ChatError`).
- The sidebar path ("New chat") and the composer's send button are unverified on the device; a failure stops with the reason and the command in the clipboard.
- Device acceptance of 3.8 is pending: whether ChatGPT exposes its list to Accessibility (status shows `λίστα ναι/όχι`), and how this phone snaps the divider.
- Scrolling follows the newest text only while auto-tap is on; do not scroll through old history while it runs (an old button could be seen as new).
- The swipe fallback can still make the app show its "New chat" pull indicator once per 4 s at most; it did not create a chat in tests on the device.
- Light theme is assumed for the dark-button and arrow detectors.

## Change log
3.1 hybrid tap (labels + pixels), 3.2 dark-button filter, 3.3 stable signature, 3.4-3.7 scroll work and resume arming, 3.8 simple panel: no projects,
opens ChatGPT directly, 70/30 layout, continuous follow-the-end scrolling, 3.9 error recovery (new conversation with the same command), 3.10 reopening the panel and ChatGPT after a crash or close.
