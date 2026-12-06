# Project 5 - Decision Log

Name: Le Minh Loc

Game: Dungeon Escape

## Extra Feature

A high-score table that saves the ten best scores and the players' names, even after the game is closed. This involves sorting the scores and working with files. My tests will check whether the scores are in the right order, whether only the best ten are kept, and whether they can be loaded again.

## Decomposition

| # | Step | Oracle |
|---|------|--------|
| 1 | Draw the dungeon grid and player | Eyes |
| 2 | Add WASD and arrow-key movement | Eyes + run |
| 3 | Prevent the player from going through walls or outside the map | Test + run |
| 4 | Add coins and scoring | Test + run |
| 5 | Add keys and locked doors | Test + run |
| 6 | Add slimes that patrol left and right | Eyes + test |
| 7 | Add ghosts that chase the player | Eyes + test |
| 8 | Add health, enemy damage and the lose condition | Test + run |
| 9 | Add the title screen, win condition and restart | Eyes + run |
| 10 | Add three floors that get harder as the player progresses | Test + run |
| 11 | Twist: Sort the high scores and keep the best ten | Test |
| 12 | Twist: Save and load the high scores from a file | Test + run |
| 13 | Twist: Add the high-score table to the game | Eyes + run |
| 14 | Add artwork and animate the player and an enemy | Eyes |
| 15 | Play through the game, fix remaining problems and balance the difficulty | Eyes + run |

## Grader Tour

To be completed once the game is finished.

## Entries

### Entry 1 - Initial dungeon rendering

Prompt(s):

> Feature: Initial dungeon rendering
>
> Grid: 15 columns and 11 rows
> Tile size: 48 pixels
> World: Floor and wall tiles
> Player: Visible at an open starting location
>
> Architecture:
> - Independent game-logic model
> - Swing panel responsible for drawing
> - Main responsible for launching the application
>
> Constraints:
> - Standard Java only
> - No Maven or Gradle
> - All Java files at the workspace root
> - No movement, enemies, scoring or leaderboard yet
> - Temporary graphics are acceptable

Result: Zoo created `Dungeon.java` and `TileType.java` and modified `GamePanel.java` and `Main.java`. Instead of showing the three sprites from the starter code, the program now draws a dungeon grid with the player in the middle. Acceptance or rejection of the individual diffs was not recorded.

Verified by: Zoo compiled the code without errors. It also ran a small check that showed the dungeon had 11 rows and 15 columns, with the player starting on a floor tile at `(5,7)`. The corner tile was a wall. 

Went wrong: Zoo also changed `DECISIONS.md` even though the task was only about rendering the dungeon. This was outside the scope of the task. The file was edited again afterward, but no explicit rejection was recorded.

## Artwork Sources

For now, the walls and floors are rectangles, and the player is a yellow circle drawn using `Graphics2D`. These are temporary graphics.