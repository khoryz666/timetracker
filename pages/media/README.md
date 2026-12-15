# Walkthrough recording

`pages/media/walkthrough.mp4` is a real recording of the debug Android app on the
API 35 emulator in airplane mode, with no DeepSeek key and no account names on
screen. It is 73 seconds, 780 × 1688, 6.2 MB, recorded with:

```sh
adb shell screenrecord --bit-rate 900000 --size 780x1688 --time-limit 90 /sdcard/walk.mp4
adb pull /sdcard/walk.mp4 pages/media/walkthrough.mp4
```

It shows first run (Welcome, FindGoal, FirstSteps), Today, local Log entries
(focus, spending with Undo, uncertain `bus 3` confirm card, sleep, goal), Today
and Route, the local Coach findings and questions, the on-device Review draft,
Life, and Privacy.

`pages/media/walkthrough.vtt` is the matching English caption track. The page
only requests the video when the reader presses Play recording. The video has
controls, metadata preload and no autoplay.
