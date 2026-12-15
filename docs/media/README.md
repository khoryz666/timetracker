# Walkthrough recording

`docs/media/walkthrough.mp4` is a real recording of the debug Android app on the
API 35 emulator in airplane mode, with no DeepSeek key and no account names on
screen. It is 2 min 19 s, 780 × 1688, 1.7 MB. It was recorded with
`adb shell screenrecord --bit-rate 900000` and re-encoded with ffmpeg
(`tpad=stop_mode=clone:stop_duration=4`, x264 CRF 30). screenrecord writes no
frames while the screen is still, so the pad keeps the last screen on view.

It shows first run (Welcome, goal, steps, a new step that keeps the time and
place), Today, Focus, proof and Done for today, Route with the next step
tomorrow, local Log entries (focus, spending with Undo, the uncertain `bus 3`
card, sleep), Coach findings, the weekly review, Hard day and Rest today, Life
in RM, and Your data.

`docs/media/walkthrough.vtt` is the matching English caption track.
`docs/media/poster.jpg` is the frame at 1 s.
