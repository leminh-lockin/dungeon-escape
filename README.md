# Dungeon Escape

Dungeon Escape is a turn-based dungeon game built with Java Swing and `Graphics2D`. The goal is to collect the key, grab coins for points, avoid the slime and the ghost, and escape through the exit on each of three increasingly difficult floors without running out of health.

## Features

- **Three distinct floors** (15×11) that grow harder with more wall pillars; score and remaining health carry between floors while items, enemies and protection reset.
- **Health and defeat**: three hearts, one damage per enemy contact per turn, two turns of protection after a hit, and a defeat that overrides a same-turn escape.
- **Title, victory and defeat screens** with full restart (R) and return-to-title (Esc).
- **Persistent top-ten leaderboard** saved to `scores.txt`, sorted by descending score with stable ties; skip-shortcut runs are excluded.
- **Procedural, animated `Graphics2D` artwork**: a bobbing/ blinking player, a squash-and-stretch slime, a floating ghost, brick walls, a locked/unlocked door and a hearts HUD.

## Controls

| Key | Action |
|-----|--------|
| W / Up Arrow | Move up |
| A / Left Arrow | Move left |
| S / Down Arrow | Move down |
| D / Right Arrow | Move right |
| Enter | Start a run (title) / confirm leaderboard name (victory) |
| R | Restart a fresh run (victory/defeat) |
| Esc | Return to the title screen |
| N | Skip the current floor (grader shortcut; forfeits leaderboard eligibility) |

## Compiling

From the project root:

```bash
javac -cp junit-platform-console-standalone-1.14.3.jar *.java
```

## Running

```bash
java Main
```

The game uses Java Swing without Maven or Gradle. Java 21+ is sufficient (Java 25 was used during development). Scores are written to `scores.txt` in the project root on first submission and reloaded on every launch.

## Tests

The project ships with 78 JUnit 5 tests across nine test classes covering movement, scoring, exit/key rules, slime and ghost behaviour, health and defeat, three-floor layouts and reachability, multi-floor session progression, and the persistent leaderboard (including three twist tests for ranking, the ten-entry cap and cross-restart persistence). To run them, compile with the command above and then:

```bash
java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path
```
