# MusicPanel - project control (3.8)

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
- **Panel**: status line with what the service sees, one big toggle (Ενεργοποίηση / Παύση), "Άνοιγμα ChatGPT", "Διάταξη 70/30", and a hint when the
  Accessibility service is off.

## Files
`MainActivity` (panel UI), `CompanionTapService` (scan loop, screenshot, tap, scroll, layout), `CompanionTapConfig` (prefs, accessibility helpers),
`AutoTapEngine` and `AutoTapPolicy` (tap decisions and label rules), `JumpArrow`, `ScreenSignature`, `SwipeFollow` (scroll helpers),
`LayoutPlan` (split geometry), `SplitLayout` (panel percentage caption), `PanelUx` (palette). `ProjectBook` is an empty placeholder kept only so the
unchanged CI test step still compiles; delete it together with the `ProjectBookTest` line of `.github/workflows/music-panel.yml`.

## Signing
Debug builds are signed with the committed `app/musicpanel-stable.p12` (alias and passwords `musicpanel-stable`, SHA-256
48:44:C2:26:59:E3:1F:A0:8A:26:04:86:CC:EE:13:AA:23:1C:2C:96:F7:47:2D:F9:4C:53:EC:08:B4:1D:FC:FB), so every build updates the installed app in place.
Install only the artifact `MusicPanel-debug-APK`. It is a convenience key, not a secret: keep the repository private. The pinned permanent certificate and
the `MUSICPANEL_SIGNING` secret path in the workflow are unchanged and not used for installs.

## Tests (JVM, no device)
`tests/`: `AutoTapEngineTest`, `LayoutPlanTest`, `SwipeFollowTest`, `SplitLayoutTest`, `PanelUxTest` (pure), `JumpArrowTest` and `ScreenSignatureTest`
(need screenshots/frames: `java ... JumpArrowTest <screenshots> <frames>`). CI runs the three it already knew (`PanelUxTest`, `SplitLayoutTest`, placeholder `ProjectBookTest`).

## Known limits
- Device acceptance of 3.8 is pending: whether ChatGPT exposes its list to Accessibility (status shows `λίστα ναι/όχι`), and how this phone snaps the divider.
- Scrolling follows the newest text only while auto-tap is on; do not scroll through old history while it runs (an old button could be seen as new).
- The swipe fallback can still make the app show its "New chat" pull indicator once per 4 s at most; it did not create a chat in tests on the device.
- Light theme is assumed for the dark-button and arrow detectors.

## Change log
3.1 hybrid tap (labels + pixels), 3.2 dark-button filter, 3.3 stable signature, 3.4-3.7 scroll work and resume arming, 3.8 simple panel: no projects,
opens ChatGPT directly, 70/30 layout, continuous follow-the-end scrolling.
