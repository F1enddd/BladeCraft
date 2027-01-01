# BladeCraft local diagnostic runner

## Installation
1. Extract the audited BladeCraft project ZIP into a normal folder.
2. Extract these two runner files into the **project root**, beside `gradlew.bat` and `build.gradle`.
3. Double-click `RUN-BLADECRAFT-DIAGNOSTICS.bat`.

## What it does
1. Records Windows, PowerShell and Java environment details.
2. Runs `gradlew.bat --no-daemon --stacktrace clean check build`.
3. If the build succeeds, asks whether to run `tools/test_instance.py`.
4. If you choose Y, it runs `prepare`, `install`, then `launch --no-build`: this downloads/validates public game files, installs the freshly built production JAR into a dedicated isolated instance under `%LOCALAPPDATA%\\BladeCraft\\test-instance`, and launches it offline.
5. It does not use your normal `.minecraft` folder, launcher profile, or account session. Reproduce the issue and close Minecraft normally.
6. Collects Gradle and Python output, the isolated instance's `logs/latest.log` and debug log if present, recent crash reports, JVM crash logs and JUnit HTML report.
7. Creates `diagnostics/BladeCraft-Diagnostics-<timestamp>.zip`.

## Important
- Requires Windows and Java 21. Gradle may download its distribution and dependencies on first run; internet access is required.
- The script does **not** copy anything into your normal Minecraft `mods` folder and does not modify your regular launcher profile.
- Python 3 is required for `tools/test_instance.py`. The runner prefers `py -3`, then falls back to `python`.
- The isolated instance is stored under `%LOCALAPPDATA%\\BladeCraft\\test-instance`; it is separate from the project and from your normal Minecraft installation.
- If the build fails, the game is not launched; the diagnostic ZIP is still created.
- The ZIP may contain local Windows paths, your Windows username, Minecraft logs, chat lines, server addresses or mod names. Review it before sharing.
- Do not send your `.minecraft` folder, account files, launcher profiles, tokens, or passwords.
- If you want only to compile and not launch Minecraft, answer N at the prompt.
