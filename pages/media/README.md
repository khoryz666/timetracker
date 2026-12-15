# Walkthrough recording

`pages/media/walkthrough.mp4` is not in this checkout. No Android emulator or
`adb` was available where the web twin was built, so no recording was faked.

## What remains to record

Record 60 to 90 seconds of the real Android app on an emulator in airplane mode
with the DeepSeek key removed and no account names on screen. Keep the file
under 10 MB. Suggested command:

```sh
adb shell screenrecord --bit-rate 2000000 --time-limit 85 /sdcard/walkthrough.mp4
adb pull /sdcard/walkthrough.mp4 pages/media/walkthrough.mp4
ffmpeg -i pages/media/walkthrough.mp4 -vf scale=720:-2 -c:v libx264 -crf 28 -movflags +faststart pages/media/walkthrough.mp4
```

## Walkthrough to show

1. First run Welcome and FindGoal (0:00-0:12).
2. FirstSteps and Start to Today (0:12-0:22).
3. Log: `goal: publish one small game` saves, then Undo (0:22-0:35).
4. Log: `45 min on the game`, `lunch RM 9.50`, `11pm to 6:30` sleep (0:35-0:50).
5. Log: `bus 3` opens the confirm card; Save confirms it (0:50-1:02).
6. Route: Add step and Make today smaller (1:02-1:12).
7. Coach: log row opens Review, then Use this (1:12-1:24).
8. Privacy, AI settings, Backup, all actions say "Only in the Android app" (1:24-1:30).

## Captions

`pages/media/walkthrough.vtt` has a matching English caption track. Update the
cue timings after recording so each caption matches what is on screen.

The page only requests `media/walkthrough.mp4` when the reader presses
Play recording. The video has controls, metadata preload and no autoplay.
