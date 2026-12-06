# Dungeon Escape

Dungeon Escape is a turn-based dungeon game in development for CS180 Project 5. The goal of the finished game is to collect keys, avoid enemies and escape three dungeon floors.

## Current Progress

The first version displays a 15-by-11 dungeon grid with walls around the outside and the player in the center. The graphics are temporary. Movement and the rest of the gameplay have not been added yet.

## Running

Open a terminal in the project folder and run:

```bash
java Main.java
```

## Compiling

```bash
javac -cp junit-platform-console-standalone-1.14.3.jar *.java
```

The project uses Java Swing and does not require Maven or Gradle. Java 25 or 26 is recommended by the course.

## Tests

The initial model has been checked, but JUnit tests have not been added yet. The course-provided test command will be used once they are available:

```bash
java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path
```
