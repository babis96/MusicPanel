# MusicPanel
Separate Android companion APK (gr.musicpanel.app), for visual co-use with the installed MyMusic app only. Does not modify or replace com.mymusicapp. Explicit tap opens MyMusic in an adjacent window using Android multi-window support; the device may choose full screen instead. If necessary use the system Recent apps split-screen menu. There is no cross-application Activity Embedding opt-in in the unchanged MyMusic manifest, so this is not same-task embedding. No permissions, no screen capture, no control of other apps, no services, no network. Use MyMusic's own playback controls. Build: gradle -p music-panel :app:assembleDebug :app:lintDebug. Real split-screen acceptance requires the user's physical device.

## 1.1 compact layout
One user-operated, state-dependent primary button. Compact sizing in short split-screen windows. Target panel/player proportions 1/3 and 2/3, manually controlled by the Android divider. Both window orders depend on the Android system UI. No automatic external taps, screen capture, or cross-app control. MyMusic remains unchanged. Physical device acceptance of the new layout remains pending.

## 1.3 Action Cards visual companion
Preserves the user's explicit target selection gr.actioncarddemo.app and existing manifest query. Corrected display labels, smaller multi-window layout and manual divider instructions. The OS owns actual ratio and order. The finite Action Cards presentation is operated using its own controls, not this companion. No screen reading, cross-app clicks, external control or background services.
