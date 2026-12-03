# Action Cards demo
Standalone Android visual prototype of three supplied action-card examples. Greek text, white cards, black pill buttons, scrolling and split-screen support. The third action label is an illustrative completion because the screenshot crops it. All clicks display local feedback only. No chat integration, external app control, permissions, network or background services. Separate application ID gr.actioncarddemo.app; no modifications to MyMusic or MusicPanel.

## 1.1
Pinned local demo composer with manually selected idle/responding visual state, a simulated stop button, and state preservation on Activity recreation. All controls remain local; no connection to any chat or other app.

## 1.2
Local correct/wrong tap counts classify actual demo controls by their state before the press. The simulation-state toggle is a setup control and is excluded. Stop is counted as a responding-state press before it switches the demo to idle. Counts survive Activity recreation; a new session starts at zero. No external monitoring or automation.
