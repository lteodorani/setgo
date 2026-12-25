Build a native Android EMOM (Every Minute On the Minute) workout clock app in the current working directory, and initialize/maintain it with Git version control (with clean commits).

## Core Concept
In an EMOM workout, the user starts a set of exercises at the beginning of each interval (typically every 1 minute, or every 2, 3, or N minutes—E2MOM, E3MOM, etc.), performs the target reps as fast as possible, and uses the remaining time in the interval to rest. Workouts commonly run 10–30+ minutes.

## Workout Configuration & Saved Timers
- Allow creating, editing, renaming, deleting, and selecting multiple saved named timers.
- Each timer must support configuring:
  - Interval length in minutes (default: 1, supports 2, 3, or more minutes per round)
  - Number of rounds/sets
  - Rest period in minutes between sets (optional / 0 if none)
  - Optional per-round exercise/rep notes (keep setup fast and uncluttered)

## Timer Display & Controls
- Tap the clock to pause/resume (with clear visual state when paused; include secondary controls for reset, skip/previous round, and start/stop).
- Show a prominent clock readout alongside a progress indicator/bar that fills smoothly as time elapses.
- Support selectable timer bar formats (e.g., linear bar, segmented round bar, radial/ring gauge).
- HUD / metadata display:
  - Total workout duration (minutes)
  - Number of sets/rounds (and current round / total rounds)
  - Current phase (Work/Active interval vs. Rest between sets)

## Audio & Voice Cues
- Use reliable Android audio/TTS cues that work during active workouts (respecting mute/volume states and audio focus):
  - At 30 seconds remaining in a 1-minute interval (or midpoint for multi-minute intervals, if applicable): short beep.
  - At 10 seconds remaining: voice cue "10 seconds left".
  - At 3, 2, and 1 seconds remaining: one beep per second (3 beeps total).
  - At the start of each new round: voice cue "Round <N>".

## Customization & Theming
- Let the user customize UI colors: background, text, and primary/accent UI elements (include sensible high-contrast presets plus custom color picking).
- Persist saved timers and theme preferences locally.

## Technical Expectations
- Native Android stack (Kotlin + Jetpack Compose recommended, modern AndroidX, foreground service or screen-wake handling so the timer stays accurate and audible during workouts).
- Include unit tests for timer/interval math and a brief README covering build instructions and architecture.
